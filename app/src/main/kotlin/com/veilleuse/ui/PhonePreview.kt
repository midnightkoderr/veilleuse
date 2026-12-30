package com.veilleuse.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.veilleuse.core.Appearance
import com.veilleuse.core.Blink
import com.veilleuse.core.Box
import com.veilleuse.core.LedStyle
import com.veilleuse.core.Point
import com.veilleuse.core.Screen
import com.veilleuse.core.diodeCenter
import com.veilleuse.overlay.LightPainter

/**
 * The upper part of this phone with the light in its place. All lights except the ring are slightly
 * enlarged; the ring has to fit the camera. The light also shines on the page around the phone.
 * [lights] must not be empty; they take turns or blink [together].
 */
@Composable
fun PhonePreview(
    look: Appearance,
    lights: List<Pair<Int, Blink>>,
    together: Boolean,
    modifier: Modifier = Modifier,
) {
    val light = rememberBlinkingLight(lights, together)
    val phone = rememberPhoneShape()
    Spacer(
        modifier
            .clipToBounds()
            .drawWithCache {
                val top = 28.dp.toPx()
                val width = minOf(size.width - 64.dp.toPx(), 300.dp.toPx())
                val left = (size.width - width) / 2
                val corner = 32.dp.toPx()
                val visible = size.height - top
                val scale = width / phone.width
                val hole = phone.hole?.let { Box(it.left * scale, it.top * scale, it.right * scale, it.bottom * scale) }
                val screen = Screen(
                    width = width,
                    height = phone.height * scale,
                    density = density * if (look.style == LedStyle.CUTOUT_RING) scale else ZOOM,
                    hole = hole,
                    cornerRadius = corner,
                )
                val painter = LightPainter(look.keptVisible(screen, visible), screen)
                val body = Path().apply {
                    addRoundRect(
                        RoundRect(left, top, left + width, size.height + corner, CornerRadius(corner, corner)),
                    )
                }
                onDrawBehind {
                    val glow = Color(light.colors.first())
                    drawRect(
                        Brush.radialGradient(
                            listOf(glow.copy(alpha = GLOW * light.level), glow.copy(alpha = 0f)),
                            center = Offset(size.width / 2, top + visible / 3),
                            radius = size.width * 0.6f,
                        ),
                    )
                    drawPath(body, Color.Black)
                    clipPath(body) {
                        translate(left, top) {
                            if (hole != null) drawCamera(hole)
                            drawIntoCanvas {
                                painter.draw(it.nativeCanvas, light.colors, light.level, Point(0f, 0f))
                            }
                        }
                    }
                    drawPath(body, FrameColor, style = Stroke(2.dp.toPx()))
                }
            },
    )
}

/** Only the upper part of the phone is shown, so a diode further down moves to the middle of it. */
private fun Appearance.keptVisible(screen: Screen, visible: Float): Appearance =
    if (style == LedStyle.DIODE && diodeCenter(this, screen).y > visible * 0.85f) {
        copy(y = visible / 2 / screen.height)
    } else {
        this
    }

private const val ZOOM = 1.4f
private const val GLOW = 0.35f
private val FrameColor = Color(0xFF3A3A40)
