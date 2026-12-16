package com.quietpulse.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class LogicalOperator {
    AND,
    OR
}

enum class RuleAction {
    ALLOW_IMMEDIATELY,
    BATCH_INTO_DIGEST,
    AUTO_SNOOZE,
    MUTE_SILENTLY,
    DISMISS
}

enum class SnoozePreset(val label: String) {
    FIFTEEN_MIN("15 min"),
    ONE_HOUR("1 hour"),
    TONIGHT_8PM("Tonight at 8:00 PM"),
    TOMORROW_8AM("Tomorrow at 8:00 AM");

    fun computeWakeUpMillis(nowMillis: Long = System.currentTimeMillis(), zoneId: ZoneId = ZoneId.systemDefault()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val target: ZonedDateTime = when (this) {
            FIFTEEN_MIN -> now.plusMinutes(15)
            ONE_HOUR -> now.plusHours(1)
            TONIGHT_8PM -> {
                val today8Pm = now.with(LocalTime.of(20, 0)).withSecond(0).withNano(0)
                if (today8Pm.isAfter(now.plusMinutes(5))) today8Pm else today8Pm.plusDays(1)
            }
            TOMORROW_8AM -> {
                LocalDate.from(now).plusDays(1).atTime(8, 0).atZone(zoneId)
            }
        }
        return target.toInstant().toEpochMilli()
    }
}

data class NotificationPayload(
    val packageName: String,
    val appName: String,
    val title: String,
    val body: String,
    val category: String?,
    val channelId: String?,
    val timestampMillis: Long = System.currentTimeMillis(),
    val actionLabels: List<String> = emptyList(),
    val sbnKey: String = ""
)

data class RuleEvaluationOutcome(
    val matchedRuleId: Long?,
    val matchedRuleName: String?,
    val action: RuleAction,
    val targetDigestId: Long?,
    val snoozeDurationMinutes: Int,
    val conditionBreakdown: List<String>
)

data class PermissionStatus(
    val notificationListenerGranted: Boolean,
    val postNotificationsGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val batteryOptimizationExempt: Boolean
) {
    val allCriticalGranted: Boolean
        get() = notificationListenerGranted && postNotificationsGranted
}

object DayOfWeekMask {
    fun encode(days: Set<DayOfWeek>): Int {
        var mask = 0
        days.forEach { day ->
            mask = mask or (1 shl (day.value - 1))
        }
        return mask
    }

    fun decode(mask: Int): Set<DayOfWeek> {
        return DayOfWeek.entries.filter { day ->
            (mask and (1 shl (day.value - 1))) != 0
        }.toSet()
    }

    fun contains(mask: Int, day: DayOfWeek): Boolean {
        return (mask and (1 shl (day.value - 1))) != 0
    }

    const val ALL_DAYS: Int = 0b1111111
    const val WEEKDAYS: Int = 0b0011111
    const val WEEKENDS: Int = 0b1100000
}
