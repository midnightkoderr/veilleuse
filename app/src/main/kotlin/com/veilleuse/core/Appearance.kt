package com.veilleuse.core

enum class LedStyle { DIODE, CUTOUT_RING, EDGE }

enum class EdgeShape { TOP_GLOW, LEFT_CORNER, RIGHT_CORNER, FULL }

/** AUTO follows the camera hole. A NOTCH is open at the top edge of the screen. */
enum class RingShape { AUTO, CIRCLE, PILL, NOTCH }

/** How the light looks and where it sits. */
data class Appearance(
    val style: LedStyle = LedStyle.DIODE,
    /** Diameter of the diode without its halo. It also scales the lights at the edge. */
    val sizeDp: Float = 6f,
    /** Center of the diode as a fraction of the screen, so that it fits every screen size. */
    val x: Float = 0.94f,
    val y: Float = 0.02f,
    /** Moves the ring away from the detected camera hole. */
    val ringOffsetXDp: Float = 0f,
    val ringOffsetYDp: Float = 0f,
    /** Space between the camera hole and the ring. Negative values make the ring smaller. */
    val ringGapDp: Float = 2f,
    val ringStrokeDp: Float = 2f,
    val edgeShape: EdgeShape = EdgeShape.TOP_GLOW,
    /** On the dark screen, the diode moves to a random place every minute, against burn-in. */
    val wander: Boolean = false,
    val ringShape: RingShape = RingShape.AUTO,
    /** Added to the size of the camera hole. A circle only uses the width. */
    val ringWidthDp: Float = 0f,
    val ringHeightDp: Float = 0f,
) {
    /** Whether the light is a line that can be split, and along which something can move. */
    val isLine: Boolean get() = style == LedStyle.CUTOUT_RING || style == LedStyle.EDGE && edgeShape == EdgeShape.FULL

    companion object {
        val SIZE_DP = 3f..14f
        val RING_OFFSET_DP = -60f..60f
        val RING_GAP_DP = -10f..30f
        val RING_STROKE_DP = 1f..8f
        val RING_SIZE_DP = -40f..100f
    }
}
