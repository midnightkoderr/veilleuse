package com.veilleuse.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.palette.graphics.Palette
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.colorStore by preferencesDataStore(
    name = "app_colors",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * The vivid color of each app's icon. Results are cached by package name and version, so a new
 * icon is picked up after an app update.
 */
class AppColors(private val context: Context, private val scope: CoroutineScope) {

    private val cache = ConcurrentHashMap<String, Int>()

    init {
        scope.launch {
            context.colorStore.data.first().asMap().forEach { (key, value) ->
                if (value is Int) cache.putIfAbsent(key.name, value)
            }
        }
    }

    /** Null if the app isn't visible to us or its icon has no usable color. */
    fun iconColor(packageName: String): Int? {
        val packageManager = context.packageManager
        val version = try {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).longVersionCode
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        val key = "$packageName|$version"
        val color = cache[key] ?: extract(packageName).also { save(packageName, key, it) }
        return color.takeIf { it != NO_COLOR }
    }

    private fun extract(packageName: String): Int {
        val icon = try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            return NO_COLOR
        }
        // Small on purpose: this runs in the notification callback, once per app version.
        val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, ICON_PX, ICON_PX)
        icon.draw(Canvas(bitmap))
        // Large areas count, but a small colorful logo should win against a pale background.
        return Palette.from(bitmap).generate().swatches
            .filter { isColorful(it.rgb) }
            .maxByOrNull { it.population * it.hsl[1] * it.hsl[1] }
            ?.let { vivid(it.rgb) }
            ?: NO_COLOR
    }

    private fun save(packageName: String, key: String, color: Int) {
        cache[key] = color
        scope.launch {
            context.colorStore.edit { preferences ->
                preferences.asMap().keys
                    .filter { it.name.startsWith("$packageName|") }
                    .forEach { preferences.remove(it) }
                preferences[intPreferencesKey(key)] = color
            }
        }
    }

    companion object {
        private const val ICON_PX = 64
        private const val MIN_CHROMA = 40
        private const val NO_COLOR = 0

        private fun isColorful(color: Int): Boolean {
            val strongest = maxOf(Color.red(color), Color.green(color), Color.blue(color))
            val weakest = minOf(Color.red(color), Color.green(color), Color.blue(color))
            return strongest - weakest >= MIN_CHROMA
        }

        /**
         * Stretches the channels to the full 0-255 range. That keeps the hue and gives the pure
         * color a real diode has. Returns null for greys and near-blacks, which have no clear hue.
         */
        fun vivid(color: Int): Int? {
            if (!isColorful(color)) return null
            val strongest = maxOf(Color.red(color), Color.green(color), Color.blue(color))
            val weakest = minOf(Color.red(color), Color.green(color), Color.blue(color))
            fun stretch(channel: Int) = (channel - weakest) * 255 / (strongest - weakest)
            return Color.rgb(stretch(Color.red(color)), stretch(Color.green(color)), stretch(Color.blue(color)))
        }
    }
}
