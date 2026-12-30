package com.veilleuse.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import kotlin.math.abs

/**
 * Detects a pocket, a bag, or a phone lying face down.
 *
 * It deliberately does not use PROXIMITY_SCREEN_OFF_WAKE_LOCK: many Xiaomi phones have a virtual
 * proximity sensor that reports a short false "near" right after the screen wakes, and that lock
 * would switch the panel off at once. Here, "covered" has to last for [HOLD_MS].
 */
class SensorPocketGuard(
    context: Context,
    private val onCovered: () -> Unit,
    private val onUncovered: () -> Unit,
) : SensorEventListener {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val proximity = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val handler = Handler(Looper.getMainLooper())
    private val confirmCovered = Runnable { if (coveredNow) onCovered() }

    private var near = false
    private var faceDown = false
    private var waiting = false

    /** The latest raw reading, without the hold time. */
    val coveredNow: Boolean get() = near || faceDown

    fun start() {
        stop()
        proximity?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        accelerometer?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    /**
     * Keeps only the proximity sensor, which can wake the CPU and costs next to nothing. The
     * accelerometer can't wake the CPU, so it is useless once the screen is off. A phone lying
     * face down is covered for the proximity sensor as well.
     */
    fun waitForUncover() {
        handler.removeCallbacks(confirmCovered)
        accelerometer?.let { sensors.unregisterListener(this, it) }
        faceDown = false
        waiting = true
    }

    fun stop() {
        handler.removeCallbacks(confirmCovered)
        sensors.unregisterListener(this)
        near = false
        faceDown = false
        waiting = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val before = coveredNow
        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> near = isNear(event.values[0], event.sensor.maximumRange)
            Sensor.TYPE_ACCELEROMETER -> faceDown = isFaceDown(event.values[0], event.values[1], event.values[2])
        }
        if (waiting) {
            if (event.sensor.type == Sensor.TYPE_PROXIMITY && !near) {
                waiting = false
                onUncovered()
            }
            return
        }
        if (coveredNow == before) return
        handler.removeCallbacks(confirmCovered)
        if (coveredNow) handler.postDelayed(confirmCovered, HOLD_MS)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private const val HOLD_MS = 1500L

        /** Many sensors only report 0 and their maximum, which can be below 5 cm. */
        fun isNear(distanceCm: Float, maximumRange: Float): Boolean = distanceCm < minOf(maximumRange, 5f)

        fun isFaceDown(x: Float, y: Float, z: Float): Boolean = z < -8f && abs(x) < 3f && abs(y) < 3f
    }
}
