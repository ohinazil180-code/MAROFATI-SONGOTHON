package com.example.data.remote

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.getstream.chat.android.client.ChatClient
import io.getstream.chat.android.models.PushMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MarfotiMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureNotificationChannels(applicationContext)
    }

    @Suppress("DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        serviceScope.launch {
            FcmTokenSyncManager.onNewTokenReceived(applicationContext, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        NotificationChannels.ensureNotificationChannels(applicationContext)

        val data = message.data
        val notif = message.notification

        // Detect Stream Chat push payload if channel_id / message_id / stream markers exist
        val streamChannelId = data["channel_id"]?.trim().orEmpty()
        val streamChannelType = data["channel_type"]?.trim()?.ifBlank { "messaging" } ?: "messaging"
        val streamMessageId = data["message_id"]?.trim().orEmpty()
        val isStreamPush = streamChannelId.isNotEmpty() ||
            data.containsKey("stream") ||
            data.containsKey("getstream") ||
            data["sender"] == "stream.chat"

        if (isStreamPush && streamChannelId.isNotEmpty()) {
            if (streamMessageId.isNotEmpty()) {
                runCatching {
                    ChatClient.handlePushMessage(
                        PushMessage(
                            messageId = streamMessageId,
                            channelId = streamChannelId,
                            channelType = streamChannelType,
                            getstream = emptyMap(),
                            extraData = data,
                            metadata = emptyMap()
                        )
                    )
                }
            }
            val senderName = data["sender_name"] ?: data["title"] ?: notif?.title ?: "নতুন বার্তা"
            val preview = data["message_text"] ?: data["body"] ?: notif?.body ?: "আপনাকে একটি নতুন বার্তা পাঠানো হয়েছে"
            val cid = "$streamChannelType:$streamChannelId"
            NotificationChannels.showCategoryNotification(
                context = applicationContext,
                category = AlertCategory.DIRECT_MESSAGE,
                title = senderName,
                body = preview,
                channelCid = cid,
                notificationId = cid.hashCode()
            )
            return
        }

        val rawCategory = (data["category"] ?: data["type"] ?: notif?.channelId ?: "").lowercase()
        val fromTopic = message.from.orEmpty().lowercase()

        val category = when {
            rawCategory.contains("blood") || fromTopic.contains("blood") -> AlertCategory.BLOOD_URGENT
            rawCategory.contains("message") || rawCategory.contains("chat") -> AlertCategory.DIRECT_MESSAGE
            else -> AlertCategory.ADMIN_ANNOUNCEMENT
        }

        val title = data["title"]?.takeIf { it.isNotBlank() }
            ?: notif?.title?.takeIf { it.isNotBlank() }
            ?: when (category) {
                AlertCategory.BLOOD_URGENT -> "জরুরি রক্তের অনুরোধ"
                AlertCategory.DIRECT_MESSAGE -> "নতুন সরাসরি বার্তা"
                AlertCategory.ADMIN_ANNOUNCEMENT -> "মারফতি সংগঠন ঘোষণা"
            }

        val body = data["body"]?.takeIf { it.isNotBlank() }
            ?: data["message"]?.takeIf { it.isNotBlank() }
            ?: notif?.body?.takeIf { it.isNotBlank() }
            ?: "বিস্তারিত দেখতে ট্যাপ করুন"

        val targetCid = data["channel_cid"]?.takeIf { it.isNotBlank() }
            ?: streamChannelId.takeIf { it.isNotBlank() }?.let { "$streamChannelType:$it" }

        NotificationChannels.showCategoryNotification(
            context = applicationContext,
            category = category,
            title = title,
            body = body,
            channelCid = targetCid
        )
    }

    companion object {
        private const val TAG = "MarfotiFCM"
    }
}
