package com.veilleuse.overlay

import android.annotation.SuppressLint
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
import com.veilleuse.core.cameraHole
import com.veilleuse.core.parseHole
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
    cornerRadius = maxOf(
        publishedCorner,
        this?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
        this?.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0,
    ).toFloat(),
).let { screen ->
    val reported = this?.cutout?.let(::reportedHole) ?: return@let screen
    screen.copy(hole = screen.cameraHole(reported, publishedHole, rotation))
}

/**
 * Some OnePlus, Oppo and Realme phones report only a rough box to apps, but publish the exact hole
 * of the upright phone in a system property. The typo in its name is theirs.
 */
private val publishedHole: Box? by lazy {
    systemProperty("ro.oplus.display.screenhole.positon")?.let(::parseHole)
}

/** The same phones report corners without any rounding, but publish it as "102,102,102,102". */
private val publishedCorner: Int by lazy {
    val radius = systemProperty("ro.oplus.display.rc.size")?.substringBefore(',')?.trim()?.toIntOrNull()
    radius?.takeIf { it in 1..500 } ?: 0
}

/** There is no public way to read a property. Without them, what the phone reports has to do. */
@SuppressLint("PrivateApi")
private fun systemProperty(name: String): String? = try {
    Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, name) as? String
} catch (_: ReflectiveOperationException) {
    null
}

/** The bounding box often reaches up to the screen edge; the path can have the hole's real shape. */
private fun reportedHole(cutout: DisplayCutout): Box? {
    val bounds = RectF(cutout.boundingRects.firstOrNull { !it.isEmpty } ?: return null)
    val exact = RectF()
    cutout.cutoutPath?.let { path ->
        val part = Path().apply { addRect(bounds, Path.Direction.CW) }
        if (part.op(path, Path.Op.INTERSECT)) part.computeBounds(exact, true)
    }
    val hole = if (exact.isEmpty) bounds else exact
    return Box(hole.left, hole.top, hole.right, hole.bottom)
}
