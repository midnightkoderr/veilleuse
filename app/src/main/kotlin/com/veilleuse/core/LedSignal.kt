package com.veilleuse.core

/**
 * The ones from [STEADY] on keep their brightness while they are lit. The last four also change along
 * the ring or the edge, once around per blink.
 */
enum class BlinkPattern { PULSE, BREATHING, HEARTBEAT, CUSTOM, STEADY, SPINNER, ORBIT, SPARKLE, RAINBOW }

/** [onMs] and [offMs] set the speed: the light is active for [onMs], then dark for [offMs]. */
data class Blink(
    val pattern: BlinkPattern = BlinkPattern.PULSE,
    val onMs: Int = 600,
    val offMs: Int = 2400,
    /** Shown together with the light's own color, which always comes first. The rainbow ignores them. */
    val moreColors: List<Int> = emptyList(),
) {
    /** Whether one blink follows the other without getting dark in between. */
    val endless: Boolean get() = offMs == 0 && pattern >= BlinkPattern.STEADY

    companion object {
        val ON_MS = 50..10_000
        val OFF_MS = 0..60_000
        const val MAX_MORE_COLORS = 5
    }
}

/** Declared from the most to the least important; the queue is sorted in this order. */
enum class SignalSource { TEST, KEYWORD_RULE, NOTIFICATION, BATTERY }

/**
 * One reason to blink. It deliberately has no field for a title or text, so notification content
 * can't outlive the callback that delivered it.
 */
data class LedSignal(
    val key: String,
    val packageName: String,
    val color: Int,
    val blink: Blink,
    val source: SignalSource,
    val postTime: Long,
)

/** The default light, for trying it out. */
fun testSignal(settings: LedSettings) = LedSignal(
    key = "test",
    packageName = "",
    color = settings.defaultColor,
    blink = settings.blink,
    source = SignalSource.TEST,
    postTime = 0,
)
