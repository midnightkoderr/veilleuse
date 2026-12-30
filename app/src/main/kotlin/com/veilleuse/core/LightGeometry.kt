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
 * so its middle is above the camera. Such a box gets replaced by the circle at its inner end. A box
 * that fills a corner of the screen says less about the size, so the circle is a typical one. In a
 * box away from the edges, the camera is in the middle. Pills and wide notches stay as they are.
 */
fun roundHole(box: Box, width: Float, height: Float): Box {
    val w = box.right - box.left
    val h = box.bottom - box.top
    val besideEdge = box.left <= 0 || box.right >= width
    val belowEdge = box.top <= 0 || box.bottom >= height
    return when {
        besideEdge && belowEdge && maxOf(w, h) <= minOf(w, h) * MAX_HOLE_RATIO -> {
            val size = minOf(w, h) * CORNER_HOLE_SIZE
            val left = if (box.left <= 0) box.right - size else box.left
            val top = if (box.top <= 0) box.bottom - size else box.top
            Box(left, top, left + size, top + size)
        }
        box.top <= 0 && w <= h * MAX_HOLE_RATIO -> box.copy(top = box.bottom - w)
        box.bottom >= height && w <= h * MAX_HOLE_RATIO -> box.copy(bottom = box.top + w)
        box.left <= 0 && h <= w * MAX_HOLE_RATIO -> box.copy(left = box.right - h)
        box.right >= width && h <= w * MAX_HOLE_RATIO -> box.copy(right = box.left + h)
        // Pills and notches lie across the phone, so a box along it holds a single camera.
        maxOf(w, h) <= minOf(w, h) * MAX_HOLE_RATIO || (h > w) == (height > width) -> {
            val radius = minOf(w, h) / 2
            val x = (box.left + box.right) / 2
            val y = (box.top + box.bottom) / 2
            Box(x - radius, y - radius, x + radius, y + radius)
        }
        else -> box
    }
}

/** Reads a camera hole written as "left,top:right,bottom", or returns null if it is anything else. */
fun parseHole(text: String): Box? {
    val numbers = HOLE_FORMAT.matchEntire(text.trim())?.groupValues?.drop(1)?.map(String::toFloat) ?: return null
    val (left, top, right, bottom) = numbers
    return Box(left, top, right, bottom).takeIf { left < right && top < bottom }
}

/**
 * The camera on this screen: the [exact] hole of the upright phone if it lies inside the [reported]
 * box, or else the best guess from that box. An exact hole for another resolution fails that check.
 */
fun Screen.cameraHole(reported: Box, exact: Box?, rotation: Int): Box {
    val sideways = rotation == 1 || rotation == 3
    val turned = exact?.let {
        val upright = Screen(if (sideways) height else width, if (sideways) width else height, density, it)
        upright.upright((4 - rotation) % 4).hole // turning on by the rest of the circle turns it back
    }
    return turned?.takeIf { it in reported } ?: roundHole(reported, width, height)
}

private operator fun Box.contains(other: Box) =
    other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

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

/** The middle line of the ring. A notch reaches up to the edge of the screen. */
fun ringBox(look: Appearance, screen: Screen): Box {
    val dp = screen.density
    val hole = screen.holeOrDefault()
    val centerX = (hole.left + hole.right) / 2 + look.ringOffsetXDp * dp
    val centerY = (hole.top + hole.bottom) / 2 + look.ringOffsetYDp * dp
    val grow = (look.ringGapDp + look.ringStrokeDp / 2) * dp
    var width = hole.right - hole.left
    var height = hole.bottom - hole.top
    val round = minOf(width, height)
    when (look.ringShape) {
        RingShape.AUTO, RingShape.NOTCH -> Unit
        RingShape.CIRCLE -> {
            width = round
            height = round
        }
        RingShape.PILL -> if (maxOf(width, height) <= round * MAX_HOLE_RATIO) {
            width = round * PILL_RATIO
            height = round
        }
    }
    val extraHeight = if (look.ringShape == RingShape.CIRCLE) look.ringWidthDp else look.ringHeightDp
    val halfWidth = ((width + look.ringWidthDp * dp) / 2 + grow).coerceAtLeast(dp)
    val halfHeight = ((height + extraHeight * dp) / 2 + grow).coerceAtLeast(dp)
    if (look.ringShape == RingShape.NOTCH) {
        val bottom = centerY + height / 2 + extraHeight * dp + grow
        return Box(centerX - halfWidth, 0f, centerX + halfWidth, bottom.coerceAtLeast(dp))
    }
    return Box(centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight)
}

/**
 * Where each of [count] equal parts of a line starts and ends, with a [gap] between them. On a
 * [closed] line, there is also a gap between the last part and the first one.
 */
fun ringParts(length: Float, count: Int, gap: Float, closed: Boolean): List<Pair<Float, Float>> {
    if (count <= 1) return listOf(0f to length)
    val space = minOf(gap, length / count * MAX_GAP)
    val gaps = if (closed) count else count - 1
    val part = (length - space * gaps) / count
    val first = if (closed) space / 2 else 0f
    return List(count) { index ->
        val start = first + index * (part + space)
        start to start + part
    }
}

/** The middle line of a light of this [thickness] around the whole screen, and the rounding of its corners. */
fun edgeLine(thickness: Float, screen: Screen): Pair<Box, Float> {
    // Leaves room for the soft part of the light.
    val inset = thickness * EDGE_INSET
    val box = Box(inset, inset, screen.width - inset, screen.height - inset)
    return box to (screen.cornerRadius - inset).coerceAtLeast(0f)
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

/** Width of a pill around a single camera, compared to its height. */
private const val PILL_RATIO = 2.2f

/** The gaps of a split ring may take up this much of it, however many parts there are. */
private const val MAX_GAP = 0.4f

/** Diameter of a camera compared to the shorter side of a box that fills a corner of the screen. */
private const val CORNER_HOLE_SIZE = 2 / 3f
private val HOLE_FORMAT = Regex("""(\d{1,5}),(\d{1,5}):(\d{1,5}),(\d{1,5})""")
private const val DEFAULT_HOLE_RADIUS_DP = 12f
private const val DEFAULT_HOLE_Y_DP = 20f
private const val CORNER_MARGIN_DP = 6f
private const val EDGE_INSET = 1f
