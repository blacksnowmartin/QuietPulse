package com.quietpulse.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.quietpulse.domain.model.DayOfWeekMask
import com.quietpulse.domain.model.LogicalOperator
import com.quietpulse.domain.model.RuleAction

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val enabled: Boolean = true,
    val priority: Int = 0,
    val operator: LogicalOperator = LogicalOperator.AND,
    val packageNamesCsv: String = "",
    val titleKeywordsCsv: String = "",
    val bodyKeywordsCsv: String = "",
    val isRegex: Boolean = false,
    val channelsCsv: String = "",
    val categoriesCsv: String = "",
    val startTimeMinutes: Int? = null,
    val endTimeMinutes: Int? = null,
    val daysOfWeekMask: Int = DayOfWeekMask.ALL_DAYS,
    val action: RuleAction = RuleAction.BATCH_INTO_DIGEST,
    val targetDigestId: Long? = null,
    val snoozeDurationMinutes: Int = 60,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sbnKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val body: String,
    val category: String?,
    val channelId: String?,
    val receivedAtMillis: Long,
    val matchedRuleId: Long?,
    val matchedRuleName: String?,
    val actionTaken: RuleAction,
    val isSeedData: Boolean = false
)

@Entity(tableName = "snoozed_notifications")
data class SnoozedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sbnKey: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val body: String,
    val category: String?,
    val channelId: String?,
    val originalTimestampMillis: Long,
    val wakeUpAtMillis: Long,
    val actionLabelsCsv: String = "",
    val isSeedData: Boolean = false
)

@Entity(tableName = "batch_schedules")
data class BatchScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val hourOfDay: Int,
    val minute: Int,
    val daysOfWeekMask: Int = DayOfWeekMask.ALL_DAYS,
    val enabled: Boolean = true
)

@Entity(tableName = "batched_notifications")
data class BatchedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scheduleId: Long,
    val packageName: String,
    val appName: String,
    val title: String,
    val body: String,
    val category: String?,
    val channelId: String?,
    val receivedAtMillis: Long,
    val isRead: Boolean = false,
    val isSeedData: Boolean = false
)
