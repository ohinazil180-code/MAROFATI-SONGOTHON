package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import io.getstream.chat.android.client.ChatClient
import io.getstream.chat.android.models.Device
import io.getstream.chat.android.models.PushProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

object FcmTokenSyncManager {
    private const val TAG = "FcmTokenSync"

    private val _pendingDeepLink = MutableStateFlow<NotificationDeepLink?>(null)
    val pendingDeepLink: StateFlow<NotificationDeepLink?> = _pendingDeepLink.asStateFlow()

    @Volatile
    private var lastKnownToken: String? = null

    fun setPendingDeepLink(deepLink: NotificationDeepLink?) {
        if (deepLink != null) {
            _pendingDeepLink.value = deepLink
        }
    }

    fun consumePendingDeepLink() {
        _pendingDeepLink.value = null
    }

    @Suppress("DEPRECATION")
    suspend fun syncForSignedInUser(
        context: Context,
        profile: UserProfile,
        authRepo: AuthRepository
    ) {
        NotificationChannels.ensureNotificationChannels(context)
        try {
            val token = FirebaseMessaging.getInstance().token.await().trim()
            if (token.isNotEmpty()) {
                lastKnownToken = token
                if (token != profile.fcmToken) {
                    authRepo.updateNotificationSettings(fcmToken = token)
                }
                registerTokenWithStream(token)
            }
            applyTopicSubscriptions(
                notifyBlood = profile.notifyBlood,
                notifyAnnouncements = profile.notifyAnnouncements
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "FCM token sync deferred: ${e.message}")
        }
    }

    suspend fun onNewTokenReceived(context: Context, token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        lastKnownToken = clean
        registerTokenWithStream(clean)
        val uid = Firebase.auth.currentUser?.uid
        if (!uid.isNullOrBlank()) {
            AuthRepository(context.applicationContext).updateNotificationSettings(fcmToken = clean)
        }
    }

    fun registerTokenWithStreamIfAvailable() {
        val token = lastKnownToken ?: return
        registerTokenWithStream(token)
    }

    fun registerTokenWithStream(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        try {
            val client = ChatClient.instance()
            if (client.getCurrentUser() != null) {
                client.addDevice(
                    Device(
                        token = clean,
                        pushProvider = PushProvider.FIREBASE,
                        providerName = null
                    )
                ).enqueue { res ->
                    if (!res.isSuccess) {
                        Log.w(TAG, "Stream addDevice failed: ${res.errorOrNull()?.message}")
                    }
                }
            }
        } catch (_: Exception) {
            // Stream Chat not initialized yet
        }
    }

    suspend fun applyTopicSubscriptions(
        notifyBlood: Boolean,
        notifyAnnouncements: Boolean
    ) {
        val messaging = FirebaseMessaging.getInstance()
        try {
            val bloodTopic = AlertCategory.BLOOD_URGENT.topicName!!
            if (notifyBlood) messaging.subscribeToTopic(bloodTopic).await()
            else messaging.unsubscribeFromTopic(bloodTopic).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Blood topic subscription failed: ${e.message}")
        }

        try {
            val announceTopic = AlertCategory.ADMIN_ANNOUNCEMENT.topicName!!
            if (notifyAnnouncements) messaging.subscribeToTopic(announceTopic).await()
            else messaging.unsubscribeFromTopic(announceTopic).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Announcement topic subscription failed: ${e.message}")
        }
    }

    suspend fun clearOnSignOut() {
        val token = lastKnownToken
        if (!token.isNullOrBlank()) {
            try {
                val client = ChatClient.instance()
                if (client.getCurrentUser() != null) {
                    client.deleteDevice(
                        Device(
                            token = token,
                            pushProvider = PushProvider.FIREBASE,
                            providerName = null
                        )
                    ).enqueue { }
                }
            } catch (_: Exception) {
            }
        }
        try {
            val messaging = FirebaseMessaging.getInstance()
            AlertCategory.BLOOD_URGENT.topicName?.let { messaging.unsubscribeFromTopic(it).await() }
            AlertCategory.ADMIN_ANNOUNCEMENT.topicName?.let { messaging.unsubscribeFromTopic(it).await() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}
