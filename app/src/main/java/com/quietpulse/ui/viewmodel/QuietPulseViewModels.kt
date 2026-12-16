package com.quietpulse.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.quietpulse.QuietPulseApplication
import com.quietpulse.data.local.entity.BatchScheduleEntity
import com.quietpulse.data.local.entity.BatchedNotificationEntity
import com.quietpulse.data.local.entity.NotificationLogEntity
import com.quietpulse.data.local.entity.RuleEntity
import com.quietpulse.data.local.entity.SnoozedNotificationEntity
import com.quietpulse.data.preferences.QuietPulseSettings
import com.quietpulse.domain.engine.RuleMatchingEngine
import com.quietpulse.domain.model.LogicalOperator
import com.quietpulse.domain.model.NotificationPayload
import com.quietpulse.domain.model.PermissionStatus
import com.quietpulse.domain.model.RuleAction
import com.quietpulse.domain.model.RuleEvaluationOutcome
import com.quietpulse.service.NotificationPoster
import com.quietpulse.util.PermissionChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QuietPulseViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(TodayViewModel::class.java) -> TodayViewModel(application) as T
            modelClass.isAssignableFrom(RulesViewModel::class.java) -> RulesViewModel(application) as T
            modelClass.isAssignableFrom(SnoozedViewModel::class.java) -> SnoozedViewModel(application) as T
            modelClass.isAssignableFrom(DigestsViewModel::class.java) -> DigestsViewModel(application) as T
            modelClass.isAssignableFrom(OnboardingViewModel::class.java) -> OnboardingViewModel(application) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

private fun tickerFlow(periodMillis: Long = 1_000L) = flow {
    while (true) {
        emit(System.currentTimeMillis())
        delay(periodMillis)
    }
}

data class TodayUiState(
    val filteringActive: Boolean = true,
    val nextDigestName: String? = null,
    val nextDigestCountdownMillis: Long? = null,
    val pendingBatchedCount: Int = 0,
    val recentLogs: List<NotificationLogEntity> = emptyList(),
    val schedules: List<BatchScheduleEntity> = emptyList()
)

class TodayViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as QuietPulseApplication).container
    private val repo = container.repository

    val uiState: StateFlow<TodayUiState> = combine(
        repo.settingsFlow,
        repo.recentLogsFlow,
        repo.batchSchedulesFlow,
        repo.batchedNotificationsFlow,
        tickerFlow(1_000L)
    ) { settings, logs, schedules, batched, nowMillis ->
        val nextPair = schedules
            .filter { it.enabled }
            .mapNotNull { sched ->
                container.scheduler.computeNextDigestTriggerMillis(sched, nowMillis)?.let { sched to it }
            }
            .minByOrNull { it.second }

        TodayUiState(
            filteringActive = settings.filteringActive,
            nextDigestName = nextPair?.first?.name,
            nextDigestCountdownMillis = nextPair?.let { (it.second - nowMillis).coerceAtLeast(0L) },
            pendingBatchedCount = batched.count { !it.isRead },
            recentLogs = logs,
            schedules = schedules
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    fun setFilteringActive(active: Boolean) {
        viewModelScope.launch { repo.setFilteringActive(active) }
    }

    fun snoozeLogItem(log: NotificationLogEntity, wakeUpAtMillis: Long) {
        viewModelScope.launch {
            repo.snoozeNotification(
                SnoozedNotificationEntity(
                    sbnKey = log.sbnKey,
                    packageName = log.packageName,
                    appName = log.appName,
                    title = log.title,
                    body = log.body,
                    category = log.category,
                    channelId = log.channelId,
                    originalTimestampMillis = log.receivedAtMillis,
                    wakeUpAtMillis = wakeUpAtMillis
                )
            )
        }
    }

    fun batchLogItem(log: NotificationLogEntity, scheduleId: Long) {
        viewModelScope.launch {
            repo.enqueueForBatch(
                BatchedNotificationEntity(
                    scheduleId = scheduleId,
                    packageName = log.packageName,
                    appName = log.appName,
                    title = log.title,
                    body = log.body,
                    category = log.category,
                    channelId = log.channelId,
                    receivedAtMillis = log.receivedAtMillis
                )
            )
        }
    }

    fun dismissLogItem(logId: Long) {
        viewModelScope.launch { repo.deleteLog(logId) }
    }
}

data class RulesUiState(
    val rules: List<RuleEntity> = emptyList(),
    val schedules: List<BatchScheduleEntity> = emptyList(),
    val testAppPackage: String = "com.Slack",
    val testTitle: String = "#engineering",
    val testBody: String = "Deployment #412 succeeded on staging",
    val testChannel: String = "mentions",
    val testCategory: String = "msg",
    val testOutcome: RuleEvaluationOutcome? = null
)

class RulesViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as QuietPulseApplication).container
    private val repo = container.repository
    private val engine: RuleMatchingEngine = container.ruleEngine

    private val sandboxInput = MutableStateFlow(
        SandboxInput("com.Slack", "#engineering", "Deployment #412 succeeded on staging", "mentions", "msg")
    )

    val uiState: StateFlow<RulesUiState> = combine(
        repo.rulesFlow,
        repo.batchSchedulesFlow,
        sandboxInput
    ) { rules, schedules, input ->
        val outcome = engine.evaluate(
            payload = NotificationPayload(
                packageName = input.packageName,
                appName = input.packageName.substringAfterLast('.'),
                title = input.title,
                body = input.body,
                category = input.category.ifBlank { null },
                channelId = input.channel.ifBlank { null }
            ),
            rules = rules
        )
        RulesUiState(
            rules = rules,
            schedules = schedules,
            testAppPackage = input.packageName,
            testTitle = input.title,
            testBody = input.body,
            testChannel = input.channel,
            testCategory = input.category,
            testOutcome = outcome
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RulesUiState())

    fun updateSandbox(
        packageName: String = sandboxInput.value.packageName,
        title: String = sandboxInput.value.title,
        body: String = sandboxInput.value.body,
        channel: String = sandboxInput.value.channel,
        category: String = sandboxInput.value.category
    ) {
        sandboxInput.value = SandboxInput(packageName, title, body, channel, category)
    }

    fun saveRule(rule: RuleEntity) {
        viewModelScope.launch { repo.saveRule(rule) }
    }

    fun toggleRule(rule: RuleEntity, enabled: Boolean) {
        viewModelScope.launch { repo.toggleRuleEnabled(rule, enabled) }
    }

    fun deleteRule(rule: RuleEntity) {
        viewModelScope.launch { repo.deleteRule(rule) }
    }

    fun moveRule(fromIndex: Int, toIndex: Int) {
        val current = uiState.value.rules.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        viewModelScope.launch { repo.reorderRules(current) }
    }

    private data class SandboxInput(
        val packageName: String,
        val title: String,
        val body: String,
        val channel: String,
        val category: String
    )
}

data class SnoozedUiState(
    val items: List<SnoozedNotificationEntity> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis()
)

class SnoozedViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as QuietPulseApplication).container
    private val repo = container.repository

    val uiState: StateFlow<SnoozedUiState> = combine(
        repo.snoozedFlow,
        tickerFlow(1_000L)
    ) { items, now ->
        SnoozedUiState(items = items, nowMillis = now)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SnoozedUiState())

    fun unsnoozeNow(item: SnoozedNotificationEntity) {
        viewModelScope.launch {
            NotificationPoster.postSnoozedAlert(getApplication(), item)
            repo.removeSnoozed(item.id)
        }
    }

    fun dismissSnoozed(id: Long) {
        viewModelScope.launch { repo.removeSnoozed(id) }
    }
}

data class DigestsUiState(
    val schedules: List<BatchScheduleEntity> = emptyList(),
    val groupedUnread: Map<String, List<BatchedNotificationEntity>> = emptyMap(),
    val totalBatchedCount: Int = 0,
    val settings: QuietPulseSettings = QuietPulseSettings()
)

class DigestsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as QuietPulseApplication).container
    private val repo = container.repository

    val uiState: StateFlow<DigestsUiState> = combine(
        repo.batchSchedulesFlow,
        repo.batchedNotificationsFlow,
        repo.settingsFlow
    ) { schedules, batched, settings ->
        DigestsUiState(
            schedules = schedules,
            groupedUnread = batched.groupBy { it.appName },
            totalBatchedCount = batched.size,
            settings = settings
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DigestsUiState())

    fun saveSchedule(schedule: BatchScheduleEntity) {
        viewModelScope.launch { repo.saveBatchSchedule(schedule) }
    }

    fun toggleSchedule(schedule: BatchScheduleEntity, enabled: Boolean) {
        viewModelScope.launch { repo.toggleBatchSchedule(schedule, enabled) }
    }

    fun deleteSchedule(schedule: BatchScheduleEntity) {
        viewModelScope.launch { repo.deleteBatchSchedule(schedule) }
    }

    fun dismissBatchedItem(id: Long) {
        viewModelScope.launch { repo.deleteBatchedItem(id) }
    }

    fun clearAllBatched() {
        viewModelScope.launch { repo.clearAllBatched() }
    }

    fun setDebugSeedEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.toggleDebugSeedData(enabled) }
    }
}

class OnboardingViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as QuietPulseApplication).container
    private val _permissions = MutableStateFlow(PermissionChecker.checkAll(application))
    val permissions: StateFlow<PermissionStatus> = _permissions

    fun refreshPermissions() {
        _permissions.value = PermissionChecker.checkAll(getApplication())
    }

    fun dismissOnboarding() {
        viewModelScope.launch {
            container.repository.setOnboardingDismissed(true)
        }
    }
}
