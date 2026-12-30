package com.veilleuse.core

/** Colors of the app's own screens. The light itself is always shown on black. */
enum class AppTheme {
    BLACK,
    DARK,
    LIGHT,

    /** Light or black, whichever the phone uses at the moment. */
    SYSTEM,
}

fun AppTheme.isDark(systemIsDark: Boolean): Boolean = when (this) {
    AppTheme.BLACK, AppTheme.DARK -> true
    AppTheme.LIGHT -> false
    AppTheme.SYSTEM -> systemIsDark
}

/** Launcher icons. The manifest needs an activity-alias named "com.veilleuse.icon.NAME" for each. */
enum class AppIcon { GLOW, MOON, RING, FLAME, PHONE, DIODE }
