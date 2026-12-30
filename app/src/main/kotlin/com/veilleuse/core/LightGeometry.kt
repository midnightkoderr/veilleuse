package com.veilleuse.core

import kotlin.math.sqrt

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

/** The middle line of the ring. Without a camera hole, it surrounds the place where one often is. */
fun ringBox(look: Appearance, screen: Screen): Box {
    val dp = screen.density
    val hole = screen.hole ?: Box(
        left = screen.width / 2 - DEFAULT_HOLE_RADIUS_DP * dp,
        top = (DEFAULT_HOLE_Y_DP - DEFAULT_HOLE_RADIUS_DP) * dp,
        right = screen.width / 2 + DEFAULT_HOLE_RADIUS_DP * dp,
        bottom = (DEFAULT_HOLE_Y_DP + DEFAULT_HOLE_RADIUS_DP) * dp,
    )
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

private const val DEFAULT_HOLE_RADIUS_DP = 12f
private const val DEFAULT_HOLE_Y_DP = 20f
private const val CORNER_MARGIN_DP = 6f
