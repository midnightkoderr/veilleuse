package com.veilleuse.overlay

import android.graphics.Path
import android.graphics.RectF
import android.view.DisplayCutout
import android.view.RoundedCorner
import android.view.WindowInsets
import com.veilleuse.core.Box
import com.veilleuse.core.Screen

/** Only correct for something that covers the whole screen, because insets use its coordinates. */
fun screenShape(width: Float, height: Float, density: Float, insets: WindowInsets?): Screen = Screen(
    width = width,
    height = height,
    density = density,
    hole = insets?.displayCutout?.let(::cameraHole),
    cornerRadius = maxOf(
        insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
        insets?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0,
    ).toFloat(),
)

/** The bounding box often reaches up to the screen edge; the path has the hole's real shape. */
private fun cameraHole(cutout: DisplayCutout): Box? {
    val bounds = RectF(cutout.boundingRects.firstOrNull { !it.isEmpty } ?: return null)
    val exact = RectF()
    cutout.cutoutPath?.let { path ->
        val part = Path().apply { addRect(bounds, Path.Direction.CW) }
        if (part.op(path, Path.Op.INTERSECT)) part.computeBounds(exact, true)
    }
    val hole = if (exact.isEmpty) bounds else exact
    return Box(hole.left, hole.top, hole.right, hole.bottom)
}
