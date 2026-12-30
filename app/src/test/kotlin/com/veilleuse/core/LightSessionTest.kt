package com.veilleuse.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LightSessionTest {

    private val session = LightSession()
    private var now = 10_000L

    private fun send(event: Event, allowed: Boolean = true, screenOff: Boolean = true) =
        session.on(event, allowed, screenOff, now)

    private fun light() {
        send(Event.SCREEN_OFF)
        assertEquals(Action.SHOW, send(Event.PROBE_CLEAR))
        send(Event.SCREEN_ON) // the echo of our own wake-up
        assertEquals(Phase.LIT, session.phase)
    }

    @Test
    fun `screen off starts with a sensor probe`() {
        assertEquals(Action.PROBE, send(Event.SCREEN_OFF))
        assertEquals(Action.SHOW, send(Event.PROBE_CLEAR))
        assertEquals(Phase.LIT, session.phase)
    }

    @Test
    fun `nothing starts when the light is not allowed`() {
        assertEquals(Action.NONE, send(Event.SCREEN_OFF, allowed = false))
        assertEquals(Action.NONE, send(Event.NEW_SIGNAL, allowed = false))
        assertEquals(Phase.IDLE, session.phase)
    }

    @Test
    fun `a new signal does nothing while the phone is in use`() {
        assertEquals(Action.NONE, send(Event.NEW_SIGNAL, screenOff = false))
        assertEquals(Action.PROBE, send(Event.NEW_SIGNAL, screenOff = true))
    }

    @Test
    fun `waking the phone during the probe cancels it`() {
        send(Event.SCREEN_OFF)
        assertEquals(Action.STOP_WATCHING, send(Event.SCREEN_ON))
        assertEquals(Action.NONE, send(Event.PROBE_CLEAR))
        assertEquals(Phase.IDLE, session.phase)
    }

    @Test
    fun `a timeout keeps the light off until something new happens`() {
        light()
        assertEquals(Action.HIDE_AND_LOCK, send(Event.TIMED_OUT))
        assertEquals(Action.NONE, send(Event.SCREEN_OFF))
        assertEquals(Action.PROBE, send(Event.NEW_SIGNAL))
    }

    @Test
    fun `a timeout is forgotten when the user wakes the phone`() {
        light()
        send(Event.TIMED_OUT)
        send(Event.SCREEN_OFF)
        send(Event.SCREEN_ON)
        assertEquals(Action.PROBE, send(Event.SCREEN_OFF))
    }

    @Test
    fun `an early screen off is undone once`() {
        light()
        now += 500
        assertEquals(Action.REWAKE, send(Event.SCREEN_OFF))
        now += 500
        assertEquals(Action.HIDE, send(Event.SCREEN_OFF))
        assertEquals(Phase.IDLE, session.phase)
    }

    @Test
    fun `the power button switches the light off for good`() {
        light()
        now += LightSession.EARLY_OFF_MS
        assertEquals(Action.HIDE, send(Event.SCREEN_OFF))
        assertEquals(Action.NONE, send(Event.SCREEN_OFF))
    }

    @Test
    fun `a double tap shows the lock screen and the light returns later`() {
        light()
        assertEquals(Action.HIDE, send(Event.DOUBLE_TAP))
        assertEquals(Action.PROBE, send(Event.SCREEN_OFF))
    }

    @Test
    fun `a pocket switches the screen off and taking the phone out brings the light back`() {
        light()
        assertEquals(Action.HIDE_AND_LOCK, send(Event.COVERED))
        assertEquals(Action.NONE, send(Event.SCREEN_OFF))
        assertEquals(Action.NONE, send(Event.NEW_SIGNAL))
        assertEquals(Action.SHOW, send(Event.UNCOVERED))
    }

    @Test
    fun `a covered phone never lights up`() {
        send(Event.SCREEN_OFF)
        assertEquals(Action.NONE, send(Event.COVERED))
        assertEquals(Phase.COVERED, session.phase)
        assertEquals(Action.STOP_WATCHING, send(Event.CONDITIONS_CHANGED, allowed = false))
        assertEquals(Action.NONE, send(Event.UNCOVERED))
    }

    @Test
    fun `dismissing the last notification switches the screen off`() {
        light()
        assertEquals(Action.NONE, send(Event.CONDITIONS_CHANGED))
        assertEquals(Action.HIDE_AND_LOCK, send(Event.CONDITIONS_CHANGED, allowed = false))
    }

    @Test
    fun `calls get the screen without locking it`() {
        light()
        assertEquals(Action.HIDE, send(Event.YIELD))
        assertEquals(Action.NONE, send(Event.YIELD))
    }

    @Test
    fun `a failed wake-up removes the window`() {
        light()
        assertEquals(Action.HIDE, send(Event.WAKE_FAILED))
        assertEquals(Action.NONE, send(Event.SCREEN_OFF))
    }

    @Test
    fun `time in a pocket does not count towards the timeout`() {
        light()
        now += 10_000
        assertEquals(50_000L, session.remainingMs(60_000, now))
        send(Event.COVERED)
        now += 1_000_000
        assertEquals(50_000L, session.remainingMs(60_000, now))
        send(Event.UNCOVERED)
        now += 20_000
        assertEquals(30_000L, session.remainingMs(60_000, now))
        send(Event.NEW_SIGNAL, screenOff = false)
        assertEquals(60_000L, session.remainingMs(60_000, now))
    }

    @Test
    fun `moving the phone after the time limit shows the light for a moment`() {
        light()
        send(Event.TIMED_OUT)
        assertEquals(true, session.resting)
        assertEquals(Action.PROBE, send(Event.MOVED))
        assertEquals(Action.SHOW, send(Event.PROBE_CLEAR))
        assertEquals(LightSession.GLANCE_MS, session.remainingMs(3_600_000, now))
        send(Event.TIMED_OUT)
        assertEquals(true, session.resting)
        send(Event.NEW_SIGNAL)
        assertEquals(3_600_000, session.remainingMs(3_600_000, now))
    }

    @Test
    fun `moving does nothing if the user switched the light off or nothing is waiting`() {
        light()
        now += 5_000
        send(Event.SCREEN_OFF)
        assertEquals(Action.NONE, send(Event.MOVED))
        send(Event.SCREEN_ON)
        light()
        send(Event.TIMED_OUT)
        assertEquals(Action.NONE, send(Event.MOVED, allowed = false))
    }
}
