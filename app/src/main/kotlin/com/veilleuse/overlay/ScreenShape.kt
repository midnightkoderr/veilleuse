package com.veilleuse.overlay

import android.content.Context
import android.graphics.Path
import android.graphics.RectF
import android.view.Display
import android.view.DisplayCutout
import android.view.RoundedCorner
import android.view.View
import android.view.WindowManager
import com.veilleuse.core.Box
import com.veilleuse.core.Screen
import com.veilleuse.core.roundHole
import com.veilleuse.core.upright

/**
 * The screen for a view that covers all of it. The shape comes from the display and not from the
 * window insets, because those can lack the camera hole, depending on the window and its bars.
 */
fun screenShape(view: View, width: Float, height: Float): Screen {
    val screen = view.display.shape(width, height, view.resources.displayMetrics.density)
    val (x, y) = IntArray(2).also(view::getLocationOnScreen)
    return screen.copy(hole = screen.hole?.run { Box(left - x, top - y, right - x, bottom - y) })
}

/** This phone held upright, for drawing pictures of it. The [context] must belong to an activity. */
fun phoneShape(context: Context): Screen {
    val bounds = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
    val display: Display? = context.display
    return display
        .shape(bounds.width().toFloat(), bounds.height().toFloat(), context.resources.displayMetrics.density)
        .upright(display?.rotation ?: 0)
}

private fun Display?.shape(width: Float, height: Float, density: Float) = Screen(
    width = width,
    height = height,
    density = density,
    hole = this?.cutout?.let(::cameraHole)?.let { roundHole(it, width, height) },
    cornerRadius = maxOf(
        this?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
        this?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0,
    ).toFloat(),
)

/** The bounding box often reaches up to the screen edge; the path can have the hole's real shape. */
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
