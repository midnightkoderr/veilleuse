package com.veilleuse.core

import com.veilleuse.service.SensorPocketGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesAndPolicyTest {

    private val settings = LedSettings()
    private val chat = NotificationFacts("chat", importance = 3)

    @Test
    fun `ordinary notifications light up, noise does not`() {
        assertTrue(shouldLight(chat, settings))
        assertTrue(shouldLight(chat.copy(importance = null), settings))
        assertFalse(shouldLight(chat.copy(ongoing = true), settings))
        assertFalse(shouldLight(chat.copy(media = true), settings))
        assertFalse(shouldLight(chat.copy(progress = true), settings))
        assertFalse(shouldLight(chat.copy(redundantSummary = true), settings))
        assertFalse(shouldLight(chat.copy(suspended = true), settings))
    }

    @Test
    fun `minimum importance is always ignored, silent only by default`() {
        val loud = settings.copy(ignoreSilent = false)
        assertFalse(shouldLight(chat.copy(importance = 2), settings))
        assertTrue(shouldLight(chat.copy(importance = 2), loud))
        assertFalse(shouldLight(chat.copy(importance = 1), loud))
    }

    @Test
    fun `do not disturb and switched off apps are respected`() {
        val dnd = chat.copy(hiddenByDnd = true)
        assertFalse(shouldLight(dnd, settings))
        assertTrue(shouldLight(dnd, settings.copy(respectDnd = false)))
        assertFalse(shouldLight(chat, settings.copy(appRules = mapOf("chat" to AppRule(enabled = false)))))
    }

    @Test
    fun `a keyword rule beats the app rule, which beats the icon color`() {
        val fast = Blink(BlinkPattern.HEARTBEAT, 100, 500)
        val rules = settings.copy(
            appRules = mapOf("chat" to AppRule(color = 2, blink = fast)),
            keywordRules = listOf(KeywordRule("  "), KeywordRule("Ada", KeywordTarget.TITLE, color = 3)),
        )
        assertEquals(
            Look(3, fast, SignalSource.KEYWORD_RULE),
            resolveLook("chat", "ada lovelace", "hello", rules) { 1 },
        )
        assertEquals(
            Look(2, fast, SignalSource.NOTIFICATION),
            resolveLook("chat", "Group", "Ada wrote", rules) { 1 },
        )
        assertEquals(
            Look(1, settings.blink, SignalSource.NOTIFICATION),
            resolveLook("mail", "Group", "", rules) { 1 },
        )
    }

    @Test
    fun `bedtime may cross midnight`() {
        val start = 23 * 60
        val end = 7 * 60
        assertTrue(isBedtime(start, start, end))
        assertTrue(isBedtime(0, start, end))
        assertFalse(isBedtime(end, start, end))
        assertFalse(isBedtime(12 * 60, start, end))
        assertTrue(isBedtime(13 * 60, 12 * 60, 14 * 60))
        assertFalse(isBedtime(5, 5, 5))
    }

    @Test
    fun `the light is blocked for the right reason`() {
        val fine = Conditions(true, BatteryStatus(50), minuteOfDay = 0, inCall = false)
        assertNull(blockReason(settings, fine))
        assertEquals(BlockReason.DISABLED, blockReason(settings.copy(enabled = false), fine))
        assertEquals(BlockReason.NOTHING_TO_SHOW, blockReason(settings, fine.copy(hasSignals = false)))
        assertEquals(BlockReason.IN_CALL, blockReason(settings, fine.copy(inCall = true)))
        assertEquals(BlockReason.BEDTIME, blockReason(settings.copy(bedtimeEnabled = true), fine))
        assertEquals(BlockReason.LOW_BATTERY, blockReason(settings, fine.copy(battery = BatteryStatus(5))))
        assertNull(blockReason(settings, fine.copy(battery = BatteryStatus(5, plugged = true))))
    }

    @Test
    fun `battery lights are off by default and follow the charger`() {
        assertNull(batterySignal(BatteryStatus(5), settings))
        assertNull(batterySignal(BatteryStatus(100, plugged = true), settings))
        val on = settings.copy(lowBatteryLight = true, chargingLight = true)
        assertEquals("battery:low", batterySignal(BatteryStatus(14), on)?.key)
        assertNull(batterySignal(BatteryStatus(15), on))
        assertEquals("battery:charging", batterySignal(BatteryStatus(14, plugged = true), on)?.key)
        assertEquals("battery:full", batterySignal(BatteryStatus(100, plugged = true), on)?.key)
    }

    @Test
    fun `sensor readings`() {
        assertTrue(SensorPocketGuard.isNear(0f, 5f))
        assertFalse(SensorPocketGuard.isNear(5f, 5f))
        assertFalse(SensorPocketGuard.isNear(1f, 1f)) // reports only 0 or 1
        assertTrue(SensorPocketGuard.isFaceDown(0.2f, -0.1f, -9.8f))
        assertFalse(SensorPocketGuard.isFaceDown(0f, 0f, 9.8f))
        assertFalse(SensorPocketGuard.isFaceDown(5f, 0f, -8.4f))
    }
}
