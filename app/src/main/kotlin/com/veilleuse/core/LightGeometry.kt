package com.veilleuse.core

import kotlin.math.sqrt
import kotlin.random.Random

data class Point(val x: Float, val y: Float)

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** The screen in pixels. [hole] is the camera cutout, or null if there is none. */
data class Screen(
    val width: Float,
    val height: Float,
    val density: Float,
    val hole: Box? = null,
    val cornerRadius: Float = 0f,
)

/** Keeps the whole diode on the screen, even with a position from another device. */
fun diodeCenter(look: Appearance, screen: Screen): Point {
    val radius = look.sizeDp * screen.density / 2
    return Point(
        x = keepInside(look.x * screen.width, radius, screen.width),
        y = keepInside(look.y * screen.height, radius, screen.height),
    )
}

private fun keepInside(center: Float, radius: Float, length: Float) =
    center.coerceAtMost(length - radius).coerceAtLeast(radius)

/** The light after dragging it by a number of pixels. The edge styles have a fixed place. */
fun Appearance.movedBy(dx: Float, dy: Float, screen: Screen): Appearance = when (style) {
    LedStyle.DIODE -> copy(
        x = (x + dx / screen.width).coerceIn(0f, 1f),
        y = (y + dy / screen.height).coerceIn(0f, 1f),
    )
    LedStyle.CUTOUT_RING -> copy(
        ringOffsetXDp = (ringOffsetXDp + dx / screen.density).coerceIn(Appearance.RING_OFFSET_DP),
        ringOffsetYDp = (ringOffsetYDp + dy / screen.density).coerceIn(Appearance.RING_OFFSET_DP),
    )
    LedStyle.EDGE -> this
}

/**
 * The camera inside the [box] a phone reports. Many phones extend that box to the edge of the screen,
 * so its middle is above the camera. Such a box gets replaced by the circle at its inner end. Wide
 * notches stay as they are.
 */
fun roundHole(box: Box, width: Float, height: Float): Box {
    val w = box.right - box.left
    val h = box.bottom - box.top
    return when {
        box.top <= 0 && w <= h * MAX_HOLE_RATIO -> box.copy(top = box.bottom - w)
        box.bottom >= height && w <= h * MAX_HOLE_RATIO -> box.copy(bottom = box.top + w)
        box.left <= 0 && h <= w * MAX_HOLE_RATIO -> box.copy(left = box.right - h)
        box.right >= width && h <= w * MAX_HOLE_RATIO -> box.copy(right = box.left + h)
        else -> box
    }
}

/** The same screen as if the phone were held upright. [rotation] is one of the Surface.ROTATION values. */
fun Screen.upright(rotation: Int): Screen {
    fun turn(x: Float, y: Float) = when (rotation) {
        1 -> Point(height - y, x)
        2 -> Point(width - x, height - y)
        3 -> Point(y, width - x)
        else -> Point(x, y)
    }
    val sideways = rotation == 1 || rotation == 3
    return copy(
        width = if (sideways) height else width,
        height = if (sideways) width else height,
        hole = hole?.let {
            val a = turn(it.left, it.top)
            val b = turn(it.right, it.bottom)
            Box(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
        },
    )
}

/** Without a camera hole, the place where one often is. */
fun Screen.holeOrDefault(): Box = hole ?: Box(
    left = width / 2 - DEFAULT_HOLE_RADIUS_DP * density,
    top = (DEFAULT_HOLE_Y_DP - DEFAULT_HOLE_RADIUS_DP) * density,
    right = width / 2 + DEFAULT_HOLE_RADIUS_DP * density,
    bottom = (DEFAULT_HOLE_Y_DP + DEFAULT_HOLE_RADIUS_DP) * density,
)

/** The middle line of the ring. */
fun ringBox(look: Appearance, screen: Screen): Box {
    val dp = screen.density
    val hole = screen.holeOrDefault()
    val centerX = (hole.left + hole.right) / 2 + look.ringOffsetXDp * dp
    val centerY = (hole.top + hole.bottom) / 2 + look.ringOffsetYDp * dp
    val grow = (look.ringGapDp + look.ringStrokeDp / 2) * dp
    val halfWidth = ((hole.right - hole.left) / 2 + grow).coerceAtLeast(dp)
    val halfHeight = ((hole.bottom - hole.top) / 2 + grow).coerceAtLeast(dp)
    return Box(centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight)
}

/** As close to the corner as the rounding of the screen allows. */
fun cornerDotCenter(look: Appearance, screen: Screen): Point {
    val rounding = screen.cornerRadius * (1 - 1 / sqrt(2f))
    val inset = rounding + CORNER_MARGIN_DP * screen.density
    return Point(
        x = if (look.edgeShape == EdgeShape.LEFT_CORNER) inset else screen.width - inset,
        y = inset,
    )
}

/**
 * Where to move the light against burn-in: a small loop in steps of 3 px. It depends only on the
 * clock, so a new session continues where the last one stopped.
 */
fun burnInShift(elapsedMs: Long): Point = SHIFTS[(elapsedMs / SHIFT_INTERVAL_MS).mod(SHIFTS.size)]

/**
 * The look with the diode at its random place for this minute, if the user wants that. The time
 * decides the place, so every frame within the minute agrees on it.
 */
fun Appearance.wandered(timeMs: Long): Appearance {
    if (!wander || style != LedStyle.DIODE) return this
    val random = Random(timeMs / WANDER_INTERVAL_MS)
    fun place() = WANDER_MARGIN + random.nextFloat() * (1 - 2 * WANDER_MARGIN)
    return copy(x = place(), y = place())
}

private const val WANDER_INTERVAL_MS = 60_000L

/** Fraction of the screen that stays free at each edge, away from rounded corners and most cameras. */
private const val WANDER_MARGIN = 0.08f

private const val SHIFT_INTERVAL_MS = 90_000L
private val SHIFTS = listOf(
    Point(0f, 0f),
    Point(3f, 0f),
    Point(3f, 3f),
    Point(0f, 3f),
    Point(-3f, 3f),
    Point(-3f, 0f),
    Point(-3f, -3f),
    Point(0f, -3f),
)

/** Anything wider than this is a notch and not a single camera. */
private const val MAX_HOLE_RATIO = 1.5f
private const val DEFAULT_HOLE_RADIUS_DP = 12f
private const val DEFAULT_HOLE_Y_DP = 20f
private const val CORNER_MARGIN_DP = 6f
