package com.quietpulse.ui.components

import com.quietpulse.domain.model.DayOfWeekMask
import com.quietpulse.domain.model.RuleAction
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("EEE, h:mm a", Locale.getDefault())

    fun formatCountdown(millisRemaining: Long): String {
        val totalSeconds = (millisRemaining / 1_000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%02d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatTimeOfDay(hour: Int, minute: Int): String {
        val period = if (hour < 12) "AM" else "PM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return "%d:%02d %s".format(displayHour, minute, period)
    }

    fun formatTimestamp(millis: Long): String {
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(timeFormatter)
    }

    fun formatWakeUp(millis: Long): String {
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneId.systemDefault())
            .format(dateTimeFormatter)
    }

    fun formatDaysMask(mask: Int): String {
        return when (mask) {
            DayOfWeekMask.ALL_DAYS -> "Every day"
            DayOfWeekMask.WEEKDAYS -> "Weekdays"
            DayOfWeekMask.WEEKENDS -> "Weekends"
            0 -> "No days selected"
            else -> DayOfWeek.entries
                .filter { DayOfWeekMask.contains(mask, it) }
                .joinToString(", ") { it.name.take(3).lowercase().replaceFirstChar(Char::uppercase) }
        }
    }

    fun actionLabel(action: RuleAction): String = when (action) {
        RuleAction.ALLOW_IMMEDIATELY -> "Allow immediately"
        RuleAction.BATCH_INTO_DIGEST -> "Batch into digest"
        RuleAction.AUTO_SNOOZE -> "Auto-snooze"
        RuleAction.MUTE_SILENTLY -> "Mute silently"
        RuleAction.DISMISS -> "Dismiss"
    }
}
