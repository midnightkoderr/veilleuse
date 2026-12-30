package com.veilleuse.ui

import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.veilleuse.core.Appearance
import com.veilleuse.core.Blink
import com.veilleuse.core.BlinkPattern
import com.veilleuse.core.Box
import com.veilleuse.core.LedStyle
import com.veilleuse.core.Point
import com.veilleuse.core.RingShape
import com.veilleuse.core.Screen
import com.veilleuse.core.colorsAt
import com.veilleuse.core.holeOrDefault
import com.veilleuse.core.levelAt
import com.veilleuse.overlay.LightPainter
import com.veilleuse.overlay.phoneShape
import kotlinx.coroutines.delay

/** What a light looks like at the moment. Read it while drawing, so that nothing is composed again. */
@Stable
class BlinkingLight(firstColors: List<Int>) {
    var colors by mutableStateOf(firstColors)
    var level by mutableFloatStateOf(0f)
    var pattern by mutableStateOf(BlinkPattern.STEADY)
    var progress by mutableFloatStateOf(0f)
}

/**
 * Lets the [lights] take turns, or blink [together], like on the real screen. [isLine] tells whether
 * the look can show several colors at once. The list must not be empty.
 */
@Composable
fun rememberBlinkingLight(lights: List<Pair<Int, Blink>>, isLine: Boolean, together: Boolean = false): BlinkingLight {
    val light = remember { BlinkingLight(listOf(lights.first().first)) }
    LaunchedEffect(lights, isLine, together) {
        var index = 0
        var turn = 0
        while (true) {
            val (color, blink) = lights[index]
            light.colors = if (together && lights.size > 1) {
                lights.map { it.first }
            } else {
                blink.colorsAt(turn, color, isLine)
            }
            if (!together) index = (index + 1) % lights.size
            if (index == 0) turn++
            light.pattern = blink.pattern
            val start = withFrameMillis { it }
            var elapsed = 0L
            while (elapsed < blink.onMs) {
                elapsed = withFrameMillis { it } - start
                // Stops just before the end, so that an endless light doesn't flicker.
                light.level = blink.levelAt(if (blink.endless) minOf(elapsed, blink.onMs - 1L) else elapsed)
                light.progress = (elapsed.toFloat() / blink.onMs).coerceAtMost(1f)
            }
            if (!blink.endless) light.level = 0f
            delay(blink.offMs.toLong())
        }
    }
    return light
}

fun LightPainter.draw(canvas: Canvas, light: BlinkingLight) =
    draw(canvas, light.colors, light.level, Point(0f, 0f), light.pattern, light.progress)

/** The shape of this phone, with its own camera hole. */
@Composable
fun rememberPhoneShape(): Screen {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { phoneShape(context) }
}

/** The camera hole in a picture of the phone. */
fun DrawScope.drawCamera(hole: Box) {
    val size = Size(hole.right - hole.left, hole.bottom - hole.top)
    drawRoundRect(CameraColor, Offset(hole.left, hole.top), size, CornerRadius(size.minDimension / 2))
}

/**
 * The real light in its real size, on a small piece of a black screen. The diode and the camera sit in
 * the middle, wherever their place on the screen is. [lights] must not be empty; they take turns.
 */
@Composable
fun LightPreview(look: Appearance, lights: List<Pair<Int, Blink>>, modifier: Modifier = Modifier) {
    val light = rememberBlinkingLight(lights, look.isLine)
    val phone = rememberPhoneShape()
    val shown = if (look.style == LedStyle.DIODE) look.copy(x = 0.5f, y = 0.5f) else look
    Spacer(
        modifier
            .background(Color.Black)
            .clipToBounds()
            .drawWithCache {
                val camera = phone.holeOrDefault()
                val halfWidth = (camera.right - camera.left) / 2
                val halfHeight = (camera.bottom - camera.top) / 2
                // A notch hangs from the upper edge, so there the camera keeps its real height.
                val top = if (look.ringShape == RingShape.NOTCH) camera.top else size.height / 2 - halfHeight
                val hole = Box(
                    left = size.width / 2 - halfWidth,
                    top = top,
                    right = size.width / 2 + halfWidth,
                    bottom = top + halfHeight * 2,
                )
                val screen = Screen(size.width, size.height, density, hole, CORNER_DP * density)
                val painter = LightPainter(shown, screen)
                onDrawBehind {
                    if (look.style == LedStyle.CUTOUT_RING && phone.hole != null) drawCamera(hole)
                    drawIntoCanvas { painter.draw(it.nativeCanvas, light) }
                }
            },
    )
}

/** About as round as the cards that contain the preview. */
private const val CORNER_DP = 28f
private val CameraColor = Color(0xFF17171C)
