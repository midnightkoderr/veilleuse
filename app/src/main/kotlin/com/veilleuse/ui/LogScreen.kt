package com.veilleuse.ui

import android.text.format.DateFormat
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veilleuse.R
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.LogEvent
import com.veilleuse.service.appName
import java.util.Date

@Composable
fun LogScreen(app: VeilleuseApp, onBack: () -> Unit) {
    val entries by app.log.entries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val time = remember(context) { DateFormat.getTimeFormat(context) }
    Page(R.string.log, onBack) {
        Note(R.string.log_text)
        Section {
            if (entries.isEmpty()) Note(R.string.log_empty)
            for (entry in entries) {
                val name = entry.packageName.takeIf { it.isNotEmpty() }
                    ?.let { remember(it) { appName(context, it) } }
                BasicRow(
                    stringResource(entry.event.title),
                    listOfNotNull(time.format(Date(entry.time)), name).joinToString(" · "),
                )
            }
        }
        if (entries.isNotEmpty()) TextButton(onClick = app.log::clear) { Text(stringResource(R.string.log_clear)) }
    }
}

private val LogEvent.title: Int
    get() = when (this) {
        LogEvent.CONNECTED -> R.string.log_connected
        LogEvent.DISCONNECTED -> R.string.log_disconnected
        LogEvent.LIT -> R.string.log_lit
        LogEvent.TIME_LIMIT -> R.string.log_time_limit
        LogEvent.COVERED -> R.string.log_covered
        LogEvent.MOVED -> R.string.log_moved
        LogEvent.WAKE_FAILED -> R.string.log_wake_failed
        LogEvent.ENDED -> R.string.log_ended
        LogEvent.DISABLED -> R.string.log_disabled
        LogEvent.IN_CALL -> R.string.log_in_call
        LogEvent.BEDTIME -> R.string.log_bedtime
        LogEvent.LOW_BATTERY -> R.string.log_low_battery
        LogEvent.SKIPPED_APP_OFF -> R.string.log_app_off
        LogEvent.SKIPPED_SILENT -> R.string.log_silent
        LogEvent.SKIPPED_DND -> R.string.log_dnd
    }
