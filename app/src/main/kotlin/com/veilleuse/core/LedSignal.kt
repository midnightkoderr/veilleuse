package com.veilleuse.core

enum class BlinkPattern { PULSE, BREATHING, HEARTBEAT, CUSTOM }

/** [onMs] and [offMs] set the speed: the light is active for [onMs], then dark for [offMs]. */
data class Blink(
    val pattern: BlinkPattern = BlinkPattern.PULSE,
    val onMs: Int = 600,
    val offMs: Int = 2400,
)

/** Declared from the most to the least important; the queue is sorted in this order. */
enum class SignalSource { KEYWORD_RULE, NOTIFICATION, BATTERY }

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
