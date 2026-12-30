package com.veilleuse.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp

/** Brightness from 0 to 1, [elapsedMs] after the blink began. It is 0 outside of [Blink.onMs]. */
fun Blink.levelAt(elapsedMs: Long): Float {
    if (endless) return if (elapsedMs in 0..<onMs) 1f else 0f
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
        BlinkPattern.CUSTOM -> ramped(elapsedMs, RAMP_MS)
        BlinkPattern.STEADY,
        BlinkPattern.SPINNER,
        BlinkPattern.ORBIT,
        BlinkPattern.SPARKLE,
        BlinkPattern.RAINBOW,
        -> ramped(elapsedMs, SLOW_RAMP_MS)
    }
}

/** Full brightness, except for a moment at the beginning and at the end. */
private fun Blink.ramped(elapsedMs: Long, rampMs: Float): Float {
    val ramp = minOf(rampMs, onMs / 4f)
    return minOf(1f, elapsedMs / ramp, (onMs - elapsedMs) / ramp)
}

/**
 * The colors of one blink of a light with its own [color]. A line shows all of them at once. The other
 * lights only show the first one, so there each blink begins with the next color; [turn] counts them.
 * On a line, the parts of a soft pattern change places in the same way.
 */
fun Blink.colorsAt(turn: Int, color: Int, isLine: Boolean): List<Int> {
    if (pattern == BlinkPattern.RAINBOW) return listOf(color)
    val all = listOf(color) + moreColors
    // Steady parts stay where they are, and moving ones would jump.
    if (isLine && pattern >= BlinkPattern.STEADY) return all
    val first = turn.mod(all.size)
    return all.drop(first) + all.take(first)
}

/** Another pattern with the same colors, and with a speed that suits it. */
fun Blink.changedTo(pattern: BlinkPattern): Blink = withSpeedFor(pattern).copy(moreColors = moreColors)

/** The speed to start with. The soft patterns share theirs, so changing between them keeps it. */
private fun Blink.withSpeedFor(pattern: BlinkPattern): Blink = when (pattern) {
    this.pattern -> this
    BlinkPattern.PULSE, BlinkPattern.BREATHING, BlinkPattern.HEARTBEAT ->
        if (this.pattern < BlinkPattern.CUSTOM) copy(pattern = pattern) else Blink(pattern)
    // A short flash is the point of this one.
    BlinkPattern.CUSTOM -> Blink(pattern, onMs = 200, offMs = 2500)
    BlinkPattern.STEADY -> Blink(pattern, onMs = 5000, offMs = 0)
    BlinkPattern.SPINNER -> Blink(pattern, onMs = 1500, offMs = 1500)
    BlinkPattern.ORBIT -> Blink(pattern, onMs = 2400, offMs = 1500)
    BlinkPattern.SPARKLE -> Blink(pattern, onMs = 3600, offMs = 1500)
    BlinkPattern.RAINBOW -> Blink(pattern, onMs = 3000, offMs = 1500)
}

/**
 * A piece of a line, from [start] to [end] as fractions of its length. A piece that crosses the end of
 * the line starts below 0. [color] is the number of the light it belongs to.
 */
data class LinePiece(val start: Float, val end: Float, val level: Float, val color: Int)

/**
 * What [pattern] shows along a line, or an empty list if it doesn't move. [progress] goes from 0 to 1
 * during a blink. Each of the [colors] gets its own spot.
 */
fun movingPieces(pattern: BlinkPattern, progress: Float, colors: Int): List<LinePiece> = when (pattern) {
    BlinkPattern.SPINNER -> comets(progress, colors, spots = colors, tail = 0.38f, base = 0.16f)
    BlinkPattern.ORBIT -> comets(progress, colors, spots = maxOf(2, colors), tail = 0.22f, base = 0.08f)
    BlinkPattern.SPARKLE -> List(SPARKS) { index ->
        val wave = (1 - cos(2 * PI.toFloat() * (progress + index * SPARK_ORDER / SPARKS.toFloat()))) / 2
        val start = index / SPARKS.toFloat()
        LinePiece(start, start + 0.6f / SPARKS, 0.1f + 0.9f * wave * wave * wave * wave, index % colors)
    }
    else -> emptyList()
}

/** Bright spots with a fading tail, on a faint line. */
private fun comets(progress: Float, colors: Int, spots: Int, tail: Float, base: Float): List<LinePiece> = buildList {
    for (color in 0..<colors) add(LinePiece(color / colors.toFloat(), (color + 1) / colors.toFloat(), base, color))
    val slice = minOf(tail, MAX_TAIL / spots) / TAIL_SLICES
    for (spot in 0..<spots) {
        val head = (progress + spot / spots.toFloat()) % 1f
        for (index in 0..<TAIL_SLICES) {
            val rest = 1 - index / TAIL_SLICES.toFloat()
            add(LinePiece(head - slice * (index + 1), head - slice * index, rest * rest, spot % colors))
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
private const val SLOW_RAMP_MS = 200f

private const val TAIL_SLICES = 10

/** All tails together leave some of the line free. */
private const val MAX_TAIL = 0.8f
private const val SPARKS = 7

/** Neighbors don't light up one after the other, which would look like something moving. */
private const val SPARK_ORDER = 3
