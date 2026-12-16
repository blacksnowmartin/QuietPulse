package com.quietpulse.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.quietpulse.QuietPulseApplication
import com.quietpulse.service.NotificationPoster

class SnoozeDeliveryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val snoozeId = inputData.getLong(KEY_SNOOZE_ID, -1L)
        if (snoozeId <= 0L) return Result.failure()

        val container = (applicationContext as QuietPulseApplication).container
        val snooze = container.repository.getSnoozedById(snoozeId) ?: return Result.success()

        NotificationPoster.postSnoozedAlert(applicationContext, snooze)
        container.repository.removeSnoozed(snoozeId)
        return Result.success()
    }

    companion object {
        const val KEY_SNOOZE_ID = "key_snooze_id"
    }
}
