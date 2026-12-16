package com.quietpulse.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.quietpulse.QuietPulseApplication
import com.quietpulse.data.local.entity.BatchedNotificationEntity
import com.quietpulse.data.local.entity.NotificationLogEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity
import com.quietpulse.domain.model.NotificationPayload
import com.quietpulse.domain.model.RuleAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class QuietPulseNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == packageName) return

        val notification = sbn.notification ?: return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        if ((notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val regularText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val body = (bigText?.takeIf { it.isNotEmpty() } ?: regularText).orEmpty()

        val actionLabels = notification.actions
            ?.mapNotNull { it.title?.toString()?.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        val appName = resolveAppName(sbn.packageName)

        val payload = NotificationPayload(
            packageName = sbn.packageName,
            appName = appName,
            title = title.ifEmpty { appName },
            body = body,
            category = notification.category,
            channelId = notification.channelId,
            timestampMillis = sbn.postTime,
            actionLabels = actionLabels,
            sbnKey = sbn.key
        )

        val app = applicationContext as QuietPulseApplication
        val repo = app.container.repository
        val engine = app.container.ruleEngine

        serviceScope.launch {
            val settings = repo.settingsFlow.first()
            if (!settings.filteringActive) return@launch

            val rules = repo.getEnabledRulesOrdered()
            val outcome = engine.evaluate(payload, rules)

            repo.logNotification(
                NotificationLogEntity(
                    sbnKey = payload.sbnKey,
                    packageName = payload.packageName,
                    appName = payload.appName,
                    title = payload.title,
                    body = payload.body,
                    category = payload.category,
                    channelId = payload.channelId,
                    receivedAtMillis = payload.timestampMillis,
                    matchedRuleId = outcome.matchedRuleId,
                    matchedRuleName = outcome.matchedRuleName,
                    actionTaken = outcome.action
                )
            )

            when (outcome.action) {
                RuleAction.ALLOW_IMMEDIATELY -> {
                    // Leave notification untouched in the system shade
                }
                RuleAction.BATCH_INTO_DIGEST -> {
                    cancelNotification(sbn.key)
                    val schedules = repo.getEnabledBatchSchedules()
                    val scheduleId = outcome.targetDigestId
                        ?.takeIf { target -> schedules.any { it.id == target } }
                        ?: schedules.firstOrNull()?.id
                        ?: 1L
                    repo.enqueueForBatch(
                        BatchedNotificationEntity(
                            scheduleId = scheduleId,
                            packageName = payload.packageName,
                            appName = payload.appName,
                            title = payload.title,
                            body = payload.body,
                            category = payload.category,
                            channelId = payload.channelId,
                            receivedAtMillis = payload.timestampMillis
                        )
                    )
                }
                RuleAction.AUTO_SNOOZE -> {
                    cancelNotification(sbn.key)
                    val snoozeMinutes = outcome.snoozeDurationMinutes.coerceAtLeast(5)
                    val wakeUpAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
                    repo.snoozeNotification(
                        SnoozedNotificationEntity(
                            sbnKey = payload.sbnKey,
                            packageName = payload.packageName,
                            appName = payload.appName,
                            title = payload.title,
                            body = payload.body,
                            category = payload.category,
                            channelId = payload.channelId,
                            originalTimestampMillis = payload.timestampMillis,
                            wakeUpAtMillis = wakeUpAt,
                            actionLabelsCsv = payload.actionLabels.joinToString(",")
                        )
                    )
                }
                RuleAction.MUTE_SILENTLY,
                RuleAction.DISMISS -> {
                    cancelNotification(sbn.key)
                }
            }
        }
    }

    private fun resolveAppName(pkg: String): String {
        return try {
            val info = packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
