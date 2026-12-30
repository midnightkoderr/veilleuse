package com.veilleuse.core

enum class Phase {
    IDLE,

    /** The screen is still off while the pocket sensors get a moment to report. */
    PROBING,

    /** The black overlay is up and the light is blinking. */
    LIT,

    /** The screen is off again and only the proximity sensor is watching. */
    COVERED,
}

enum class Event {
    SCREEN_OFF,
    SCREEN_ON,
    UNLOCKED,
    NEW_SIGNAL,

    /** Signals, settings, battery or time changed, so the light may no longer be allowed. */
    CONDITIONS_CHANGED,
    PROBE_CLEAR,
    COVERED,
    UNCOVERED,
    TIMED_OUT,

    /** The phone was picked up or carried around. */
    MOVED,
    DOUBLE_TAP,
    WAKE_FAILED,

    /** A call or an alarm needs the screen. */
    YIELD,
}

enum class Action { NONE, PROBE, SHOW, REWAKE, HIDE, HIDE_AND_LOCK, STOP_WATCHING }

/**
 * Decides when the light starts and stops. It has no Android dependencies: the overlay controller
 * reports events and carries out the returned [Action].
 */
class LightSession {

    var phase = Phase.IDLE
        private set

    /** Set once the light was shown long enough or switched off by hand. A new event clears it. */
    private var spent = false

    /** The time limit has ended the light, and the notifications are still waiting. */
    var resting = false
        private set

    /** The light is only back for a moment, because the phone was moved. */
    private var glance = false
    private var usedMs = 0L
    private var litSince = 0L
    private var shownAt = 0L
    private var rewoken = false

    fun on(event: Event, allowed: Boolean, screenOff: Boolean, now: Long): Action = when (event) {
        Event.SCREEN_OFF -> when (phase) {
            Phase.IDLE -> startIf(allowed && !spent)
            // Some systems switch the panel off again right after a notification woke it.
            Phase.LIT -> if (!rewoken && now - shownAt < EARLY_OFF_MS) {
                rewoken = true
                Action.REWAKE
            } else {
                spent = true
                stop(Action.HIDE, now)
            }
            else -> Action.NONE
        }

        // While lit, this is the echo of our own wake-up.
        Event.SCREEN_ON -> if (phase == Phase.LIT) Action.NONE else endByUser(now)

        Event.UNLOCKED, Event.DOUBLE_TAP, Event.YIELD -> endByUser(now)

        Event.NEW_SIGNAL -> {
            refresh(now)
            if (phase == Phase.IDLE) startIf(allowed && screenOff) else Action.NONE
        }

        Event.CONDITIONS_CHANGED -> if (allowed) Action.NONE else stop(Action.HIDE_AND_LOCK, now)

        Event.PROBE_CLEAR -> if (phase == Phase.PROBING) showIf(allowed, now) else Action.NONE

        Event.UNCOVERED -> if (phase == Phase.COVERED) showIf(allowed, now) else Action.NONE

        Event.COVERED -> when (phase) {
            Phase.PROBING -> {
                phase = Phase.COVERED
                Action.NONE
            }
            Phase.LIT -> {
                usedMs += now - litSince
                phase = Phase.COVERED
                Action.HIDE_AND_LOCK
            }
            else -> Action.NONE
        }

        Event.MOVED -> if (phase == Phase.IDLE && resting && allowed && screenOff) {
            refresh(now)
            glance = true
            startIf(true)
        } else {
            Action.NONE
        }

        Event.TIMED_OUT -> if (phase == Phase.LIT) {
            spent = true
            resting = true
            stop(Action.HIDE_AND_LOCK, now)
        } else {
            Action.NONE
        }

        Event.WAKE_FAILED -> if (phase == Phase.LIT) {
            spent = true
            stop(Action.HIDE, now)
        } else {
            Action.NONE
        }
    }

    /** Only time spent blinking counts, so a phone in a pocket keeps its remaining time. */
    fun remainingMs(timeoutMs: Long, now: Long): Long {
        val current = if (phase == Phase.LIT) now - litSince else 0
        val limit = if (glance) minOf(timeoutMs, GLANCE_MS) else timeoutMs
        return (limit - usedMs - current).coerceAtLeast(0)
    }

    private fun startIf(condition: Boolean): Action {
        if (!condition) return Action.NONE
        phase = Phase.PROBING
        return Action.PROBE
    }

    private fun showIf(allowed: Boolean, now: Long): Action {
        if (!allowed) return stop(Action.HIDE, now)
        phase = Phase.LIT
        litSince = now
        shownAt = now
        rewoken = false
        return Action.SHOW
    }

    private fun endByUser(now: Long): Action {
        val action = stop(Action.HIDE, now)
        refresh(now)
        return action
    }

    private fun refresh(now: Long) {
        spent = false
        resting = false
        glance = false
        usedMs = 0
        litSince = now
    }

    /** [whenLit] only makes sense with a window on screen; otherwise just the sensors are stopped. */
    private fun stop(whenLit: Action, now: Long): Action {
        val previous = phase
        phase = Phase.IDLE
        return when (previous) {
            Phase.IDLE -> Action.NONE
            Phase.PROBING, Phase.COVERED -> Action.STOP_WATCHING
            Phase.LIT -> {
                usedMs += now - litSince
                whenLit
            }
        }
    }

    companion object {
        const val EARLY_OFF_MS = 1500L
        const val GLANCE_MS = 30_000L
    }
}
