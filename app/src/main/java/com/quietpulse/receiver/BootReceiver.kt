package com.quietpulse.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.quietpulse.QuietPulseApplication
import com.quietpulse.service.NotificationPoster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val app = context.applicationContext as QuietPulseApplication
        val repo = app.container.repository
        val scheduler = app.container.scheduler

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = System.currentTimeMillis()
                val snoozedItems = repo.getAllSnoozed()
                for (item in snoozedItems) {
                    if (item.wakeUpAtMillis <= now) {
                        NotificationPoster.postSnoozedAlert(context, item)
                        repo.removeSnoozed(item.id)
                    } else {
                        scheduler.scheduleSnooze(item)
                    }
                }

                val schedules = repo.getEnabledBatchSchedules()
                for (schedule in schedules) {
                    scheduler.scheduleBatchDigest(schedule)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_TIME_SET,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
