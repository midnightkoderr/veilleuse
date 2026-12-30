package com.veilleuse.core

/** What to do with several unread apps. Lights that aren't a line take turns instead of SPLIT. */
enum class QueueMode { SPLIT, CYCLE, HIGHEST_PRIORITY }

/** Null fields fall back to the automatic color and the default blink. */
data class AppRule(
    val enabled: Boolean = true,
    val color: Int? = null,
    val blink: Blink? = null,
)

enum class KeywordTarget { TITLE, TITLE_OR_TEXT }

/** A contact name (usually the title) or a keyword, typed by the user. */
data class KeywordRule(
    val text: String,
    val target: KeywordTarget = KeywordTarget.TITLE_OR_TEXT,
    val color: Int? = null,
    val blink: Blink? = null,
)

data class LedSettings(
    val enabled: Boolean = true,
    val defaultColor: Int = 0xFF2979FF.toInt(),
    val blink: Blink = Blink(),
    val appearance: Appearance = Appearance(),
    val queueMode: QueueMode = QueueMode.SPLIT,
    /** Panel brightness while the light is showing, from 0.01 to 1. */
    val brightness: Float = 0.3f,
    /** Longest time the light may blink without a new event; 0 means no limit. */
    val timeoutSeconds: Int = 60 * 60,
    val ignoreSilent: Boolean = true,
    val respectDnd: Boolean = true,
    val pocketDetection: Boolean = true,
    val bedtimeEnabled: Boolean = false,
    val bedtimeStart: Int = 23 * 60,
    val bedtimeEnd: Int = 7 * 60,
    /** Below this level the light stays off, unless the phone is charging. */
    val minBatteryPercent: Int = 10,
    val lowBatteryLight: Boolean = false,
    val lowBatteryPercent: Int = 15,
    val chargingLight: Boolean = false,
    val appRules: Map<String, AppRule> = emptyMap(),
    val keywordRules: List<KeywordRule> = emptyList(),
    val theme: AppTheme = AppTheme.BLACK,
    val icon: AppIcon = AppIcon.GLOW,
    /** The ring fills up with the battery level. It replaces the blinking of [chargingLight]. */
    val chargingRing: Boolean = false,
    val transferRing: Boolean = false,
    val gaugePercent: Boolean = false,
    /** Also shows the light above the apps while the phone is in use. */
    val showWhileUsing: Boolean = false,
    /** After the time limit, shows the light again for a moment when the phone is picked up. */
    val lightOnMove: Boolean = false,
    /** The icons of the waiting apps below the camera, on the dark screen. */
    val darkIcons: Boolean = false,
    /** Tapping such an icon shows the message, even on a locked phone. */
    val readMessages: Boolean = false,
    /** A drop of light falls from the camera when a notification arrives. */
    val droplet: Boolean = false,
    /** One tap on the dark screen is enough to wake the phone. */
    val singleTapWakes: Boolean = false,
    /** Unlocking the phone counts as having seen everything that was waiting. */
    val forgetOnUnlock: Boolean = false,
) {
    /** Whether several lights show at the same time, each on its own part of the line. */
    val splitsLight: Boolean get() = queueMode == QueueMode.SPLIT && appearance.isLine

    companion object {
        val BRIGHTNESS = 0.01f..1f
        val TIMEOUT_SECONDS = 0..24 * 60 * 60

        /** What can be typed. Turning the screen on may take two seconds, so less would show nothing. */
        val CUSTOM_TIMEOUT_SECONDS = 5..TIMEOUT_SECONDS.last
        val MINUTE_OF_DAY = 0..<24 * 60
        val PERCENT = 0..100
    }
}
