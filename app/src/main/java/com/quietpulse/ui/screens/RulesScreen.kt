package com.quietpulse.ui.screens

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.ui.components.Formatters
import com.quietpulse.ui.components.RuleEditorSheet
import com.quietpulse.ui.theme.TabularBadgeStyle
import com.quietpulse.ui.viewmodel.RulesUiState

@Composable
fun RulesScreen(
    state: RulesUiState,
    editingRule: RuleEntity?,
    onOpenEditor: (RuleEntity) -> Unit,
    onDismissEditor: () -> Unit,
    onSaveRule: (RuleEntity) -> Unit,
    onToggleRule: (RuleEntity, Boolean) -> Unit,
    onDeleteRule: (RuleEntity) -> Unit,
    onMoveRule: (Int, Int) -> Unit,
    onUpdateSandbox: (packageName: String, title: String, body: String, channel: String, category: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onOpenEditor(RuleEntity(name = "")) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add rule")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Priority Rule Engine", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Evaluated top-to-bottom. Long-press & drag or use arrows to reorder priority.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.rules.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No custom rules defined", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Create your first rule to auto-batch work chat, allow OTPs, or mute retail promos.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = { onOpenEditor(RuleEntity(name = "")) }) {
                                Text("Create First Rule")
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(state.rules, key = { _, rule -> rule.id }) { index, rule ->
                    val isDragging = draggedIndex == index
                    Surface(
                        onClick = { onOpenEditor(rule) },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                shadowElevation = if (isDragging) 12f else 0f
                            }
                            .pointerInput(state.rules.size, index) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggedIndex = index
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggedIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggedIndex = null
                                        dragOffsetY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        val thresholdPx = 110f
                                        val current = draggedIndex ?: return@detectDragGesturesAfterLongPress
                                        if (dragOffsetY > thresholdPx && current < state.rules.lastIndex) {
                                            onMoveRule(current, current + 1)
                                            draggedIndex = current + 1
                                            dragOffsetY = 0f
                                        } else if (dragOffsetY < -thresholdPx && current > 0) {
                                            onMoveRule(current, current - 1)
                                            draggedIndex = current - 1
                                            dragOffsetY = 0f
                                        }
                                    }
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = "Drag priority",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "#${index + 1}",
                                        style = TabularBadgeStyle,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = rule.name,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onToggleRule(rule, it) }
                                )
                            }

                            Text(
                                text = "${rule.operator.name} · ${Formatters.actionLabel(rule.action)}${if (rule.isRegex) " · Regex" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                IconButton(
                                    onClick = { onMoveRule(index, index - 1) },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move priority up")
                                }
                                IconButton(
                                    onClick = { onMoveRule(index, index + 1) },
                                    enabled = index < state.rules.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move priority down")
                                }
                                IconButton(onClick = { onDeleteRule(rule) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete rule",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Science,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text("Test Rule Sandbox", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = state.testAppPackage,
                            onValueChange = {
                                onUpdateSandbox(it, state.testTitle, state.testBody, state.testChannel, state.testCategory)
                            },
                            label = { Text("Sample Package Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = state.testTitle,
                            onValueChange = {
                                onUpdateSandbox(state.testAppPackage, it, state.testBody, state.testChannel, state.testCategory)
                            },
                            label = { Text("Sample Title / Sender") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = state.testBody,
                            onValueChange = {
                                onUpdateSandbox(state.testAppPackage, state.testTitle, it, state.testChannel, state.testCategory)
                            },
                            label = { Text("Sample Body Text") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.testChannel,
                                onValueChange = {
                                    onUpdateSandbox(state.testAppPackage, state.testTitle, state.testBody, it, state.testCategory)
                                },
                                label = { Text("Channel") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = state.testCategory,
                                onValueChange = {
                                    onUpdateSandbox(state.testAppPackage, state.testTitle, state.testBody, state.testChannel, it)
                                },
                                label = { Text("Category") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        state.testOutcome?.let { outcome ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = outcome.matchedRuleName?.let { "Matched: $it" } ?: "No rule matched",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Resulting action: ${Formatters.actionLabel(outcome.action)}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    outcome.conditionBreakdown.forEach { reason ->
                                        Text(
                                            text = reason,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(64.dp))
            }
        }
    }

    editingRule?.let { rule ->
        RuleEditorSheet(
            initialRule = rule,
            schedules = state.schedules,
            onDismiss = onDismissEditor,
            onSave = onSaveRule
        )
    }
}
