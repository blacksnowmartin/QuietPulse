package com.quietpulse.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "quietpulse_settings")

data class QuietPulseSettings(
    val filteringActive: Boolean = true,
    val debugSeedDataEnabled: Boolean = false,
    val onboardingDismissed: Boolean = false,
    val defaultSnoozeMinutes: Int = 60
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val FILTERING_ACTIVE = booleanPreferencesKey("filtering_active")
        val DEBUG_SEED_DATA = booleanPreferencesKey("debug_seed_data")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
        val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
    }

    val settingsFlow: Flow<QuietPulseSettings> = context.dataStore.data.map { prefs ->
        QuietPulseSettings(
            filteringActive = prefs[Keys.FILTERING_ACTIVE] ?: true,
            debugSeedDataEnabled = prefs[Keys.DEBUG_SEED_DATA] ?: false,
            onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
            defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE_MINUTES] ?: 60
        )
    }

    suspend fun setFilteringActive(active: Boolean) {
        context.dataStore.edit { it[Keys.FILTERING_ACTIVE] = active }
    }

    suspend fun setDebugSeedDataEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEBUG_SEED_DATA] = enabled }
    }

    suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DISMISSED] = dismissed }
    }

    suspend fun setDefaultSnoozeMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_SNOOZE_MINUTES] = minutes }
    }
}
