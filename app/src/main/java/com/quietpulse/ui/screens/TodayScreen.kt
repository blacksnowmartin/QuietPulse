package com.quietpulse.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quietpulse.data.local.entity.NotificationLogEntity
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.domain.model.RuleAction
import com.quietpulse.ui.components.Formatters
import com.quietpulse.ui.components.SnoozePickerSheet
import com.quietpulse.ui.theme.TabularHeadlineStyle
import com.quietpulse.ui.viewmodel.TodayUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    onToggleFiltering: (Boolean) -> Unit,
    onSnoozeLog: (NotificationLogEntity, Long) -> Unit,
    onBatchLog: (NotificationLogEntity, Long) -> Unit,
    onDismissLog: (Long) -> Unit,
    onCreateRuleFromLog: (RuleEntity) -> Unit,
    onOpenPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    var snoozeTarget by remember { mutableStateOf<NotificationLogEntity?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "QuietPulse",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "On-device notification shield",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenPermissions) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Permissions checklist",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Next Scheduled Digest",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = state.nextDigestName ?: "No active schedule",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        AnimatedContent(
                            targetState = state.nextDigestCountdownMillis,
                            label = "digest_countdown"
                        ) { remaining ->
                            Text(
                                text = remaining?.let { Formatters.formatCountdown(it) } ?: "--:--",
                                style = TabularHeadlineStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (state.filteringActive) "Filtering Active" else "Filtering Paused",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${state.pendingBatchedCount} queued in digests",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.filteringActive,
                            onCheckedChange = onToggleFiltering
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Recent Intercepted Activity",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (state.recentLogs.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No intercepted notifications yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Grant Notification Access or enable preview seed data in Digests to inspect rule actions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onOpenPermissions) {
                            Text("Check Permissions")
                        }
                    }
                }
            }
        } else {
            items(state.recentLogs, key = { it.id }) { log ->
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        when (value) {
                            SwipeToDismissBoxValue.StartToEnd -> {
                                snoozeTarget = log
                                false
                            }
                            SwipeToDismissBoxValue.EndToStart -> {
                                val scheduleId = state.schedules.firstOrNull()?.id ?: 1L
                                onBatchLog(log, scheduleId)
                                onDismissLog(log.id)
                                true
                            }
                            SwipeToDismissBoxValue.Settled -> false
                        }
                    }
                )

                SwipeToDismissBox(
                    state = dismissState,
                    backgroundContent = {
                        val isSnooze = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSnooze) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.secondaryContainer
                                )
                                .padding(horizontal = 20.dp),
                            contentAlignment = if (isSnooze) Alignment.CenterStart else Alignment.CenterEnd
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSnooze) Icons.Rounded.Schedule else Icons.Rounded.Archive,
                                    contentDescription = null
                                )
                                Text(if (isSnooze) "Snooze" else "Batch")
                            }
                        }
                    }
                ) {
                    NotificationLogCard(
                        log = log,
                        onSnooze = { snoozeTarget = log },
                        onBatch = {
                            val scheduleId = state.schedules.firstOrNull()?.id ?: 1L
                            onBatchLog(log, scheduleId)
                        },
                        onCreateRule = {
                            onCreateRuleFromLog(
                                RuleEntity(
                                    name = "Filter ${log.appName}",
                                    packageNamesCsv = log.packageName,
                                    action = RuleAction.BATCH_INTO_DIGEST,
                                    targetDigestId = state.schedules.firstOrNull()?.id
                                )
                            )
                        }
                    )
                }
            }
        }
    }

    snoozeTarget?.let { target ->
        SnoozePickerSheet(
            title = "${target.appName} — ${target.title}",
            onDismiss = { snoozeTarget = null },
            onSelectWakeUpMillis = { wakeUpAt ->
                onSnoozeLog(target, wakeUpAt)
            }
        )
    }
}

@Composable
private fun NotificationLogCard(
    log: NotificationLogEntity,
    onSnooze: () -> Unit,
    onBatch: () -> Unit,
    onCreateRule: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${log.appName} · ${Formatters.formatTimestamp(log.receivedAtMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = Formatters.actionLabel(log.actionTaken),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = log.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (log.body.isNotBlank()) {
                Text(
                    text = log.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TextButton(onClick = onSnooze) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Snooze")
                }
                TextButton(onClick = onBatch) {
                    Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Batch")
                }
                TextButton(onClick = onCreateRule) {
                    Icon(Icons.Rounded.Rule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Rule")
                }
            }
        }
    }
}
