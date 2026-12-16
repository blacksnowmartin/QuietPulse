package com.quietpulse.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.quietpulse.QuietPulseApplication
import com.quietpulse.service.NotificationPoster

class DigestDeliveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val scheduleId = inputData.getLong(KEY_SCHEDULE_ID, -1L)
        if (scheduleId <= 0L) return Result.failure()

        val container = (applicationContext as QuietPulseApplication).container
        val schedule = container.repository.getBatchScheduleById(scheduleId) ?: return Result.success()

        if (schedule.enabled) {
            val unread = container.repository.getUnreadForSchedule(scheduleId)
            if (unread.isNotEmpty()) {
                NotificationPoster.postDigestSummary(applicationContext, schedule, unread)
            }
            container.scheduler.scheduleBatchDigest(schedule)
        }

        return Result.success()
    }

    companion object {
        const val KEY_SCHEDULE_ID = "key_schedule_id"
    }
}
