package com.veilleuse.core

enum class BlinkPattern { PULSE, BREATHING, HEARTBEAT, CUSTOM }

/** [onMs] and [offMs] set the speed: the light is active for [onMs], then dark for [offMs]. */
data class Blink(
    val pattern: BlinkPattern = BlinkPattern.PULSE,
    val onMs: Int = 600,
    val offMs: Int = 2400,
) {
    companion object {
        val ON_MS = 50..10_000
        val OFF_MS = 0..60_000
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
