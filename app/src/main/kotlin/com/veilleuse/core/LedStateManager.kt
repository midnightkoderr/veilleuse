package com.veilleuse.core

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** [alertId] changes whenever something new happened that may light up a dark screen. */
data class LedState(
    val signals: List<LedSignal> = emptyList(),
    val alertId: Int = 0,
    val transfers: List<Transfer> = emptyList(),
    /** Notifications the user has seen, with the time they were posted. An update makes them new again. */
    val seen: Map<String, Long> = emptyMap(),
) {
    val testing: Boolean get() = signals.any { it.source == SignalSource.TEST }

    /** The lights to show, in order. An app with several equal notifications appears once. */
    fun queue(mode: QueueMode, hideBattery: Boolean): List<LedSignal> {
        val visible = signals
            .filterNot { hideBattery && it.source == SignalSource.BATTERY }
            .distinctBy { Triple(it.packageName, it.color, it.blink) }
        return if (mode == QueueMode.HIGHEST_PRIORITY) visible.take(1) else visible
    }
}

/** The single source of truth for what should blink. It lives in memory only. */
class LedStateManager {

    private val _state = MutableStateFlow(LedState())
    val state: StateFlow<LedState> = _state.asStateFlow()

    private val _yields = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits when a call or an alarm needs the screen that the black overlay is covering. */
    val yields: SharedFlow<Unit> = _yields.asSharedFlow()

    fun yieldScreen() {
        _yields.tryEmit(Unit)
    }

    fun put(signal: LedSignal, alert: Boolean) = _state.update { old ->
        old.copy(
            signals = sorted(old.signals.filterNot { it.key == signal.key } + signal),
            alertId = if (alert) old.alertId + 1 else old.alertId,
        )
    }

    fun remove(key: String) = _state.update { old ->
        old.copy(
            signals = old.signals.filterNot { it.key == key },
            transfers = old.transfers.filterNot { it.key == key },
        )
    }

    /** A transfer never wakes a dark screen; its notification changes far too often for that. */
    fun putTransfer(transfer: Transfer) = _state.update { old ->
        old.copy(
            signals = old.signals.filterNot { it.key == transfer.key },
            transfers = old.transfers.filterNot { it.key == transfer.key } + transfer,
        )
    }

    /** Ends all lights that came from notifications, until something new happens. */
    fun markSeen() = _state.update { old ->
        val (own, others) = old.signals.partition { it.source in OWN_SOURCES }
        old.copy(signals = own, seen = old.seen + others.associate { it.key to it.postTime })
    }

    fun removeTest() = _state.update { old ->
        old.copy(signals = old.signals.filterNot { it.source == SignalSource.TEST })
    }

    /** Replaces everything that came from notifications and leaves the battery and test lights alone. */
    fun replaceNotifications(
        signals: List<LedSignal>,
        transfers: List<Transfer> = emptyList(),
    ) = _state.update { old ->
        val before = old.transfers.associateBy { it.key }
        old.copy(
            signals = sorted(
                old.signals.filter { it.source in OWN_SOURCES } + signals.filter { old.seen[it.key] != it.postTime },
            ),
            seen = old.seen.filterKeys { key -> signals.any { it.key == key } },
            // One that hasn't moved since keeps its time, or a paused download would never go away.
            transfers = transfers.map { new ->
                val same = before[new.key]?.takeIf { it.fraction == new.fraction }
                if (same != null) new.copy(updatedAt = same.updatedAt) else new
            },
        )
    }

    /** Battery updates arrive often, so only a different [LedSignal.key] counts as a new event. */
    fun setBattery(signal: LedSignal?) = _state.update { old ->
        val previous = old.signals.firstOrNull { it.source == SignalSource.BATTERY }
        old.copy(
            signals = sorted(old.signals.filterNot { it.source == SignalSource.BATTERY } + listOfNotNull(signal)),
            alertId = if (signal != null && signal.key != previous?.key) old.alertId + 1 else old.alertId,
        )
    }

    private fun sorted(signals: List<LedSignal>) =
        signals.sortedWith(compareBy<LedSignal> { it.source }.thenByDescending { it.postTime })

    private companion object {
        /** Lights that don't come from a notification. */
        val OWN_SOURCES = setOf(SignalSource.TEST, SignalSource.BATTERY)
    }
}
