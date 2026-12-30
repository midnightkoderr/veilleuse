package com.veilleuse.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventLogTest {

    private var now = 0L
    private val log = EventLog { now++ }

    @Test
    fun `the newest entry comes first and repeats only update the time`() {
        log.add(LogEvent.LIT)
        log.add(LogEvent.BEDTIME)
        log.add(LogEvent.BEDTIME)
        assertEquals(listOf(LogEntry(2, LogEvent.BEDTIME), LogEntry(0, LogEvent.LIT)), log.entries.value)
    }

    @Test
    fun `old entries are forgotten`() {
        repeat(500) { log.add(LogEvent.SKIPPED_SILENT, "app$it") }
        assertEquals(EventLog.MAX_ENTRIES, log.entries.value.size)
        assertEquals("app499", log.entries.value.first().packageName)
    }

    @Test
    fun `the log names the setting that kept a notification dark`() {
        val chat = NotificationFacts("chat", importance = 3)
        val settings = LedSettings()
        assertNull(skipReason(chat, settings))
        assertEquals(LogEvent.SKIPPED_SILENT, skipReason(chat.copy(importance = 2), settings))
        assertEquals(LogEvent.SKIPPED_DND, skipReason(chat.copy(hiddenByDnd = true), settings))
        val off = settings.copy(appRules = mapOf("chat" to AppRule(enabled = false)))
        assertEquals(LogEvent.SKIPPED_APP_OFF, skipReason(chat, off))
    }

    @Test
    fun `a droplet falls without going back and then ends`() {
        val drops = (0L..1099L step 10).map { checkNotNull(dropletAt(it)) }
        assertTrue(drops.zipWithNext().all { (a, b) -> b.y >= a.y })
        assertEquals(1f, drops.last().y, 0f)
        assertNull(dropletAt(1100))
    }
}
