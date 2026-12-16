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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quietpulse.domain.model.SnoozePreset
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SnoozePickerSheet(
    title: String,
    onDismiss: () -> Unit,
    onSelectWakeUpMillis: (Long) -> Unit
) {
    var showCustomPicker by remember { mutableStateOf(false) }
    var customTomorrow by remember { mutableStateOf(false) }
    val timePickerState = rememberTimePickerState(initialHour = 9, initialMinute = 0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Snooze notification",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            if (!showCustomPicker) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SnoozePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                onSelectWakeUpMillis(preset.computeWakeUpMillis())
                                onDismiss()
                            },
                            label = { Text(preset.label) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showCustomPicker = true },
                        label = { Text("Custom date & time") }
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !customTomorrow,
                        onClick = { customTomorrow = false },
                        label = { Text("Today") }
                    )
                    FilterChip(
                        selected = customTomorrow,
                        onClick = { customTomorrow = true },
                        label = { Text("Tomorrow") }
                    )
                }
                TimePicker(state = timePickerState)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { showCustomPicker = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Back")
                    }
                    Button(
                        onClick = {
                            val date = if (customTomorrow) LocalDate.now().plusDays(1) else LocalDate.now()
                            var target = date.atTime(LocalTime.of(timePickerState.hour, timePickerState.minute))
                                .atZone(ZoneId.systemDefault())
                            if (!customTomorrow && target.toInstant().toEpochMilli() <= System.currentTimeMillis()) {
                                target = target.plusDays(1)
                            }
                            onSelectWakeUpMillis(target.toInstant().toEpochMilli())
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Schedule Snooze")
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
