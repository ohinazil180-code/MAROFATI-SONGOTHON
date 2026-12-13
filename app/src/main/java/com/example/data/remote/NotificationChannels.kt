package com.example.data.remote

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

enum class AlertCategory(
    val channelId: String,
    val topicName: String?,
    val deepLinkType: String
) {
    BLOOD_URGENT(
        channelId = "channel_blood_urgent",
        topicName = "blood_urgent",
        deepLinkType = "blood"
    ),
    DIRECT_MESSAGE(
        channelId = "channel_direct_messages",
        topicName = null,
        deepLinkType = "chat"
    ),
    ADMIN_ANNOUNCEMENT(
        channelId = "channel_admin_announcements",
        topicName = "announcements",
        deepLinkType = "notices"
    )
}

sealed interface NotificationDeepLink {
    data object Blood : NotificationDeepLink
    data class DirectChat(val channelCid: String) : NotificationDeepLink
    data object MessagesHub : NotificationDeepLink
    data object Notices : NotificationDeepLink
}

object NotificationChannels {
    const val GROUP_ID = "marfoti_alerts_group"
    const val EXTRA_DEEP_LINK_TYPE = "marfoti_deep_link_type"
    const val EXTRA_CHANNEL_CID = "marfoti_channel_cid"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        manager.createNotificationChannelGroup(
            NotificationChannelGroup(GROUP_ID, context.getString(R.string.app_name))
        )

        val bloodChannel = NotificationChannel(
            AlertCategory.BLOOD_URGENT.channelId,
            context.getString(R.string.channel_blood_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_blood_desc)
            group = GROUP_ID
            enableLights(true)
            lightColor = Color.rgb(184, 59, 59)
            enableVibration(true)
            setShowBadge(true)
        }

        val messageChannel = NotificationChannel(
            AlertCategory.DIRECT_MESSAGE.channelId,
            context.getString(R.string.channel_messages_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_messages_desc)
            group = GROUP_ID
            enableLights(true)
            lightColor = Color.rgb(13, 110, 82)
            enableVibration(true)
            setShowBadge(true)
        }

        val announcementChannel = NotificationChannel(
            AlertCategory.ADMIN_ANNOUNCEMENT.channelId,
            context.getString(R.string.channel_announcements_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_announcements_desc)
            group = GROUP_ID
            enableLights(true)
            lightColor = Color.rgb(184, 134, 11)
            enableVibration(true)
            setShowBadge(true)
        }

        manager.createNotificationChannels(listOf(bloodChannel, messageChannel, announcementChannel))
    }

    fun buildDeepLinkIntent(
        context: Context,
        category: AlertCategory,
        channelCid: String? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEEP_LINK_TYPE, category.deepLinkType)
            if (!channelCid.isNullOrBlank()) {
                putExtra(EXTRA_CHANNEL_CID, channelCid)
            }
        }
        val requestCode = (category.ordinal * 10000) + (channelCid?.hashCode() ?: 0)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun parseDeepLinkFromIntent(intent: Intent?): NotificationDeepLink? {
        if (intent == null) return null
        val type = intent.getStringExtra(EXTRA_DEEP_LINK_TYPE)?.trim().orEmpty()
        if (type.isEmpty()) return null
        return when (type) {
            AlertCategory.BLOOD_URGENT.deepLinkType -> NotificationDeepLink.Blood
            AlertCategory.DIRECT_MESSAGE.deepLinkType -> {
                val cid = intent.getStringExtra(EXTRA_CHANNEL_CID)?.trim().orEmpty()
                if (cid.isNotBlank()) NotificationDeepLink.DirectChat(cid)
                else NotificationDeepLink.MessagesHub
            }
            AlertCategory.ADMIN_ANNOUNCEMENT.deepLinkType -> NotificationDeepLink.Notices
            else -> null
        }
    }

    fun showCategoryNotification(
        context: Context,
        category: AlertCategory,
        title: String,
        body: String,
        channelCid: String? = null,
        notificationId: Int = System.currentTimeMillis().toInt()
    ) {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) return

        val pendingIntent = buildDeepLinkIntent(context, category, channelCid)
        val accentColor = when (category) {
            AlertCategory.BLOOD_URGENT -> Color.rgb(184, 59, 59)
            AlertCategory.DIRECT_MESSAGE -> Color.rgb(13, 110, 82)
            AlertCategory.ADMIN_ANNOUNCEMENT -> Color.rgb(184, 134, 11)
        }

        val notification = NotificationCompat.Builder(context, category.channelId)
            .setSmallIcon(R.drawable.ic_stat_marfoti)
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(
                when (category) {
                    AlertCategory.DIRECT_MESSAGE -> NotificationCompat.CATEGORY_MESSAGE
                    AlertCategory.BLOOD_URGENT -> NotificationCompat.CATEGORY_ALARM
                    AlertCategory.ADMIN_ANNOUNCEMENT -> NotificationCompat.CATEGORY_EVENT
                }
            )
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }
}
