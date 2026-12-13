package com.example.data.remote

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import io.getstream.chat.android.client.ChatClient
import io.getstream.chat.android.models.User as ChatUser
import io.getstream.video.android.core.GEO
import io.getstream.video.android.core.StreamVideo
import io.getstream.video.android.core.StreamVideoBuilder
import io.getstream.video.android.model.User as VideoUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume

sealed interface StreamConnectionState {
    data object Idle : StreamConnectionState
    data object Connecting : StreamConnectionState
    data object Connected : StreamConnectionState
    data class MissingConfig(val message: String) : StreamConnectionState
    data class Error(val message: String) : StreamConnectionState
}

object StreamSessionManager {
    private const val TAG = "StreamSession"

    private val _connectionState = MutableStateFlow<StreamConnectionState>(StreamConnectionState.Idle)
    val connectionState: StateFlow<StreamConnectionState> = _connectionState.asStateFlow()

    private var connectedUid: String? = null

    fun hasValidConfig(): Boolean {
        val key = BuildConfig.STREAM_API_KEY.trim()
        val appId = BuildConfig.STREAM_APP_ID.trim()
        val secret = BuildConfig.STREAM_API_SECRET.trim()
        return key.isNotEmpty() && !key.startsWith("MY_") &&
            appId.isNotEmpty() && !appId.startsWith("MY_") &&
            secret.isNotEmpty() && !secret.startsWith("MY_")
    }

    fun diagnosticSummary(): Pair<Boolean, String> {
        val key = BuildConfig.STREAM_API_KEY.trim()
        val appId = BuildConfig.STREAM_APP_ID.trim()
        val secret = BuildConfig.STREAM_API_SECRET.trim()
        val missing = mutableListOf<String>()
        if (key.isEmpty() || key.startsWith("MY_")) missing += "STREAM_API_KEY"
        if (appId.isEmpty() || appId.startsWith("MY_")) missing += "STREAM_APP_ID"
        if (secret.isEmpty() || secret.startsWith("MY_")) missing += "STREAM_API_SECRET"
        if (missing.isNotEmpty()) {
            return false to "অনুপস্থিত কী: ${missing.joinToString(", ")} (ফলব্যাক Firestore চ্যাট সক্রিয়)"
        }
        return when (val st = _connectionState.value) {
            is StreamConnectionState.Connected -> true to "Stream Chat ও Video সংযুক্ত ও সক্রিয়"
            is StreamConnectionState.Connecting -> true to "Stream সার্ভারে সংযোগ প্রক্রিয়াধীন"
            is StreamConnectionState.MissingConfig -> false to st.message
            is StreamConnectionState.Error -> false to st.message
            StreamConnectionState.Idle -> false to "সংযোগ এখনো শুরু হয়নি"
        }
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    fun generateUserJwt(userId: String): String {
        val secret = BuildConfig.STREAM_API_SECRET.trim()
        val header = JSONObject().apply {
            put("alg", "HS256")
            put("typ", "JWT")
        }.toString().toByteArray(Charsets.UTF_8)

        val nowSec = System.currentTimeMillis() / 1000L
        val expSec = nowSec + (24L * 3600L * 7L)
        val payload = JSONObject().apply {
            put("user_id", userId)
            put("iat", nowSec)
            put("exp", expSec)
        }.toString().toByteArray(Charsets.UTF_8)

        val signingInput = "${base64Url(header)}.${base64Url(payload)}"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val signature = base64Url(mac.doFinal(signingInput.toByteArray(Charsets.UTF_8)))
        return "$signingInput.$signature"
    }

    suspend fun ensureConnected(
        context: Context,
        userId: String,
        name: String,
        photoUrl: String
    ) {
        if (userId.isBlank()) return
        if (connectedUid == userId && _connectionState.value is StreamConnectionState.Connected) return

        val apiKey = BuildConfig.STREAM_API_KEY.trim()
        val appId = BuildConfig.STREAM_APP_ID.trim()
        val secret = BuildConfig.STREAM_API_SECRET.trim()

        if (apiKey.isEmpty() || apiKey.startsWith("MY_") || appId.isEmpty() || appId.startsWith("MY_")) {
            _connectionState.value = StreamConnectionState.MissingConfig(
                "Stream API Key বা App ID কনফিগার করা হয়নি। AI Studio Secrets প্যানেলে STREAM_API_KEY ও STREAM_APP_ID যুক্ত করুন।"
            )
            return
        }
        if (secret.isEmpty() || secret.startsWith("MY_")) {
            _connectionState.value = StreamConnectionState.MissingConfig(
                "Stream JWT স্বাক্ষরের জন্য AI Studio Secrets প্যানেলে STREAM_API_SECRET যুক্ত করুন।"
            )
            return
        }

        _connectionState.value = StreamConnectionState.Connecting
        try {
            val appCtx = context.applicationContext
            val token = withContext(Dispatchers.Default) { generateUserJwt(userId) }

            // 1. Initialize & connect Stream Chat
            val chatClient = try {
                ChatClient.instance()
            } catch (_: Exception) {
                ChatClient.Builder(apiKey, appCtx).build()
            }

            val chatUser = ChatUser(
                id = userId,
                name = name.ifBlank { "সদস্য" },
                image = photoUrl
            )
            val chatResult = suspendCancellableCoroutine<Result<Unit>> { cont ->
                chatClient.connectUser(chatUser, token).enqueue { res ->
                    if (res.isSuccess) {
                        cont.resume(Result.success(Unit))
                    } else {
                        val msg = res.errorOrNull()?.message ?: "Stream Chat সংযোগ ব্যর্থ হয়েছে"
                        cont.resume(Result.failure(IllegalStateException(msg)))
                    }
                }
            }
            if (chatResult.isFailure) {
                _connectionState.value = StreamConnectionState.Error(
                    chatResult.exceptionOrNull()?.message ?: "Stream Chat সংযোগ ব্যর্থ হয়েছে"
                )
                return
            }

            // 2. Initialize Stream Video
            val existingVideo = try {
                StreamVideo.instance()
            } catch (_: Exception) {
                null
            }
            if (existingVideo != null) {
                StreamVideo.removeClient()
            }
            StreamVideoBuilder(
                context = appCtx,
                apiKey = apiKey,
                geo = GEO.GlobalEdgeNetwork,
                user = VideoUser(
                    id = userId,
                    name = name.ifBlank { "সদস্য" },
                    image = photoUrl
                ),
                token = token
            ).build()

            connectedUid = userId
            _connectionState.value = StreamConnectionState.Connected
            FcmTokenSyncManager.registerTokenWithStreamIfAvailable()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Stream connection failed", e)
            _connectionState.value = StreamConnectionState.Error(
                e.localizedMessage ?: "Stream সংযোগ করা যায়নি"
            )
        }
    }

    suspend fun createOrOpenDirectChannel(
        myUid: String,
        otherUid: String,
        otherName: String
    ): Result<String> {
        return try {
            val client = ChatClient.instance()
            suspendCancellableCoroutine { cont ->
                client.createChannel(
                    channelType = "messaging",
                    channelId = "",
                    memberIds = listOf(myUid, otherUid),
                    extraData = mapOf("name" to otherName)
                ).enqueue { result ->
                    if (result.isSuccess) {
                        cont.resume(Result.success(result.getOrThrow().cid))
                    } else {
                        val err = result.errorOrNull()?.message
                            ?: "চ্যানেল তৈরি করা যায়নি (অন্য সদস্য এখনও বার্তা সিস্টেমে লগইন করেননি)"
                        cont.resume(Result.failure(IllegalStateException(err)))
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun disconnect() {
        connectedUid = null
        _connectionState.value = StreamConnectionState.Idle
        try {
            ChatClient.instance().disconnect(flushPersistence = false).enqueue { }
        } catch (_: Exception) {
        }
        try {
            StreamVideo.removeClient()
        } catch (_: Exception) {
        }
    }
}
