package com.quietpulse.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.quietpulse.QuietPulseApplication
import com.quietpulse.service.NotificationPoster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val targetId = intent.getLongExtra(EXTRA_TARGET_ID, -1L)
        if (targetId <= 0L) return

        val pendingResult = goAsync()
        val app = context.applicationContext as QuietPulseApplication
        val repo = app.container.repository

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_DELIVER_SNOOZE -> {
                        val snooze = repo.getSnoozedById(targetId)
                        if (snooze != null) {
                            NotificationPoster.postSnoozedAlert(context, snooze)
                            repo.removeSnoozed(targetId)
                        }
                    }
                    ACTION_DELIVER_DIGEST -> {
                        val schedule = repo.getBatchScheduleById(targetId)
                        if (schedule != null && schedule.enabled) {
                            val unread = repo.getUnreadForSchedule(targetId)
                            if (unread.isNotEmpty()) {
                                NotificationPoster.postDigestSummary(context, schedule, unread)
                            }
                            app.container.scheduler.scheduleBatchDigest(schedule)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DELIVER_SNOOZE = "com.quietpulse.ACTION_DELIVER_SNOOZE"
        const val ACTION_DELIVER_DIGEST = "com.quietpulse.ACTION_DELIVER_DIGEST"
        const val EXTRA_TARGET_ID = "extra_target_id"
    }
}
