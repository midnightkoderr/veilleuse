package com.veilleuse.data

import com.veilleuse.core.LedSettings
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.json.JSONException
import org.json.JSONObject

/** The file is broken or was not written by this app. */
class NotABackupException : IOException("Not a Veilleuse backup")

/** The file comes from a later version of the app, which may have changed what the values mean. */
class NewerBackupException : IOException("The backup has a newer format")

private const val APP = "veilleuse"
private const val FORMAT_VERSION = 1

internal fun LedSettings.toBackup(): String = JSONObject()
    .put("app", APP)
    .put("formatVersion", FORMAT_VERSION)
    .put("settings", JSONObject(toJson()))
    .toString(2)

/** Throws instead of guessing: a wrong file must not replace the settings with defaults. */
internal fun ledSettingsFromBackup(text: String): LedSettings {
    val backup = try {
        JSONObject(text)
    } catch (_: JSONException) {
        throw NotABackupException()
    }
    if (backup.optString("app", "") != APP) throw NotABackupException()
    val version = backup.optInt("formatVersion", 0)
    if (version < 1) throw NotABackupException()
    if (version > FORMAT_VERSION) throw NewerBackupException()
    val settings = backup.optJSONObject("settings") ?: throw NotABackupException()
    return ledSettingsFromJson(settings.toString())
}

private const val NAME_PREFIX = "veilleuse-backup-"
private const val NAME_SUFFIX = ".json"
private val NAME_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss", Locale.ROOT)

internal fun backupName(time: LocalDateTime): String = NAME_PREFIX + NAME_TIME.format(time) + NAME_SUFFIX

/** Also accepts names that the storage changed, such as "veilleuse-backup-… (1).json". */
internal fun isBackupName(name: String): Boolean =
    name.startsWith(NAME_PREFIX) && name.endsWith(NAME_SUFFIX, ignoreCase = true)
