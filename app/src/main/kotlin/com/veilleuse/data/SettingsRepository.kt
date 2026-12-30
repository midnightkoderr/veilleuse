package com.veilleuse.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.veilleuse.core.LedSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.settingsStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Saves the settings and the rules the user typed. Notification content never gets here. */
class SettingsRepository(private val context: Context, scope: CoroutineScope) {

    /** Null until the file has been read. */
    val settings: StateFlow<LedSettings?> = context.settingsStore.data
        .map { it[KEY]?.let(::ledSettingsFromJson) ?: LedSettings() }
        .stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun update(transform: (LedSettings) -> LedSettings) {
        context.settingsStore.edit { preferences ->
            val current = preferences[KEY]?.let(::ledSettingsFromJson) ?: LedSettings()
            preferences[KEY] = transform(current).toJson()
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("settings")
    }
}
