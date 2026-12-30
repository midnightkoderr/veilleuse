package com.veilleuse.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import com.veilleuse.core.Appearance
import com.veilleuse.core.BlinkPattern
import com.veilleuse.core.Gauge
import com.veilleuse.core.LedSignal
import com.veilleuse.core.LedStyle
import com.veilleuse.core.Point
import com.veilleuse.core.burnInShift
import com.veilleuse.core.colorsAt
import com.veilleuse.core.dropletAt
import com.veilleuse.core.levelAt
import com.veilleuse.core.wandered

/**
 * A black screen with one blinking light that moves on to the next signal after every blink. A line
 * can also be [split], and then blinks for all signals at once. A [live] view has no background, so
 * that the light can be tried out above whatever is on the screen.
 */
@SuppressLint("ViewConstructor")
class LedView(
    context: Context,
    private val live: Boolean = false,
    private val wakeRequested: () -> Unit,
) : View(context) {

    /** Called once, when the black background has been drawn for the first time. */
    var onFirstDraw: (() -> Unit)? = null

    /** Shows the first signal without blinking, for moving the light to its place. */
    var steady = false
        set(value) {
            if (value == field) return
            field = value
            invalidate()
        }

    /** Whether the light shows all signals at once. */
    var split = false
        set(value) {
            if (value == field) return
            field = value
            startOver()
        }

    /** Shows while the queue is empty. It is always a line, so other looks use the camera ring for it. */
    var gauge: Gauge? = null
        set(value) {
            if (value == field) return
            field = value
            if (queue.isEmpty()) invalidate()
        }

    /** Whether one tap is enough for waking the screen. */
    var singleTap = false

    private var dropColor = 0
    private var dropSince = 0L

    /** Lets a drop of light fall once. */
    fun drip(color: Int) {
        dropColor = color
        dropSince = SystemClock.uptimeMillis()
        invalidate()
    }

    private var queue: List<LedSignal> = emptyList()

    /** What the current blink shows. */
    private var colors: List<Int> = emptyList()
    private var index = -1

    /** How often the whole queue has been shown, for lights that change their color with every blink. */
    private var turn = -1
    private var lit = false
    private var litSince = 0L
    private var shift = Point(0f, 0f)

    private var appearance = Appearance()

    /** The [appearance] with the place where the light is at the moment. */
    private var shownLook = appearance

    /** Depends on the appearance and the screen, so it is created again when either changes. */
    private var painter: LightPainter? = null
        set(value) {
            field = value
            if (value == null) gaugePainter = null
        }
    private var gaugePainter: LightPainter? = null

    private val gestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (singleTap) wakeRequested()
                return singleTap
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                wakeRequested()
                return true
            }
        },
    )

    /** Moves on to the next signal. Until the blink is over, every frame requests the next one. */
    private val startBlink = Runnable { nextBlink() }

    private fun nextBlink() {
        if (queue.isEmpty()) return
        // Together, all of them follow the most important one.
        index = if (split) 0 else (index + 1) % queue.size
        if (index == 0) turn++
        // Several signals on one line get one part each, so that they can be told apart.
        colors = if (split && queue.size > 1) {
            queue.map { it.color }
        } else {
            queue[index].blink.colorsAt(turn, queue[index].color, appearance.isLine)
        }
        litSince = SystemClock.uptimeMillis()
        // Moving only between blinks keeps it invisible. The live light stays where the user puts it.
        if (!live) {
            shift = burnInShift(SystemClock.elapsedRealtime())
            show(appearance.wandered(System.currentTimeMillis()))
        }
        lit = true
        invalidate()
    }

    fun setQueue(signals: List<LedSignal>) {
        if (signals == queue) return
        queue = signals
        startOver()
    }

    private fun startOver() {
        index = -1 // the next blink starts at the first signal
        turn = -1
        lit = false
        invalidate()
        if (isAttachedToWindow) restart()
    }

    fun setAppearance(value: Appearance) {
        if (value == appearance) return
        appearance = value
        show(if (live) value else value.wandered(System.currentTimeMillis()))
        invalidate()
    }

    private fun show(look: Appearance) {
        if (look == shownLook) return
        shownLook = look
        painter = null
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        restart()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(startBlink)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        painter = null
    }

    // They change together with the camera hole, for example when the screen rotates.
    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        painter = null
        invalidate()
        return super.onApplyWindowInsets(insets)
    }

    private fun restart() {
        removeCallbacks(startBlink)
        post(startBlink)
    }

    override fun onDraw(canvas: Canvas) {
        if (!live) canvas.drawColor(Color.BLACK)
        if (steady) {
            queue.firstOrNull()?.let { painter().draw(canvas, listOf(it.color), 1f, shift) }
        } else if (lit) {
            drawLight(canvas)
        } else if (queue.isEmpty()) {
            gauge?.let { drawGauge(canvas, it) }
        }
        if (dropSince > 0) {
            val drop = dropletAt(SystemClock.uptimeMillis() - dropSince)
            if (drop == null) {
                dropSince = 0
            } else {
                painter().drawDroplet(canvas, drop, dropColor, shift)
                postInvalidateOnAnimation()
            }
        }
        onFirstDraw?.let {
            onFirstDraw = null
            it()
        }
    }

    private fun drawLight(canvas: Canvas) {
        // Without a pause, the next blink begins in the same frame, or there would be a dark one.
        if (queue[index].blink.endless && SystemClock.uptimeMillis() - litSince >= queue[index].blink.onMs) nextBlink()
        val blink = queue[index].blink
        val elapsed = SystemClock.uptimeMillis() - litSince
        if (elapsed < blink.onMs) {
            val progress = elapsed.toFloat() / blink.onMs
            painter().draw(canvas, colors, blink.levelAt(elapsed), shift, blink.pattern, progress)
            // Nothing changes in a steady light, so it needs no frames until the next one.
            if (blink.endless && blink.pattern == BlinkPattern.STEADY) {
                postInvalidateDelayed(blink.onMs - elapsed)
            } else {
                postInvalidateOnAnimation()
            }
        } else {
            // This frame has no light, and no other is drawn until the next blink.
            lit = false
            postDelayed(startBlink, blink.offMs.toLong())
        }
    }

    private fun drawGauge(canvas: Canvas, gauge: Gauge) {
        val painter = gaugePainter ?: LightPainter(
            if (appearance.isLine) appearance else appearance.copy(style = LedStyle.CUTOUT_RING),
            screenShape(this, width.toFloat(), height.toFloat()),
        ).also { gaugePainter = it }
        val now = SystemClock.elapsedRealtime()
        val place = if (live) Point(0f, 0f) else burnInShift(now)
        painter.drawGauge(canvas, gauge, place, (now % GAUGE_TURN_MS) / GAUGE_TURN_MS.toFloat())
        // A gauge with a known fraction only moves against burn-in.
        if (gauge.fraction == null) postInvalidateOnAnimation() else postInvalidateDelayed(GAUGE_FRAME_MS)
    }

    private fun painter() = painter ?: LightPainter(
        shownLook,
        screenShape(this, width.toFloat(), height.toFloat()),
    ).also { painter = it }

    // Without [singleTap], one tap does nothing, so that a pocket can't wake the phone.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestures.onTouchEvent(event)
        return true
    }

    private companion object {
        const val GAUGE_TURN_MS = 2400L
        const val GAUGE_FRAME_MS = 60_000L
    }
}
