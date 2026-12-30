package com.veilleuse.core

/** What to do with several unread apps. Only the ring can be split; other styles take turns instead. */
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
    val timeoutMinutes: Int = 60,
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
) {
    /** Whether several lights show at the same time, each on its own part of the ring. */
    val splitsRing: Boolean get() = queueMode == QueueMode.SPLIT && appearance.style == LedStyle.CUTOUT_RING

    companion object {
        val BRIGHTNESS = 0.01f..1f
        val TIMEOUT_MINUTES = 0..24 * 60
        val MINUTE_OF_DAY = 0..<24 * 60
        val PERCENT = 0..100
    }
}
