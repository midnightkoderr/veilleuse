package com.veilleuse.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp

/** Brightness from 0 to 1, [elapsedMs] after the blink began. It is 0 outside of [Blink.onMs]. */
fun Blink.levelAt(elapsedMs: Long): Float {
    if (elapsedMs <= 0 || elapsedMs >= onMs) return 0f
    val t = elapsedMs.toFloat() / onMs
    return when (pattern) {
        BlinkPattern.PULSE -> pulse(t)
        BlinkPattern.BREATHING -> (1 - cos(2 * PI.toFloat() * t)) / 2
        BlinkPattern.HEARTBEAT -> if (t < SECOND_BEAT) {
            pulse(t / SECOND_BEAT)
        } else {
            SECOND_BEAT_LEVEL * pulse((t - SECOND_BEAT) / (1 - SECOND_BEAT))
        }
        BlinkPattern.CUSTOM -> {
            val ramp = minOf(RAMP_MS, onMs / 4f)
            minOf(1f, elapsedMs / ramp, (onMs - elapsedMs) / ramp)
        }
    }
}

/** A capacitor charging quickly, holding for a moment and discharging slowly. */
private fun pulse(t: Float): Float = when {
    t < RISE_END -> 1 - discharge(t / RISE_END)
    t < HOLD_END -> 1f
    else -> discharge((t - HOLD_END) / (1 - HOLD_END))
}

/** Exponential decay, corrected to reach exactly 0 at the end. */
private fun discharge(t: Float): Float {
    val rest = exp(-DECAY)
    return (exp(-DECAY * t) - rest) / (1 - rest)
}

private const val RISE_END = 0.1f
private const val HOLD_END = 0.25f
private const val DECAY = 4f
private const val SECOND_BEAT = 0.4f
private const val SECOND_BEAT_LEVEL = 0.8f

/** Softens the edges of a custom blink, which would otherwise look like a switch. */
private const val RAMP_MS = 40f
