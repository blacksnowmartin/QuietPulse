package com.quietpulse

import android.app.Application
import com.quietpulse.data.local.QuietPulseDatabase
import com.quietpulse.data.preferences.SettingsDataStore
import com.quietpulse.data.repository.QuietPulseRepository
import com.quietpulse.domain.engine.RuleMatchingEngine
import com.quietpulse.domain.scheduler.NotificationScheduler
import com.quietpulse.service.AlarmAndWorkNotificationScheduler
import com.quietpulse.service.NotificationPoster
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: QuietPulseDatabase = QuietPulseDatabase.getInstance(application)
    val settingsDataStore: SettingsDataStore = SettingsDataStore(application)
    val scheduler: NotificationScheduler = AlarmAndWorkNotificationScheduler(application)
    val ruleEngine: RuleMatchingEngine = RuleMatchingEngine()
    val repository: QuietPulseRepository = QuietPulseRepository(
        db = database,
        settingsDataStore = settingsDataStore,
        scheduler = scheduler
    )
}

class QuietPulseApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        NotificationPoster.createChannels(this)
        container = AppContainer(this)
        appScope.launch {
            container.repository.ensureDefaultSchedulesAndRules()
        }
    }
}
