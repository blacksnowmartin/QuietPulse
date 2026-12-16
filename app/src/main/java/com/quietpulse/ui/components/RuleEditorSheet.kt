package com.quietpulse.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.domain.model.DayOfWeekMask
import com.quietpulse.domain.model.LogicalOperator
import com.quietpulse.domain.model.RuleAction
import java.time.DayOfWeek

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditorSheet(
    initialRule: RuleEntity,
    schedules: List<BatchScheduleEntity>,
    onDismiss: () -> Unit,
    onSave: (RuleEntity) -> Unit
) {
    var name by remember { mutableStateOf(initialRule.name) }
    var operator by remember { mutableStateOf(initialRule.operator) }
    var packageNames by remember { mutableStateOf(initialRule.packageNamesCsv) }
    var titleKeywords by remember { mutableStateOf(initialRule.titleKeywordsCsv) }
    var bodyKeywords by remember { mutableStateOf(initialRule.bodyKeywordsCsv) }
    var isRegex by remember { mutableStateOf(initialRule.isRegex) }
    var channels by remember { mutableStateOf(initialRule.channelsCsv) }
    var categories by remember { mutableStateOf(initialRule.categoriesCsv) }
    var useTimeWindow by remember { mutableStateOf(initialRule.startTimeMinutes != null) }
    var startHour by remember { mutableIntStateOf((initialRule.startTimeMinutes ?: (22 * 60)) / 60) }
    var endHour by remember { mutableIntStateOf((initialRule.endTimeMinutes ?: (7 * 60)) / 60) }
    var daysMask by remember { mutableIntStateOf(initialRule.daysOfWeekMask) }
    var action by remember { mutableStateOf(initialRule.action) }
    var targetDigestId by remember { mutableStateOf(initialRule.targetDigestId ?: schedules.firstOrNull()?.id) }
    var snoozeMinutes by remember { mutableIntStateOf(initialRule.snoozeDurationMinutes.coerceAtLeast(15)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialRule.id == 0L) "Create Notification Rule" else "Edit Rule",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Rule name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Condition logic", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LogicalOperator.entries.forEach { op ->
                        FilterChip(
                            selected = operator == op,
                            onClick = { operator = op },
                            label = { Text(op.name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = packageNames,
                onValueChange = { packageNames = it },
                label = { Text("App packages (comma-separated)") },
                placeholder = { Text("com.Slack, com.whatsapp") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = titleKeywords,
                onValueChange = { titleKeywords = it },
                label = { Text("Title / sender keywords") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = bodyKeywords,
                onValueChange = { bodyKeywords = it },
                label = { Text("Body keywords or pattern") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Enable Regex Matching", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Evaluate title & body keywords as regular expressions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isRegex, onCheckedChange = { isRegex = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = channels,
                    onValueChange = { channels = it },
                    label = { Text("Channel IDs") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = categories,
                    onValueChange = { categories = it },
                    label = { Text("Categories") },
                    placeholder = { Text("msg, promo, email") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Restrict to time window", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = useTimeWindow, onCheckedChange = { useTimeWindow = it })
            }

            if (useTimeWindow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = startHour.toString(),
                        onValueChange = { startHour = it.toIntOrNull()?.coerceIn(0, 23) ?: 0 },
                        label = { Text("Start hour (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHour.toString(),
                        onValueChange = { endHour = it.toIntOrNull()?.coerceIn(0, 23) ?: 0 },
                        label = { Text("End hour (0-23)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text("Active days", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { day ->
                    val selected = DayOfWeekMask.contains(daysMask, day)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val bit = 1 shl (day.value - 1)
                            daysMask = if (selected) daysMask and bit.inv() else daysMask or bit
                        },
                        label = { Text(day.name.take(3)) }
                    )
                }
            }

            Text("Action when matched", style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RuleAction.entries.forEach { candidate ->
                    FilterChip(
                        selected = action == candidate,
                        onClick = { action = candidate },
                        label = { Text(Formatters.actionLabel(candidate)) }
                    )
                }
            }

            if (action == RuleAction.BATCH_INTO_DIGEST && schedules.isNotEmpty()) {
                Text("Target digest schedule", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    schedules.forEach { schedule ->
                        FilterChip(
                            selected = targetDigestId == schedule.id,
                            onClick = { targetDigestId = schedule.id },
                            label = { Text(schedule.name) }
                        )
                    }
                }
            }

            if (action == RuleAction.AUTO_SNOOZE) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 60, 240, 720).forEach { mins ->
                        FilterChip(
                            selected = snoozeMinutes == mins,
                            onClick = { snoozeMinutes = mins },
                            label = { Text(if (mins >= 60) "${mins / 60}h" else "${mins}m") }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            initialRule.copy(
                                name = name.ifBlank { "Untitled Rule" },
                                operator = operator,
                                packageNamesCsv = packageNames,
                                titleKeywordsCsv = titleKeywords,
                                bodyKeywordsCsv = bodyKeywords,
                                isRegex = isRegex,
                                channelsCsv = channels,
                                categoriesCsv = categories,
                                startTimeMinutes = if (useTimeWindow) startHour * 60 else null,
                                endTimeMinutes = if (useTimeWindow) endHour * 60 else null,
                                daysOfWeekMask = if (daysMask == 0) DayOfWeekMask.ALL_DAYS else daysMask,
                                action = action,
                                targetDigestId = if (action == RuleAction.BATCH_INTO_DIGEST) targetDigestId else null,
                                snoozeDurationMinutes = snoozeMinutes
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Rule")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
