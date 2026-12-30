package com.veilleuse.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.veilleuse.core.Appearance
import com.veilleuse.core.EdgeShape
import com.veilleuse.core.LedStyle
import com.veilleuse.core.Point
import com.veilleuse.core.RingShape
import com.veilleuse.core.Screen
import com.veilleuse.core.cornerDotCenter
import com.veilleuse.core.diodeCenter
import com.veilleuse.core.ringBox
import kotlin.math.roundToInt

/** Draws one light onto a black background. It works on any canvas, including Compose's native one. */
class LightPainter(private val look: Appearance, private val screen: Screen) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { isDither = true }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** Gradients are drawn at a fixed size and scaled, so each color needs only one. */
    private val gradients = HashMap<Int, Shader>()

    private val ring by lazy { ringPath() }

    /** [level] is the brightness from 0 to 1. */
    fun draw(canvas: Canvas, color: Int, level: Float, shift: Point) {
        if (level <= 0f) return
        val save = canvas.save()
        canvas.translate(shift.x, shift.y)
        when (look.style) {
            LedStyle.DIODE -> drawDiode(canvas, color, level)
            LedStyle.CUTOUT_RING -> drawRing(canvas, color, level)
            LedStyle.EDGE -> if (look.edgeShape == EdgeShape.TOP_GLOW) {
                drawTopGlow(canvas, color, level)
            } else {
                drawCornerDot(canvas, color, level)
            }
        }
        canvas.restoreToCount(save)
    }

    private fun drawDiode(canvas: Canvas, color: Int, level: Float) {
        val center = diodeCenter(look, screen)
        val halo = look.sizeDp * screen.density / 2 * HALO
        val gradient = gradients.getOrPut(color) {
            gradient(
                0f to mixWithWhite(color, 0.9f),
                0.4f / HALO to mixWithWhite(color, 0.55f),
                0.8f / HALO to withAlpha(color, 1f),
                1f / HALO to withAlpha(color, 0.5f),
                1.4f / HALO to withAlpha(color, 0.15f),
                2.1f / HALO to withAlpha(color, 0.04f),
                1f to withAlpha(color, 0f),
            )
        }
        drawGradient(canvas, gradient, level, center, halo, halo)
    }

    /** Only the lower half of the ellipse is on the screen. */
    private fun drawTopGlow(canvas: Canvas, color: Int, level: Float) {
        val gradient = gradients.getOrPut(color) {
            gradient(
                0f to withAlpha(color, 0.9f),
                0.4f to withAlpha(color, 0.35f),
                1f to withAlpha(color, 0f),
            )
        }
        val center = Point(screen.width / 2, 0f)
        drawGradient(canvas, gradient, level, center, screen.width * 0.4f, look.sizeDp * screen.density)
    }

    private fun drawCornerDot(canvas: Canvas, color: Int, level: Float) {
        val center = cornerDotCenter(look, screen)
        fill.shader = null
        fill.color = withAlpha(color, level)
        canvas.drawCircle(center.x, center.y, look.sizeDp * screen.density / 4, fill)
    }

    private fun drawRing(canvas: Canvas, color: Int, level: Float) {
        fun line(width: Float, lineColor: Int, alpha: Float) {
            stroke.strokeWidth = look.ringStrokeDp * screen.density * width
            stroke.color = withAlpha(lineColor, alpha * level)
            canvas.drawPath(ring, stroke)
        }
        line(3f, color, 0.08f)
        line(1.8f, color, 0.2f)
        line(1f, color, 1f)
        line(0.35f, mixWithWhite(color, 0.6f), 1f)
    }

    /** Clockwise from the middle of the top. A notch goes from its left end to its right end. */
    private fun ringPath() = Path().apply {
        val (left, top, right, bottom) = ringBox(look, screen)
        // Fully rounded, so a round hole gets a circle and a wide one gets a pill.
        val size = minOf(right - left, bottom - top)
        val radius = size / 2
        if (look.ringShape == RingShape.NOTCH) {
            moveTo(left, top)
            lineTo(left, bottom - radius)
            arcTo(left, bottom - size, left + size, bottom, 180f, -90f, false)
            lineTo(right - radius, bottom)
            arcTo(right - size, bottom - size, right, bottom, 90f, -90f, false)
            lineTo(right, top)
        } else {
            moveTo((left + right) / 2, top)
            lineTo(right - radius, top)
            arcTo(right - size, top, right, top + size, 270f, 90f, false)
            lineTo(right, bottom - radius)
            arcTo(right - size, bottom - size, right, bottom, 0f, 90f, false)
            lineTo(left + radius, bottom)
            arcTo(left, bottom - size, left + size, bottom, 90f, 90f, false)
            lineTo(left, top + radius)
            arcTo(left, top, left + size, top + size, 180f, 90f, false)
            close()
        }
    }

    private fun drawGradient(
        canvas: Canvas,
        gradient: Shader,
        level: Float,
        center: Point,
        radiusX: Float,
        radiusY: Float,
    ) {
        canvas.translate(center.x, center.y)
        canvas.scale(radiusX / GRADIENT_RADIUS, radiusY / GRADIENT_RADIUS)
        fill.color = withAlpha(Color.BLACK, level) // with a shader, only the alpha counts
        fill.shader = gradient
        canvas.drawCircle(0f, 0f, GRADIENT_RADIUS, fill)
    }

    private fun gradient(vararg stops: Pair<Float, Int>): Shader = RadialGradient(
        0f,
        0f,
        GRADIENT_RADIUS,
        IntArray(stops.size) { stops[it].second },
        FloatArray(stops.size) { stops[it].first },
        Shader.TileMode.CLAMP,
    )

    private fun withAlpha(color: Int, alpha: Float) = Color.argb(
        (alpha * 255).roundToInt().coerceIn(0, 255),
        Color.red(color),
        Color.green(color),
        Color.blue(color),
    )

    private fun mixWithWhite(color: Int, white: Float): Int {
        fun mix(channel: Int) = (channel + (255 - channel) * white).roundToInt()
        return Color.rgb(mix(Color.red(color)), mix(Color.green(color)), mix(Color.blue(color)))
    }

    private companion object {
        /** Radius of the halo compared to the diode. Everything beyond it stays off. */
        const val HALO = 3f
        const val GRADIENT_RADIUS = 100f
    }
}
