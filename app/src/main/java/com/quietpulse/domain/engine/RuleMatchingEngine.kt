package com.quietpulse.domain.engine

import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.domain.model.DayOfWeekMask
import com.quietpulse.domain.model.LogicalOperator
import com.quietpulse.domain.model.NotificationPayload
import com.quietpulse.domain.model.RuleAction
import com.quietpulse.domain.model.RuleEvaluationOutcome
import java.time.Instant
import java.time.ZoneId
import java.util.regex.PatternSyntaxException

class RuleMatchingEngine(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {

    fun evaluate(
        payload: NotificationPayload,
        rules: List<RuleEntity>
    ): RuleEvaluationOutcome {
        val orderedRules = rules
            .filter { it.enabled }
            .sortedWith(compareBy<RuleEntity> { it.priority }.thenBy { it.id })

        for (rule in orderedRules) {
            val match = matchesRule(payload, rule)
            if (match.matched) {
                return RuleEvaluationOutcome(
                    matchedRuleId = rule.id,
                    matchedRuleName = rule.name,
                    action = rule.action,
                    targetDigestId = rule.targetDigestId,
                    snoozeDurationMinutes = rule.snoozeDurationMinutes,
                    conditionBreakdown = match.reasons
                )
            }
        }

        return RuleEvaluationOutcome(
            matchedRuleId = null,
            matchedRuleName = null,
            action = RuleAction.ALLOW_IMMEDIATELY,
            targetDigestId = null,
            snoozeDurationMinutes = 0,
            conditionBreakdown = listOf("No matching rule — allowed by default")
        )
    }

    internal fun matchesRule(payload: NotificationPayload, rule: RuleEntity): RuleMatchDetail {
        val checks = mutableListOf<Pair<String, Boolean>>()

        val packages = parseCsv(rule.packageNamesCsv)
        if (packages.isNotEmpty()) {
            val matched = packages.any { pkg ->
                payload.packageName.equals(pkg, ignoreCase = true)
            }
            checks += ("Package in ${packages.joinToString()}" to matched)
        }

        val titleKeywords = parseCsv(rule.titleKeywordsCsv)
        if (titleKeywords.isNotEmpty()) {
            val matched = matchesKeywords(payload.title, titleKeywords, rule.isRegex)
            checks += ("Title matches ${titleKeywords.joinToString()}" to matched)
        }

        val bodyKeywords = parseCsv(rule.bodyKeywordsCsv)
        if (bodyKeywords.isNotEmpty()) {
            val matched = matchesKeywords(payload.body, bodyKeywords, rule.isRegex)
            checks += ("Body matches ${bodyKeywords.joinToString()}" to matched)
        }

        val channels = parseCsv(rule.channelsCsv)
        if (channels.isNotEmpty()) {
            val channel = payload.channelId.orEmpty()
            val matched = channels.any { channel.equals(it, ignoreCase = true) }
            checks += ("Channel in ${channels.joinToString()}" to matched)
        }

        val categories = parseCsv(rule.categoriesCsv)
        if (categories.isNotEmpty()) {
            val category = payload.category.orEmpty()
            val matched = categories.any { category.equals(it, ignoreCase = true) }
            checks += ("Category in ${categories.joinToString()}" to matched)
        }

        val zonedTime = Instant.ofEpochMilli(payload.timestampMillis).atZone(zoneId)

        if (rule.startTimeMinutes != null && rule.endTimeMinutes != null) {
            val currentMinutes = zonedTime.hour * 60 + zonedTime.minute
            val matched = isWithinTimeWindow(currentMinutes, rule.startTimeMinutes, rule.endTimeMinutes)
            checks += ("Time window ${formatMinutes(rule.startTimeMinutes)}-${formatMinutes(rule.endTimeMinutes)}" to matched)
        }

        if (rule.daysOfWeekMask != DayOfWeekMask.ALL_DAYS) {
            val matched = DayOfWeekMask.contains(rule.daysOfWeekMask, zonedTime.dayOfWeek)
            checks += ("Day of week (${zonedTime.dayOfWeek.name.take(3)})" to matched)
        }

        if (checks.isEmpty()) {
            return RuleMatchDetail(matched = false, reasons = listOf("Rule has no active conditions"))
        }

        val overallMatch = when (rule.operator) {
            LogicalOperator.AND -> checks.all { it.second }
            LogicalOperator.OR -> checks.any { it.second }
        }

        val formattedReasons = checks.map { (label, passed) ->
            "${if (passed) "PASS" else "FAIL"}: $label"
        }

        return RuleMatchDetail(matched = overallMatch, reasons = formattedReasons)
    }

    private fun matchesKeywords(text: String, patterns: List<String>, isRegex: Boolean): Boolean {
        if (text.isBlank()) return false
        return patterns.any { pattern ->
            if (isRegex) {
                try {
                    Regex(pattern, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                        .containsMatchIn(text)
                } catch (_: PatternSyntaxException) {
                    false
                }
            } else {
                text.contains(pattern, ignoreCase = true)
            }
        }
    }

    private fun isWithinTimeWindow(current: Int, start: Int, end: Int): Boolean {
        return if (start <= end) {
            current in start..end
        } else {
            // Overnight wrap-around window, e.g. 22:00 (1320) to 07:00 (420)
            current >= start || current <= end
        }
    }

    private fun parseCsv(raw: String): List<String> {
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun formatMinutes(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 1439)
        return "%02d:%02d".format(clamped / 60, clamped % 60)
    }

    internal data class RuleMatchDetail(
        val matched: Boolean,
        val reasons: List<String>
    )
}
