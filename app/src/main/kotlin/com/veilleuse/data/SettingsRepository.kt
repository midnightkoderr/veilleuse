package com.veilleuse.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.veilleuse.core.LedSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.settingsStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Saves the settings and the rules the user typed. Notification content never gets here. */
class SettingsRepository(private val context: Context, private val scope: CoroutineScope) {

    /** Null until the file has been read. */
    val settings: StateFlow<LedSettings?> = context.settingsStore.data
        .map { it[KEY]?.let(::ledSettingsFromJson) ?: LedSettings() }
        .stateIn(scope, SharingStarted.Eagerly, null)

    /** Not part of [LedSettings], because a folder on one phone means nothing on another. */
    val backupFolderChanges: Flow<Uri?> = context.settingsStore.data
        .map { it[BACKUP_FOLDER]?.let(Uri::parse) }
        .distinctUntilChanged()

    /** Reads from the file, so it also works before [settings] has loaded. */
    suspend fun current(): LedSettings =
        context.settingsStore.data.first()[KEY]?.let(::ledSettingsFromJson) ?: LedSettings()

    suspend fun backupFolder(): Uri? = backupFolderChanges.first()

    suspend fun setBackupFolder(folder: Uri) {
        context.settingsStore.edit { it[BACKUP_FOLDER] = folder.toString() }
    }

    /** For the UI: the change is saved even if the screen closes right away. */
    fun edit(transform: (LedSettings) -> LedSettings) {
        scope.launch { update(transform) }
    }

    suspend fun update(transform: (LedSettings) -> LedSettings) {
        context.settingsStore.edit { preferences ->
            val current = preferences[KEY]?.let(::ledSettingsFromJson) ?: LedSettings()
            preferences[KEY] = transform(current).toJson()
        }
    }

    private companion object {
        val KEY = stringPreferencesKey("settings")
        val BACKUP_FOLDER = stringPreferencesKey("backup_folder")
    }
}
