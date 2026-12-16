package com.quietpulse.data.repository

import com.quietpulse.data.local.QuietPulseDatabase
import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.BatchedNotificationEntity
import com.quietpulse.data.local.entity.NotificationLogEntity
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity
import com.quietpulse.data.preferences.QuietPulseSettings
import com.quietpulse.data.preferences.SettingsDataStore
import com.quietpulse.domain.model.DayOfWeekMask
import com.quietpulse.domain.model.LogicalOperator
import com.quietpulse.domain.model.RuleAction
import com.quietpulse.domain.scheduler.NotificationScheduler
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek

class QuietPulseRepository(
    private val db: QuietPulseDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val scheduler: NotificationScheduler
) {
    private val ruleDao = db.ruleDao()
    private val logDao = db.notificationLogDao()
    private val snoozeDao = db.snoozedNotificationDao()
    private val scheduleDao = db.batchScheduleDao()
    private val batchedDao = db.batchedNotificationDao()

    val settingsFlow: Flow<QuietPulseSettings> = settingsDataStore.settingsFlow
    val rulesFlow: Flow<List<RuleEntity>> = ruleDao.observeAllRules()
    val recentLogsFlow: Flow<List<NotificationLogEntity>> = logDao.observeRecentLogs()
    val snoozedFlow: Flow<List<SnoozedNotificationEntity>> = snoozeDao.observeAllSnoozed()
    val batchSchedulesFlow: Flow<List<BatchScheduleEntity>> = scheduleDao.observeSchedules()
    val batchedNotificationsFlow: Flow<List<BatchedNotificationEntity>> = batchedDao.observeAllBatched()

    suspend fun setFilteringActive(active: Boolean) = settingsDataStore.setFilteringActive(active)
    suspend fun setOnboardingDismissed(dismissed: Boolean) = settingsDataStore.setOnboardingDismissed(dismissed)

    suspend fun toggleDebugSeedData(enabled: Boolean) {
        settingsDataStore.setDebugSeedDataEnabled(enabled)
        if (enabled) {
            seedDebugPreviewData()
        } else {
            logDao.deleteSeedLogs()
            snoozeDao.deleteSeedSnoozed()
            batchedDao.deleteSeedBatched()
        }
    }

    suspend fun ensureDefaultSchedulesAndRules() {
        if (scheduleDao.countSchedules() == 0) {
            val middayId = scheduleDao.insertSchedule(
                BatchScheduleEntity(
                    name = "Midday Check-in",
                    hourOfDay = 12,
                    minute = 30,
                    daysOfWeekMask = DayOfWeekMask.WEEKDAYS,
                    enabled = true
                )
            )
            val eveningId = scheduleDao.insertSchedule(
                BatchScheduleEntity(
                    name = "Evening Wrap-up",
                    hourOfDay = 18,
                    minute = 0,
                    daysOfWeekMask = DayOfWeekMask.ALL_DAYS,
                    enabled = true
                )
            )
            scheduleDao.getById(middayId)?.let { scheduler.scheduleBatchDigest(it) }
            scheduleDao.getById(eveningId)?.let { scheduler.scheduleBatchDigest(it) }
        }
    }

    suspend fun saveRule(rule: RuleEntity) {
        if (rule.id == 0L) {
            val nextPriority = ruleDao.getNextPriority()
            ruleDao.insertRule(rule.copy(priority = nextPriority))
        } else {
            ruleDao.updateRule(rule)
        }
    }

    suspend fun toggleRuleEnabled(rule: RuleEntity, enabled: Boolean) {
        ruleDao.updateRule(rule.copy(enabled = enabled))
    }

    suspend fun reorderRules(orderedRules: List<RuleEntity>) {
        val updated = orderedRules.mapIndexed { index, rule ->
            rule.copy(priority = index)
        }
        ruleDao.updateRules(updated)
    }

    suspend fun deleteRule(rule: RuleEntity) = ruleDao.deleteRule(rule)

    suspend fun getEnabledRulesOrdered(): List<RuleEntity> = ruleDao.getEnabledRulesOrdered()

    suspend fun logNotification(log: NotificationLogEntity): Long = logDao.insertLog(log)

    suspend fun deleteLog(id: Long) = logDao.deleteById(id)

    suspend fun snoozeNotification(item: SnoozedNotificationEntity): Long {
        val id = snoozeDao.insertSnoozed(item)
        val persisted = item.copy(id = id)
        scheduler.scheduleSnooze(persisted)
        return id
    }

    suspend fun getSnoozedById(id: Long): SnoozedNotificationEntity? = snoozeDao.getById(id)

    suspend fun removeSnoozed(id: Long) {
        scheduler.cancelSnooze(id)
        snoozeDao.deleteById(id)
    }

    suspend fun getAllSnoozed(): List<SnoozedNotificationEntity> = snoozeDao.getAllSnoozed()

    suspend fun saveBatchSchedule(schedule: BatchScheduleEntity) {
        val id = if (schedule.id == 0L) {
            scheduleDao.insertSchedule(schedule)
        } else {
            scheduleDao.updateSchedule(schedule)
            schedule.id
        }
        val persisted = schedule.copy(id = id)
        if (persisted.enabled) {
            scheduler.scheduleBatchDigest(persisted)
        } else {
            scheduler.cancelBatchDigest(persisted.id)
        }
    }

    suspend fun toggleBatchSchedule(schedule: BatchScheduleEntity, enabled: Boolean) {
        val updated = schedule.copy(enabled = enabled)
        scheduleDao.updateSchedule(updated)
        if (enabled) scheduler.scheduleBatchDigest(updated) else scheduler.cancelBatchDigest(updated.id)
    }

    suspend fun deleteBatchSchedule(schedule: BatchScheduleEntity) {
        scheduler.cancelBatchDigest(schedule.id)
        batchedDao.clearSchedule(schedule.id)
        scheduleDao.deleteSchedule(schedule)
    }

    suspend fun getEnabledBatchSchedules(): List<BatchScheduleEntity> = scheduleDao.getEnabledSchedules()

    suspend fun getBatchScheduleById(id: Long): BatchScheduleEntity? = scheduleDao.getById(id)

    suspend fun enqueueForBatch(item: BatchedNotificationEntity): Long = batchedDao.insertBatched(item)

    suspend fun getUnreadForSchedule(scheduleId: Long): List<BatchedNotificationEntity> =
        batchedDao.getUnreadForSchedule(scheduleId)

    suspend fun markScheduleRead(scheduleId: Long) = batchedDao.markScheduleRead(scheduleId)

    suspend fun deleteBatchedItem(id: Long) = batchedDao.deleteById(id)

    suspend fun clearScheduleItems(scheduleId: Long) = batchedDao.clearSchedule(scheduleId)

    suspend fun clearAllBatched() = batchedDao.clearAll()

    private suspend fun seedDebugPreviewData() {
        ensureDefaultSchedulesAndRules()
        val schedules = scheduleDao.getEnabledSchedules()
        val middayId = schedules.firstOrNull()?.id ?: 1L
        val eveningId = schedules.getOrNull(1)?.id ?: middayId

        if (ruleDao.getAllRulesOrdered().isEmpty()) {
            val defaultRules = listOf(
                RuleEntity(
                    name = "Allow OTP & Bank Security",
                    priority = 0,
                    operator = LogicalOperator.OR,
                    bodyKeywordsCsv = "\\b\\d{6}\\b,verification code,security alert",
                    isRegex = true,
                    action = RuleAction.ALLOW_IMMEDIATELY
                ),
                RuleEntity(
                    name = "Batch Work Chat",
                    priority = 1,
                    operator = LogicalOperator.AND,
                    packageNamesCsv = "com.Slack,com.microsoft.teams",
                    action = RuleAction.BATCH_INTO_DIGEST,
                    targetDigestId = middayId
                ),
                RuleEntity(
                    name = "Auto-Snooze Evening Newsletters",
                    priority = 2,
                    operator = LogicalOperator.AND,
                    categoriesCsv = "email,promo",
                    startTimeMinutes = 19 * 60,
                    endTimeMinutes = 7 * 60,
                    daysOfWeekMask = DayOfWeekMask.encode(DayOfWeek.entries.toSet()),
                    action = RuleAction.AUTO_SNOOZE,
                    snoozeDurationMinutes = 720
                ),
                RuleEntity(
                    name = "Dismiss Retail Flash Sales",
                    priority = 3,
                    operator = LogicalOperator.AND,
                    titleKeywordsCsv = "flash sale,% off,limited time",
                    action = RuleAction.DISMISS
                )
            )
            defaultRules.forEach { ruleDao.insertRule(it) }
        }

        val now = System.currentTimeMillis()
        logDao.deleteSeedLogs()
        listOf(
            NotificationLogEntity(
                sbnKey = "seed_1",
                packageName = "com.Slack",
                appName = "Slack",
                title = "#design-systems",
                body = "Updated Material 3 obsidian tokens for review",
                category = "msg",
                channelId = "channels",
                receivedAtMillis = now - 8 * 60_000L,
                matchedRuleId = 2L,
                matchedRuleName = "Batch Work Chat",
                actionTaken = RuleAction.BATCH_INTO_DIGEST,
                isSeedData = true
            ),
            NotificationLogEntity(
                sbnKey = "seed_2",
                packageName = "com.google.android.apps.messaging",
                appName = "Messages",
                title = "Bank Auth",
                body = "Your 492817 verification code expires in 10 minutes.",
                category = "msg",
                channelId = "sms_default",
                receivedAtMillis = now - 24 * 60_000L,
                matchedRuleId = 1L,
                matchedRuleName = "Allow OTP & Bank Security",
                actionTaken = RuleAction.ALLOW_IMMEDIATELY,
                isSeedData = true
            ),
            NotificationLogEntity(
                sbnKey = "seed_3",
                packageName = "com.shop.outlet",
                appName = "Urban Supply",
                title = "40% off Flash Sale ends tonight",
                body = "Tap to claim member pricing before midnight.",
                category = "promo",
                channelId = "promotions",
                receivedAtMillis = now - 52 * 60_000L,
                matchedRuleId = 4L,
                matchedRuleName = "Dismiss Retail Flash Sales",
                actionTaken = RuleAction.DISMISS,
                isSeedData = true
            )
        ).forEach { logDao.insertLog(it) }

        snoozeDao.deleteSeedSnoozed()
        val seedSnoozes = listOf(
            SnoozedNotificationEntity(
                sbnKey = "seed_snz_1",
                packageName = "com.google.android.gm",
                appName = "Gmail",
                title = "Q4 Architecture Review Notes",
                body = "Maya left 3 comments on the Room migration doc.",
                category = "email",
                channelId = "mail_primary",
                originalTimestampMillis = now - 45 * 60_000L,
                wakeUpAtMillis = now + 42 * 60_000L,
                actionLabelsCsv = "Reply,Archive",
                isSeedData = true
            ),
            SnoozedNotificationEntity(
                sbnKey = "seed_snz_2",
                packageName = "com.todoist",
                appName = "Todoist",
                title = "Renew domain certificates",
                body = "Due today at 8:00 PM",
                category = "reminder",
                channelId = "reminders",
                originalTimestampMillis = now - 120 * 60_000L,
                wakeUpAtMillis = now + 3 * 3600_000L,
                actionLabelsCsv = "Complete",
                isSeedData = true
            )
        )
        seedSnoozes.forEach { snoozeDao.insertSnoozed(it) }

        batchedDao.deleteSeedBatched()
        listOf(
            BatchedNotificationEntity(
                scheduleId = middayId,
                packageName = "com.Slack",
                appName = "Slack",
                title = "#design-systems",
                body = "Updated Material 3 obsidian tokens for review",
                category = "msg",
                channelId = "channels",
                receivedAtMillis = now - 8 * 60_000L,
                isSeedData = true
            ),
            BatchedNotificationEntity(
                scheduleId = middayId,
                packageName = "com.Slack",
                appName = "Slack",
                title = "Elena Rostova",
                body = "Can we move the sync to 2:30 PM?",
                category = "msg",
                channelId = "dm",
                receivedAtMillis = now - 33 * 60_000L,
                isSeedData = true
            ),
            BatchedNotificationEntity(
                scheduleId = eveningId,
                packageName = "com.substack.app",
                appName = "Substack",
                title = "Android Weekly #651",
                body = "Deep dive into predictive back and Compose stability.",
                category = "email",
                channelId = "newsletters",
                receivedAtMillis = now - 95 * 60_000L,
                isSeedData = true
            )
        ).forEach { batchedDao.insertBatched(it) }
    }
}
