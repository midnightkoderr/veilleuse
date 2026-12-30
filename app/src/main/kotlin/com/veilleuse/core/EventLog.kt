package com.veilleuse.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class LogEvent {
    CONNECTED,
    DISCONNECTED,
    LIT,
    TIME_LIMIT,
    COVERED,
    MOVED,
    WAKE_FAILED,
    ENDED,

    // The light had to stay off.
    DISABLED,
    IN_CALL,
    BEDTIME,
    LOW_BATTERY,

    // A notification got no light.
    SKIPPED_APP_OFF,
    SKIPPED_SILENT,
    SKIPPED_DND,
}

/** [packageName] is empty unless the event is about an app. There is no field for what a notification says. */
data class LogEntry(val time: Long, val event: LogEvent, val packageName: String = "")

/** Explains why the light did or didn't show. It lives in memory only and forgets the oldest entries. */
class EventLog(private val clock: () -> Long = System::currentTimeMillis) {

    private val _entries = MutableStateFlow(emptyList<LogEntry>())

    /** The newest one first. */
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun add(event: LogEvent, packageName: String = "") = _entries.update { old ->
        val last = old.firstOrNull()
        // The same reason again says nothing new.
        val rest = if (last?.event == event && last.packageName == packageName) old.drop(1) else old
        (listOf(LogEntry(clock(), event, packageName)) + rest).take(MAX_ENTRIES)
    }

    fun clear() {
        _entries.value = emptyList()
    }

    companion object {
        const val MAX_ENTRIES = 100
    }
}

val BlockReason.logEvent: LogEvent?
    get() = when (this) {
        BlockReason.DISABLED -> LogEvent.DISABLED
        BlockReason.NOTHING_TO_SHOW -> null
        BlockReason.IN_CALL -> LogEvent.IN_CALL
        BlockReason.BEDTIME -> LogEvent.BEDTIME
        BlockReason.LOW_BATTERY -> LogEvent.LOW_BATTERY
    }
