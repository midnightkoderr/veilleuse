package com.veilleuse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LedStateManagerTest {

    private val manager = LedStateManager()
    private val state get() = manager.state.value

    private fun signal(
        key: String,
        app: String = key,
        source: SignalSource = SignalSource.NOTIFICATION,
        time: Long = 0,
    ) = LedSignal(key, app, color = 1, blink = Blink(), source = source, postTime = time)

    private fun keys(mode: QueueMode = QueueMode.CYCLE, hideBattery: Boolean = false) =
        state.queue(mode, hideBattery).map { it.key }

    @Test
    fun `keyword rules come first, then the newest, then the battery`() {
        manager.setBattery(signal("battery:low", source = SignalSource.BATTERY))
        manager.put(signal("old", time = 1), alert = true)
        manager.put(signal("new", time = 2), alert = true)
        manager.put(signal("vip", source = SignalSource.KEYWORD_RULE), alert = true)
        assertEquals(listOf("vip", "new", "old", "battery:low"), keys())
        assertEquals(listOf("vip"), keys(QueueMode.HIGHEST_PRIORITY))
        assertEquals(listOf("vip", "new", "old"), keys(hideBattery = true))
    }

    @Test
    fun `ending the test leaves the other lights alone`() {
        manager.put(signal("a"), alert = true)
        manager.put(testSignal(LedSettings()), alert = true)
        assertEquals(true, state.testing)
        manager.removeTest()
        assertEquals(false, state.testing)
        assertEquals(listOf("a"), keys())
    }

    @Test
    fun `an app with several equal notifications blinks once per round`() {
        manager.put(signal("a", app = "chat", time = 1), alert = true)
        manager.put(signal("b", app = "chat", time = 2), alert = true)
        assertEquals(listOf("b"), keys())
        manager.remove("b")
        assertEquals(listOf("a"), keys())
    }

    @Test
    fun `an update replaces the old signal and only alerts when asked`() {
        manager.put(signal("a", time = 1), alert = true)
        val alertId = state.alertId
        manager.put(signal("a", time = 2), alert = false)
        assertEquals(1, state.signals.size)
        assertEquals(alertId, state.alertId)
        manager.put(signal("a", time = 3), alert = true)
        assertNotEquals(alertId, state.alertId)
    }

    @Test
    fun `reloading notifications keeps the battery light and does not alert`() {
        manager.setBattery(signal("battery:low", source = SignalSource.BATTERY))
        manager.put(signal("gone"), alert = true)
        val alertId = state.alertId
        manager.replaceNotifications(listOf(signal("a")))
        assertEquals(listOf("a", "battery:low"), keys())
        assertEquals(alertId, state.alertId)
    }

    @Test
    fun `a test light comes first and survives reloading notifications`() {
        manager.put(signal("vip", source = SignalSource.KEYWORD_RULE), alert = true)
        manager.put(signal("test", source = SignalSource.TEST), alert = true)
        assertEquals(listOf("test", "vip"), keys())
        manager.replaceNotifications(listOf(signal("a")))
        assertEquals(listOf("test", "a"), keys())
    }

    @Test
    fun `only a different battery light alerts`() {
        manager.setBattery(signal("battery:charging", source = SignalSource.BATTERY))
        val alertId = state.alertId
        manager.setBattery(signal("battery:charging", source = SignalSource.BATTERY))
        assertEquals(alertId, state.alertId)
        manager.setBattery(signal("battery:full", source = SignalSource.BATTERY))
        assertNotEquals(alertId, state.alertId)
        manager.setBattery(null)
        assertEquals(emptyList<String>(), keys())
    }

    @Test
    fun `seen notifications stay dark until they are updated`() {
        manager.setBattery(signal("battery:low", source = SignalSource.BATTERY))
        manager.put(signal("a", time = 1), alert = true)
        manager.markSeen()
        assertEquals(listOf("battery:low"), keys())
        manager.replaceNotifications(listOf(signal("a", time = 1), signal("b", time = 1)))
        assertEquals(listOf("b", "battery:low"), keys())
        manager.replaceNotifications(listOf(signal("a", time = 2)))
        assertEquals(listOf("a", "battery:low"), keys())
    }
}
