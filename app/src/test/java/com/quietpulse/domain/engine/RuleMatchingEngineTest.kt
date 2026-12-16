package com.quietpulse.domain.engine

import com.google.common.truth.Truth.assertThat
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.domain.model.DayOfWeekMask
import com.quietpulse.domain.model.LogicalOperator
import com.quietpulse.domain.model.NotificationPayload
import com.quietpulse.domain.model.RuleAction
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class RuleMatchingEngineTest {

    private val zone = ZoneId.of("UTC")
    private val engine = RuleMatchingEngine(zoneId = zone)

    private fun timestampAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    @Test
    fun `priority order determines winning rule deterministically`() {
        val batchAllSlack = RuleEntity(
            id = 1,
            name = "Batch Slack",
            priority = 2,
            operator = LogicalOperator.AND,
            packageNamesCsv = "com.Slack",
            action = RuleAction.BATCH_INTO_DIGEST,
            targetDigestId = 10L
        )
        val allowUrgentSlack = RuleEntity(
            id = 2,
            name = "Urgent Slack Override",
            priority = 1,
            operator = LogicalOperator.AND,
            packageNamesCsv = "com.Slack",
            bodyKeywordsCsv = "SEV1,incident",
            action = RuleAction.ALLOW_IMMEDIATELY
        )

        val payload = NotificationPayload(
            packageName = "com.slack",
            appName = "Slack",
            title = "#ops-alerts",
            body = "SEV1 incident triggered on api-gateway",
            category = "msg",
            channelId = "mentions"
        )

        val outcome = engine.evaluate(payload, listOf(batchAllSlack, allowUrgentSlack))

        assertThat(outcome.matchedRuleId).isEqualTo(2L)
        assertThat(outcome.action).isEqualTo(RuleAction.ALLOW_IMMEDIATELY)
    }

    @Test
    fun `disabled rules are skipped even when priority is highest`() {
        val disabledRule = RuleEntity(
            id = 1,
            name = "Disabled Dismiss",
            enabled = false,
            priority = 0,
            packageNamesCsv = "com.example.mail",
            action = RuleAction.DISMISS
        )
        val fallbackMute = RuleEntity(
            id = 2,
            name = "Mute Mail",
            enabled = true,
            priority = 1,
            packageNamesCsv = "com.example.mail",
            action = RuleAction.MUTE_SILENTLY
        )

        val payload = NotificationPayload(
            packageName = "com.example.mail",
            appName = "Mail",
            title = "Weekly digest",
            body = "Summary",
            category = "email",
            channelId = "inbox"
        )

        val outcome = engine.evaluate(payload, listOf(disabledRule, fallbackMute))
        assertThat(outcome.matchedRuleId).isEqualTo(2L)
        assertThat(outcome.action).isEqualTo(RuleAction.MUTE_SILENTLY)
    }

    @Test
    fun `regex matching handles complex OTP patterns and rejects malformed regex safely`() {
        val otpRule = RuleEntity(
            id = 10,
            name = "Allow OTP Codes",
            priority = 0,
            operator = LogicalOperator.AND,
            bodyKeywordsCsv = "\\b\\d{6}\\b.*verification",
            isRegex = true,
            action = RuleAction.ALLOW_IMMEDIATELY
        )
        val brokenRegexRule = RuleEntity(
            id = 11,
            name = "Broken Regex",
            priority = 1,
            operator = LogicalOperator.AND,
            titleKeywordsCsv = "[unclosed(",
            isRegex = true,
            action = RuleAction.DISMISS
        )

        val otpPayload = NotificationPayload(
            packageName = "com.google.android.apps.messaging",
            appName = "Messages",
            title = "Auth",
            body = "Your 482910 verification code expires in 5 min.",
            category = "msg",
            channelId = "sms"
        )

        val otpOutcome = engine.evaluate(otpPayload, listOf(brokenRegexRule, otpRule))
        assertThat(otpOutcome.matchedRuleId).isEqualTo(10L)
        assertThat(otpOutcome.action).isEqualTo(RuleAction.ALLOW_IMMEDIATELY)

        val nonMatchingPayload = otpPayload.copy(body = "Hello there")
        val fallbackOutcome = engine.evaluate(nonMatchingPayload, listOf(brokenRegexRule, otpRule))
        assertThat(fallbackOutcome.matchedRuleId).isNull()
        assertThat(fallbackOutcome.action).isEqualTo(RuleAction.ALLOW_IMMEDIATELY)
    }

    @Test
    fun `AND versus OR operator evaluation`() {
        val orRule = RuleEntity(
            id = 5,
            name = "Promo OR Social",
            priority = 0,
            operator = LogicalOperator.OR,
            categoriesCsv = "promo,social",
            titleKeywordsCsv = "flash sale",
            action = RuleAction.DISMISS
        )

        val onlyCategoryMatches = NotificationPayload(
            packageName = "com.shop.app",
            appName = "Shop",
            title = "New arrivals",
            body = "Check out winter jackets",
            category = "promo",
            channelId = "deals"
        )

        assertThat(engine.evaluate(onlyCategoryMatches, listOf(orRule)).matchedRuleId).isEqualTo(5L)

        val andRule = orRule.copy(operator = LogicalOperator.AND)
        assertThat(engine.evaluate(onlyCategoryMatches, listOf(andRule)).matchedRuleId).isNull()
    }

    @Test
    fun `overnight time window and day of week mask match accurately`() {
        // 2026-12-16 is a Wednesday
        val wednesdayNight = timestampAt(2026, 12, 16, 23, 30)
        val wednesdayAfternoon = timestampAt(2026, 12, 16, 14, 15)

        val nightAutoSnooze = RuleEntity(
            id = 7,
            name = "Quiet Hours Auto Snooze",
            priority = 0,
            operator = LogicalOperator.AND,
            packageNamesCsv = "com.work.chat",
            startTimeMinutes = 22 * 60,
            endTimeMinutes = 7 * 60,
            daysOfWeekMask = DayOfWeekMask.encode(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY)),
            action = RuleAction.AUTO_SNOOZE,
            snoozeDurationMinutes = 480
        )

        val nightPayload = NotificationPayload(
            packageName = "com.work.chat",
            appName = "Work Chat",
            title = "Alex",
            body = "Can you review PR #42?",
            category = "msg",
            channelId = "dm",
            timestampMillis = wednesdayNight
        )

        val dayPayload = nightPayload.copy(timestampMillis = wednesdayAfternoon)

        assertThat(engine.evaluate(nightPayload, listOf(nightAutoSnooze)).action)
            .isEqualTo(RuleAction.AUTO_SNOOZE)
        assertThat(engine.evaluate(dayPayload, listOf(nightAutoSnooze)).matchedRuleId)
            .isNull()
    }
}
