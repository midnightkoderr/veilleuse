package com.veilleuse.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import com.veilleuse.core.LedSignal

/** A black screen with one blinking dot that moves on to the next signal after every blink. */
@SuppressLint("ViewConstructor")
class LedView(context: Context, private val wakeRequested: () -> Unit) : View(context) {

    /** Called once, when the black background has been drawn for the first time. */
    var onFirstDraw: (() -> Unit)? = null

    private var queue: List<LedSignal> = emptyList()
    private var index = 0
    private var lit = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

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

    private val blink = object : Runnable {
        override fun run() {
            if (queue.isEmpty()) return
            lit = !lit
            if (lit) index = (index + 1) % queue.size
            invalidate()
            val timing = queue[index].blink
            postDelayed(this, (if (lit) timing.onMs else timing.offMs).toLong())
        }
    }

    fun setQueue(signals: List<LedSignal>) {
        if (signals == queue) return
        queue = signals
        index = signals.size - 1 // the next blink starts at the first signal
        lit = false
        invalidate()
        if (isAttachedToWindow) restart()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        restart()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(blink)
        super.onDetachedFromWindow()
    }

    private fun restart() {
        removeCallbacks(blink)
        post(blink)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        if (lit) {
            val density = resources.displayMetrics.density
            paint.color = queue[index].color
            canvas.drawCircle(width - 24 * density, 16 * density, 3 * density, paint)
        }
        onFirstDraw?.let {
            onFirstDraw = null
            it()
        }
    }

    // Single taps are swallowed on purpose, so that a pocket can't wake the phone.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestures.onTouchEvent(event)
        return true
    }
}
