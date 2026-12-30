package com.veilleuse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.veilleuse.core.Appearance
import com.veilleuse.core.Blink
import com.veilleuse.core.LedStyle
import com.veilleuse.core.Point
import com.veilleuse.core.Screen
import com.veilleuse.core.levelAt
import com.veilleuse.overlay.LightPainter
import kotlinx.coroutines.delay

/** What a light looks like at the moment. Read it while drawing, so that nothing is composed again. */
@Stable
class BlinkingLight(firstColor: Int) {
    var color by mutableIntStateOf(firstColor)
    var level by mutableFloatStateOf(0f)
}

/** Lets the [lights] take turns, like on the real screen. The list must not be empty. */
@Composable
fun rememberBlinkingLight(lights: List<Pair<Int, Blink>>): BlinkingLight {
    val light = remember { BlinkingLight(lights.first().first) }
    LaunchedEffect(lights) {
        var index = 0
        while (true) {
            val (color, blink) = lights[index]
            index = (index + 1) % lights.size
            light.color = color
            val start = withFrameMillis { it }
            var elapsed = 0L
            while (elapsed < blink.onMs) {
                elapsed = withFrameMillis { it } - start
                light.level = blink.levelAt(elapsed)
            }
            light.level = 0f
            delay(blink.offMs.toLong())
        }
    }
    return light
}

/**
 * The real light in its real size, on a small piece of a black screen. The diode sits in the middle,
 * wherever its place on the screen is. [lights] must not be empty; they take turns.
 */
@Composable
fun LightPreview(look: Appearance, lights: List<Pair<Int, Blink>>, modifier: Modifier = Modifier) {
    val light = rememberBlinkingLight(lights)
    val shown = if (look.style == LedStyle.DIODE) look.copy(x = 0.5f, y = 0.5f) else look
    Spacer(
        modifier
            .background(Color.Black)
            .clipToBounds()
            .drawWithCache {
                val screen = Screen(size.width, size.height, density, cornerRadius = CORNER_DP * density)
                val painter = LightPainter(shown, screen)
                onDrawBehind {
                    drawIntoCanvas { painter.draw(it.nativeCanvas, light.color, light.level, Point(0f, 0f)) }
                }
            },
    )
}

/** About as round as the cards that contain the preview. */
private const val CORNER_DP = 28f
