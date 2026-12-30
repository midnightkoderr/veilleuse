package com.veilleuse.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener

/**
 * Reports once when the phone is carried around. The sensor hub does this by itself and wakes the CPU,
 * so waiting costs next to nothing. Not every phone has this sensor.
 */
class MotionTrigger(context: Context, private val onMoved: () -> Unit) {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION)
    private var armed = false

    private val listener = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            armed = false
            onMoved()
        }
    }

    fun arm() {
        if (!armed && sensor != null) armed = sensors.requestTriggerSensor(listener, sensor)
    }

    fun cancel() {
        if (armed) sensors.cancelTriggerSensor(listener, sensor)
        armed = false
    }
}
