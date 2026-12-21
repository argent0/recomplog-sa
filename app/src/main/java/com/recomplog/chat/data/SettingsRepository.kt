package com.recomplog.chat.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
)

data class AppSettings(
    val frozenRetentionDays: Int = SettingsRepository.DEFAULT_FROZEN_RETENTION_DAYS,
    /** Global default for the per-screen help overlay. Default off. */
    val helpEnabled: Boolean = SettingsRepository.DEFAULT_HELP_ENABLED,
)

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<AppSettings> =
        dataStore.data.map { prefs ->
            AppSettings(
                frozenRetentionDays =
                    (prefs[KEY_FROZEN_RETENTION_DAYS] ?: DEFAULT_FROZEN_RETENTION_DAYS)
                        .coerceAtLeast(1),
                helpEnabled = prefs[KEY_HELP_ENABLED] ?: DEFAULT_HELP_ENABLED,
            )
        }

    suspend fun setFrozenRetentionDays(days: Int) {
        dataStore.edit { it[KEY_FROZEN_RETENTION_DAYS] = days.coerceAtLeast(1) }
    }

    suspend fun setHelpEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_HELP_ENABLED] = enabled }
    }

    companion object {
        const val DEFAULT_FROZEN_RETENTION_DAYS = 7
        const val DEFAULT_HELP_ENABLED = false

        private val KEY_FROZEN_RETENTION_DAYS = intPreferencesKey("frozen_retention_days")
        private val KEY_HELP_ENABLED = booleanPreferencesKey("help_enabled")

        fun from(context: Context): SettingsRepository = SettingsRepository(context.applicationContext.settingsDataStore)
    }
}
