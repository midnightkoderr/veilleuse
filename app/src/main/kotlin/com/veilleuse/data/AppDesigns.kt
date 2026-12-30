package com.veilleuse.data

import android.app.UiModeManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.ComponentEnabledSetting
import com.veilleuse.core.AppIcon
import com.veilleuse.core.AppTheme

/** Tells Android about the theme, so that the start screen and system dialogs match it too. */
fun applyTheme(context: Context, theme: AppTheme) {
    context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
        when (theme) {
            AppTheme.BLACK, AppTheme.DARK -> UiModeManager.MODE_NIGHT_YES
            AppTheme.LIGHT -> UiModeManager.MODE_NIGHT_NO
            AppTheme.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
        },
    )
}

/** Shows only the launcher entry of [icon]. */
fun applyIcon(context: Context, icon: AppIcon) {
    val packages = context.packageManager
    val changes = AppIcon.entries.mapNotNull { entry ->
        val alias = ComponentName(context, "com.veilleuse.icon.${entry.name}")
        val shown = when (packages.getComponentEnabledSetting(alias)) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> entry == AppIcon.GLOW // as in the manifest
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            else -> false
        }
        if (shown == (entry == icon)) return@mapNotNull null
        val state = if (entry == icon) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        ComponentEnabledSetting(alias, state, PackageManager.DONT_KILL_APP)
    }
    // All at once, so that the launcher never sees the app with two icons or with none.
    if (changes.isNotEmpty()) packages.setComponentEnabledSettings(changes)
}
