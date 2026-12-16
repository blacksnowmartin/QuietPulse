package com.quietpulse.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity
import com.quietpulse.domain.model.DayOfWeekMask
import com.quietpulse.domain.scheduler.NotificationScheduler
import com.quietpulse.receiver.AlarmReceiver
import com.quietpulse.worker.DigestDeliveryWorker
import com.quietpulse.worker.SnoozeDeliveryWorker
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class AlarmAndWorkNotificationScheduler(
    private val context: Context,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : NotificationScheduler {

    private val alarmManager: AlarmManager? = context.getSystemService(AlarmManager::class.java)
    private val workManager: WorkManager = WorkManager.getInstance(context)

    override fun scheduleSnooze(snooze: SnoozedNotificationEntity) {
        val delayMillis = (snooze.wakeUpAtMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val pendingIntent = snoozePendingIntent(snooze.id)

        val scheduledExact = scheduleAlarmSafely(snooze.wakeUpAtMillis, pendingIntent)
        if (!scheduledExact) {
            val workRequest = OneTimeWorkRequestBuilder<SnoozeDeliveryWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(SnoozeDeliveryWorker.KEY_SNOOZE_ID to snooze.id))
                .build()
            workManager.enqueueUniqueWork(
                "snooze_${snooze.id}",
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
        }
    }

    override fun cancelSnooze(snoozeId: Long) {
        alarmManager?.cancel(snoozePendingIntent(snoozeId))
        workManager.cancelUniqueWork("snooze_$snoozeId")
    }

    override fun scheduleBatchDigest(schedule: BatchScheduleEntity) {
        val nextTriggerMillis = computeNextDigestTriggerMillis(schedule) ?: return
        val delayMillis = (nextTriggerMillis - System.currentTimeMillis()).coerceAtLeast(1_000L)
        val pendingIntent = digestPendingIntent(schedule.id)

        val scheduledExact = scheduleAlarmSafely(nextTriggerMillis, pendingIntent)
        if (!scheduledExact) {
            val workRequest = OneTimeWorkRequestBuilder<DigestDeliveryWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(DigestDeliveryWorker.KEY_SCHEDULE_ID to schedule.id))
                .build()
            workManager.enqueueUniqueWork(
                "digest_${schedule.id}",
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
        }
    }

    override fun cancelBatchDigest(scheduleId: Long) {
        alarmManager?.cancel(digestPendingIntent(scheduleId))
        workManager.cancelUniqueWork("digest_$scheduleId")
    }

    override fun computeNextDigestTriggerMillis(schedule: BatchScheduleEntity, nowMillis: Long): Long? {
        if (!schedule.enabled || schedule.daysOfWeekMask == 0) return null
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val targetTime = LocalTime.of(schedule.hourOfDay.coerceIn(0, 23), schedule.minute.coerceIn(0, 59))

        for (dayOffset in 0..7) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset.toLong())
            if (!DayOfWeekMask.contains(schedule.daysOfWeekMask, candidateDate.dayOfWeek)) continue
            val candidate = candidateDate.atTime(targetTime).atZone(zoneId)
            if (candidate.isAfter(now.plusSeconds(5))) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    private fun scheduleAlarmSafely(triggerAtMillis: Long, pendingIntent: PendingIntent): Boolean {
        val manager = alarmManager ?: return false
        return try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                true
            } else {
                // Graceful inexact fallback when exact alarm permission isn't granted yet
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                true
            }
        } catch (_: SecurityException) {
            false
        }
    }

    private fun snoozePendingIntent(snoozeId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_DELIVER_SNOOZE
            putExtra(AlarmReceiver.EXTRA_TARGET_ID, snoozeId)
        }
        return PendingIntent.getBroadcast(
            context,
            100_000 + snoozeId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun digestPendingIntent(scheduleId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_DELIVER_DIGEST
            putExtra(AlarmReceiver.EXTRA_TARGET_ID, scheduleId)
        }
        return PendingIntent.getBroadcast(
            context,
            200_000 + scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
