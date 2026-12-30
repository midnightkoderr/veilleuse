package com.veilleuse.overlay

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import com.veilleuse.core.Appearance
import com.veilleuse.core.BlinkPattern
import com.veilleuse.core.Box
import com.veilleuse.core.Droplet
import com.veilleuse.core.EdgeShape
import com.veilleuse.core.Gauge
import com.veilleuse.core.GaugeSign
import com.veilleuse.core.LedStyle
import com.veilleuse.core.LinePiece
import com.veilleuse.core.Point
import com.veilleuse.core.RingShape
import com.veilleuse.core.Screen
import com.veilleuse.core.cornerDotCenter
import com.veilleuse.core.diodeCenter
import com.veilleuse.core.edgeLine
import com.veilleuse.core.gaugeParts
import com.veilleuse.core.movingPieces
import com.veilleuse.core.ringBox
import com.veilleuse.core.ringParts
import kotlin.math.floor
import kotlin.math.roundToInt

/** Draws one light onto a black background. It works on any canvas, including Compose's native one. */
class LightPainter(private val look: Appearance, private val screen: Screen) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { isDither = true }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    /** Gradients are drawn at a fixed size and scaled, so each color needs only one. */
    private val gradients = HashMap<Int, Shader>()

    /** The ring or the edge of the screen, for looks that are a line. */
    private val line by lazy { if (look.style == LedStyle.EDGE) edgePath() else ringPath() }
    private val lineLength by lazy { PathMeasure(line, false) }
    private val lineWidth = screen.density *
        if (look.style == LedStyle.EDGE) look.sizeDp * EDGE_WIDTH else look.ringStrokeDp

    /** The line, cut into as many parts as there are colors. Each number of parts is made only once. */
    private val cuts = HashMap<Int, List<Path>>()
    private val piece = Path()
    private val rainbow by lazy { SweepGradient(0f, 0f, IntArray(HUES + 1, ::rainbowColor), null) }
    private val rainbowPlace = Matrix()

    /**
     * [level] is the brightness from 0 to 1. A line shows all [colors], each on its own part. The other
     * lights only show the first one. [progress] goes from 0 to 1 during a blink, for the patterns that
     * move; without a line, only the rainbow does.
     */
    fun draw(
        canvas: Canvas,
        colors: List<Int>,
        level: Float,
        shift: Point,
        pattern: BlinkPattern = BlinkPattern.STEADY,
        progress: Float = 0f,
    ) {
        if (level <= 0f || colors.isEmpty()) return
        val color = if (pattern == BlinkPattern.RAINBOW) rainbowColor((progress * HUES).toInt()) else colors.first()
        val save = canvas.save()
        canvas.translate(shift.x, shift.y)
        when {
            look.isLine -> drawLine(canvas, colors, level, pattern, progress)
            look.style == LedStyle.DIODE -> drawDiode(canvas, color, level)
            look.edgeShape == EdgeShape.TOP_GLOW -> drawTopGlow(canvas, color, level)
            else -> drawCornerDot(canvas, color, level)
        }
        canvas.restoreToCount(save)
    }

    /** Where a drop leaves the light, or null for lights at the edge of the screen. */
    private val dropStart: Point? = when (look.style) {
        LedStyle.DIODE -> diodeCenter(look, screen)
        LedStyle.CUTOUT_RING -> ringBox(look, screen).let { Point((it.left + it.right) / 2, it.bottom) }
        LedStyle.EDGE -> null
    }

    fun drawDroplet(canvas: Canvas, drop: Droplet, color: Int, shift: Point) {
        val start = dropStart ?: return
        val x = start.x + shift.x
        val top = start.y + shift.y
        val y = top + drop.y * DROP_DP * screen.density
        val radius = drop.size * DROP_RADIUS_DP * screen.density
        fill.shader = null
        fill.color = withAlpha(color, drop.level * 0.2f)
        canvas.drawCircle(x, y, radius * 1.7f, fill)
        fill.color = withAlpha(color, drop.level)
        canvas.drawCircle(x, y, radius, fill)
        if (drop.neck > 0) {
            stroke.strokeWidth = radius * drop.neck
            stroke.color = withAlpha(color, drop.level)
            canvas.drawLine(x, top, x, y, stroke)
        }
    }

    /** Fills the line up to the fraction of the [gauge]. [progress] moves a gauge without a fraction. */
    fun drawGauge(canvas: Canvas, gauge: Gauge, shift: Point, progress: Float) {
        if (!look.isLine) return
        val save = canvas.save()
        canvas.translate(shift.x, shift.y)
        val signSize = maxOf(MIN_SIGN_DP * screen.density, lineWidth * SIGN_SIZE)
        val halfGap = if (gauge.sign == GaugeSign.NONE) 0f else signSize * SIGN_GAP / lineLength.length
        val fraction = gauge.fraction
        if (fraction == null) {
            drawLine(canvas, listOf(gauge.color), 1f, BlinkPattern.SPINNER, progress)
        } else {
            for ((from, to) in gaugeParts(1f, halfGap)) {
                cutPiece(LinePiece(from, to, 1f, 0))
                drawPart(canvas, piece, gauge.color, TRACK_LEVEL)
            }
            for ((from, to) in gaugeParts(fraction, halfGap)) {
                cutPiece(LinePiece(from, to, 1f, 0))
                drawPart(canvas, piece, gauge.color, 1f)
            }
        }
        val place = FloatArray(2)
        lineLength.getPosTan(lineLength.length / 2, place, null)
        fill.shader = null
        fill.color = gauge.color
        if (gauge.sign != GaugeSign.NONE) canvas.drawPath(signPath(gauge.sign, place[0], place[1], signSize), fill)
        gauge.label?.let { label ->
            fill.textSize = LABEL_DP * screen.density
            fill.textAlign = Paint.Align.CENTER
            // Below the ring, but above the line at the lower edge of the screen.
            val below = if (look.style == LedStyle.EDGE) -signSize else signSize / 2 + fill.textSize * 1.2f
            canvas.drawText(label, place[0], place[1] + below, fill)
        }
        canvas.restoreToCount(save)
    }

    /** The [sign] around a point. The corners are given in a square from -1 to 1. */
    private fun signPath(sign: GaugeSign, x: Float, y: Float, size: Float) = Path().apply {
        val corners = if (sign == GaugeSign.BOLT) BOLT else ARROW
        val turn = if (sign == GaugeSign.UP) -1 else 1
        for (index in corners.indices step 2) {
            val cornerX = x + corners[index] * size / 2
            val cornerY = y + corners[index + 1] * turn * size / 2
            if (index == 0) moveTo(cornerX, cornerY) else lineTo(cornerX, cornerY)
        }
        close()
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

    private fun drawLine(canvas: Canvas, colors: List<Int>, level: Float, pattern: BlinkPattern, progress: Float) {
        if (pattern == BlinkPattern.RAINBOW) {
            drawRainbow(canvas, level, progress)
            return
        }
        val moving = movingPieces(pattern, progress, colors.size)
        if (moving.isEmpty()) {
            val parts = cuts.getOrPut(colors.size) { cutLine(colors.size) }
            for (index in parts.indices) drawPart(canvas, parts[index], colors[index], level)
        }
        for (part in moving) {
            cutPiece(part)
            drawPart(canvas, piece, colors[part.color], level * part.level)
        }
    }

    private fun drawRainbow(canvas: Canvas, level: Float, progress: Float) {
        val (box, _) = if (look.style == LedStyle.EDGE) edgeLine(lineWidth, screen) else ringBox(look, screen) to 0f
        rainbowPlace.setRotate(progress * 360)
        rainbowPlace.postTranslate((box.left + box.right) / 2, (box.top + box.bottom) / 2)
        rainbow.setLocalMatrix(rainbowPlace)
        stroke.shader = rainbow
        for ((width, alpha) in listOf(3f to 0.08f, 1.8f to 0.2f, 1f to 1f)) {
            stroke.strokeWidth = lineWidth * width
            stroke.color = withAlpha(Color.BLACK, alpha * level) // with a shader, only the alpha counts
            canvas.drawPath(line, stroke)
        }
        stroke.shader = null
    }

    /** Puts the part of the line into [piece]. It can continue across the end of the line. */
    private fun cutPiece(part: LinePiece) {
        piece.rewind()
        val length = lineLength.length
        val start = (part.start - floor(part.start)) * length
        val end = start + (part.end - part.start) * length
        lineLength.getSegment(start, minOf(end, length), piece, true)
        if (end > length) lineLength.getSegment(0f, end - length, piece, true)
    }

    private fun drawPart(canvas: Canvas, part: Path, color: Int, level: Float) {
        fun line(width: Float, lineColor: Int, alpha: Float) {
            stroke.strokeWidth = lineWidth * width
            stroke.color = withAlpha(lineColor, alpha * level)
            canvas.drawPath(part, stroke)
        }
        line(3f, color, 0.08f)
        line(1.8f, color, 0.2f)
        line(1f, color, 1f)
        line(0.35f, mixWithWhite(color, 0.6f), 1f)
    }

    private fun cutLine(count: Int): List<Path> {
        if (count == 1) return listOf(line)
        val closed = look.style == LedStyle.EDGE || look.ringShape != RingShape.NOTCH
        return ringParts(lineLength.length, count, lineWidth * GAP, closed)
            .map { (start, end) -> Path().also { lineLength.getSegment(start, end, it, true) } }
    }

    private fun edgePath(): Path {
        val (box, radius) = edgeLine(lineWidth, screen)
        return roundedPath(box, radius)
    }

    /** A notch goes from its left end to its right end. */
    private fun ringPath(): Path {
        val box = ringBox(look, screen)
        val (left, top, right, bottom) = box
        // Fully rounded, so a round hole gets a circle and a wide one gets a pill.
        val size = minOf(right - left, bottom - top)
        val radius = size / 2
        if (look.ringShape != RingShape.NOTCH) return roundedPath(box, radius)
        return Path().apply {
            moveTo(left, top)
            lineTo(left, bottom - radius)
            arcTo(left, bottom - size, left + size, bottom, 180f, -90f, false)
            lineTo(right - radius, bottom)
            arcTo(right - size, bottom - size, right, bottom, 90f, -90f, false)
            lineTo(right, top)
        }
    }

    /** Clockwise from the middle of the top. */
    private fun roundedPath(box: Box, radius: Float) = Path().apply {
        val (left, top, right, bottom) = box
        val size = radius * 2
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

    /** A limited number of colors, because the diode keeps a gradient for each. */
    private fun rainbowColor(hue: Int) = Color.HSVToColor(floatArrayOf(hue % HUES * 360f / HUES, 1f, 1f))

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

        const val HUES = 36

        /** Ends just above the icons of the dark screen. */
        const val DROP_DP = 36f
        const val DROP_RADIUS_DP = 4f
        const val MIN_SIGN_DP = 8f
        const val LABEL_DP = 12f

        /** Compared to the thickness of the line. */
        const val SIGN_SIZE = 2.6f

        /** Half of the space for the sign, compared to its size. */
        const val SIGN_GAP = 0.8f
        const val TRACK_LEVEL = 0.18f
        val BOLT = floatArrayOf(0.3f, -1f, -0.6f, 0.15f, -0.05f, 0.15f, -0.3f, 1f, 0.6f, -0.2f, 0.05f, -0.2f)
        val ARROW = floatArrayOf(-0.25f, -0.9f, 0.25f, -0.9f, 0.25f, 0f, 0.75f, 0f, 0f, 0.9f, -0.75f, 0f, -0.25f, 0f)

        /** Thickness of the line around the screen, compared to the size of a diode. */
        const val EDGE_WIDTH = 0.4f

        /** Space between the parts of a split line, compared to its thickness. */
        const val GAP = 2f
    }
}
