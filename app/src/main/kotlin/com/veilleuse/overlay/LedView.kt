package com.veilleuse.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.DisplayCutout
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.RoundedCorner
import android.view.View
import android.view.WindowInsets
import com.veilleuse.core.Appearance
import com.veilleuse.core.Box
import com.veilleuse.core.LedSignal
import com.veilleuse.core.Point
import com.veilleuse.core.Screen
import com.veilleuse.core.burnInShift
import com.veilleuse.core.levelAt

/** A black screen with one blinking light that moves on to the next signal after every blink. */
@SuppressLint("ViewConstructor")
class LedView(context: Context, private val wakeRequested: () -> Unit) : View(context) {

    /** Called once, when the black background has been drawn for the first time. */
    var onFirstDraw: (() -> Unit)? = null

    private var queue: List<LedSignal> = emptyList()
    private var index = -1
    private var lit = false
    private var litSince = 0L
    private var shift = Point(0f, 0f)

    private var appearance = Appearance()
    private var hole: Box? = null
    private var cornerRadius = 0

    /** Depends on the appearance and the screen, so it is created again when either changes. */
    private var painter: LightPainter? = null

    private val gestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true

            override fun onDoubleTap(e: MotionEvent): Boolean {
                wakeRequested()
                return true
            }
        },
    )

    /** Moves on to the next signal. Until the blink is over, every frame requests the next one. */
    private val startBlink = Runnable {
        if (queue.isEmpty()) return@Runnable
        index = (index + 1) % queue.size
        litSince = SystemClock.uptimeMillis()
        // Moving only between blinks keeps the shift invisible.
        shift = burnInShift(SystemClock.elapsedRealtime())
        lit = true
        invalidate()
    }

    fun setQueue(signals: List<LedSignal>) {
        if (signals == queue) return
        queue = signals
        index = -1 // the next blink starts at the first signal
        lit = false
        invalidate()
        if (isAttachedToWindow) restart()
    }

    fun setAppearance(value: Appearance) {
        if (value == appearance) return
        appearance = value
        painter = null
        invalidate()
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

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        hole = insets.displayCutout?.let(::cameraHole)
        cornerRadius = maxOf(
            insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
            insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0,
        )
        painter = null
        invalidate()
        return super.onApplyWindowInsets(insets)
    }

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

    private fun restart() {
        removeCallbacks(startBlink)
        post(startBlink)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        if (lit) drawLight(canvas)
        onFirstDraw?.let {
            onFirstDraw = null
            it()
        }
    }

    private fun drawLight(canvas: Canvas) {
        val signal = queue[index]
        val elapsed = SystemClock.uptimeMillis() - litSince
        if (elapsed < signal.blink.onMs) {
            painter().draw(canvas, signal.color, signal.blink.levelAt(elapsed), shift)
            postInvalidateOnAnimation()
        } else {
            // This frame is black, and no other is drawn until the next blink.
            lit = false
            postDelayed(startBlink, signal.blink.offMs.toLong())
        }
    }

    private fun painter() = painter ?: LightPainter(
        appearance,
        Screen(width.toFloat(), height.toFloat(), resources.displayMetrics.density, hole, cornerRadius.toFloat()),
    ).also { painter = it }

    // Single taps are swallowed on purpose, so that a pocket can't wake the phone.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestures.onTouchEvent(event)
        return true
    }
}
