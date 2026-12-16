package com.quietpulse.domain.scheduler

import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity

interface NotificationScheduler {
    fun scheduleSnooze(snooze: SnoozedNotificationEntity)
    fun cancelSnooze(snoozeId: Long)
    fun scheduleBatchDigest(schedule: BatchScheduleEntity)
    fun cancelBatchDigest(scheduleId: Long)
    fun computeNextDigestTriggerMillis(schedule: BatchScheduleEntity, nowMillis: Long = System.currentTimeMillis()): Long?
}
