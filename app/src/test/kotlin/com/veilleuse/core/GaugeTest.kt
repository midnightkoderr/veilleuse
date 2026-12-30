package com.veilleuse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GaugeTest {

    private val settings = LedSettings(chargingRing = true, transferRing = true)
    private val plugged = BatteryStatus(percent = 50, plugged = true)
    private val download = Transfer("a", "app", 0.25f, 7, GaugeSign.DOWN, updatedAt = 1000)

    @Test
    fun `a transfer comes before the battery until it stalls`() {
        assertEquals(Gauge(0.25f, 7, GaugeSign.DOWN), gauge(listOf(download), plugged, settings, now = 2000))
        assertEquals(GaugeSign.BOLT, gauge(listOf(download), plugged, settings, now = 1_000_000)?.sign)
        assertEquals(0.5f, gauge(emptyList(), plugged, settings, now = 0)?.fraction)
    }

    @Test
    fun `nothing shows without a reason or against the settings`() {
        assertNull(gauge(emptyList(), BatteryStatus(50, plugged = false), settings, now = 0))
        assertNull(gauge(listOf(download), plugged, LedSettings(), now = 2000))
    }

    @Test
    fun `the percentage is optional and needs a known fraction`() {
        val withPercent = settings.copy(gaugePercent = true)
        assertEquals("25%", gauge(listOf(download), plugged, withPercent, now = 2000)?.label)
        assertNull(gauge(listOf(download.copy(fraction = null)), plugged, withPercent, now = 2000)?.label)
        assertNull(gauge(listOf(download), plugged, settings, now = 2000)?.label)
    }

    @Test
    fun `the charging ring replaces the blinking light`() {
        val both = LedSettings(chargingLight = true)
        assertEquals("battery:charging", batterySignal(plugged, both)?.key)
        assertNull(batterySignal(plugged, both.copy(chargingRing = true)))
    }

    @Test
    fun `the words decide the arrow, then the app`() {
        assertEquals(GaugeSign.UP, transferSign("com.android.chrome", "Uploading photo"))
        assertEquals(GaugeSign.DOWN, transferSign("x", "Download: file.zip"))
        assertEquals(GaugeSign.DOWN, transferSign("com.android.chrome", "file.zip"))
        assertEquals(GaugeSign.NONE, transferSign("x", "file.zip"))
    }

    @Test
    fun `a gauge leaves space for its sign`() {
        assertEquals(listOf(0f to 0.25f), gaugeParts(0.25f, 0.1f))
        assertEquals(listOf(0f to 0.4f), gaugeParts(0.5f, 0.1f))
        assertEquals(listOf(0f to 0.4f, 0.6f to 1f), gaugeParts(1f, 0.1f))
        assertEquals(listOf(0f to 0.5f), gaugeParts(0.5f, 0f))
        assertEquals(emptyList<Pair<Float, Float>>(), gaugeParts(0f, 0.1f))
    }

    @Test
    fun `a paused transfer keeps its time when notifications are loaded again`() {
        val manager = LedStateManager()
        manager.putTransfer(download)
        manager.replaceNotifications(emptyList(), listOf(download.copy(updatedAt = 9000)))
        assertEquals(1000L, manager.state.value.transfers.single().updatedAt)
        manager.replaceNotifications(emptyList(), listOf(download.copy(fraction = 0.5f, updatedAt = 9000)))
        assertEquals(9000L, manager.state.value.transfers.single().updatedAt)
        manager.remove("a")
        assertEquals(emptyList<Transfer>(), manager.state.value.transfers)
    }
}
