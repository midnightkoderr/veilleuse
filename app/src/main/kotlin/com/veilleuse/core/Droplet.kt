package com.veilleuse.core

/**
 * A drop of light at one moment. [y] goes from 0 at the light to 1 where it lands, [size] and [level]
 * from 0 to 1. While [neck] is above 0, the drop still hangs on the light.
 */
data class Droplet(val y: Float, val size: Float, val level: Float, val neck: Float)

/** Swells, breaks off, falls faster and faster, and fades. Null once it is over. */
fun dropletAt(elapsedMs: Long): Droplet? {
    val t = elapsedMs / DROPLET_MS
    return when {
        t !in 0f..<1f -> null
        t < BREAKS_OFF -> {
            val part = t / BREAKS_OFF
            Droplet(HANGING * part * part, 0.4f + 0.6f * part, 1f, 1 - part)
        }
        t < LANDS -> {
            val part = (t - BREAKS_OFF) / (LANDS - BREAKS_OFF)
            Droplet(HANGING + (1 - HANGING) * part * part, 1f, 1f, 0f)
        }
        else -> {
            val part = (t - LANDS) / (1 - LANDS)
            Droplet(1f, 1 + part, (1 - part) * (1 - part), 0f)
        }
    }
}

private const val DROPLET_MS = 1100f
private const val BREAKS_OFF = 0.45f
private const val LANDS = 0.8f

/** How far the drop gets before it breaks off. */
private const val HANGING = 0.3f
