package com.quietpulse.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.quietpulse.MainActivity
import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.BatchedNotificationEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity

object NotificationPoster {

    const val CHANNEL_SNOOZED = "quietpulse_snoozed"
    const val CHANNEL_DIGEST = "quietpulse_digest"
    const val EXTRA_NAV_TAB = "extra_nav_tab"
    const val TAB_DIGESTS = "digests"
    const val TAB_SNOOZED = "snoozed"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val snoozeChannel = NotificationChannel(
            CHANNEL_SNOOZED,
            "Snoozed Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifications restored when their snooze timer expires"
        }

        val digestChannel = NotificationChannel(
            CHANNEL_DIGEST,
            "Scheduled Digests",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Grouped summary alerts for batched notifications"
        }

        manager.createNotificationChannel(snoozeChannel)
        manager.createNotificationChannel(digestChannel)
    }

    fun postSnoozedAlert(context: Context, snooze: SnoozedNotificationEntity) {
        if (!canPostNotifications(context)) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TAB, TAB_SNOOZED)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            snooze.id.toInt() + 10_000,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_SNOOZED)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("${snooze.appName}: ${snooze.title}")
            .setContentText(snooze.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(snooze.body))
            .setSubText("Unsnoozed by QuietPulse")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        NotificationManagerCompat.from(context).notify(
            20_000 + snooze.id.toInt(),
            builder.build()
        )
    }

    fun postDigestSummary(
        context: Context,
        schedule: BatchScheduleEntity,
        items: List<BatchedNotificationEntity>
    ) {
        if (items.isEmpty() || !canPostNotifications(context)) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TAB, TAB_DIGESTS)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            schedule.id.toInt() + 30_000,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val appGroups = items.groupBy { it.appName }
        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle("${schedule.name} (${items.size} notifications)")
            .setSummaryText("${appGroups.size} apps batched")

        items.take(6).forEach { item ->
            inboxStyle.addLine("${item.appName} • ${item.title}: ${item.body}")
        }
        if (items.size > 6) {
            inboxStyle.addLine("+${items.size - 6} more in QuietPulse Digests")
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_DIGEST)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle("${schedule.name} • ${items.size} batched")
            .setContentText(
                appGroups.entries.joinToString(", ") { "${it.key} (${it.value.size})" }
            )
            .setStyle(inboxStyle)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(
            40_000 + schedule.id.toInt(),
            notification
        )
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
