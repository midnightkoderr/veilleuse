package com.veilleuse.ui

import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.veilleuse.R
import com.veilleuse.core.LedSettings
import com.veilleuse.core.QueueMode
import java.util.Calendar
import kotlin.math.roundToInt

private val Timeouts = listOf(5, 15, 30, 60, 180, 0)

@Composable
fun ConditionsScreen(settings: LedSettings, edit: Edit, onBack: () -> Unit) {
    val context = LocalContext.current
    val percent: @Composable (Float) -> String = { stringResource(R.string.percent, it.roundToInt()) }

    Page(R.string.conditions, onBack) {
        Section(R.string.several_apps) {
            Chips(QueueMode.entries, settings.queueMode, { stringResource(it.title) }) { mode ->
                edit { it.copy(queueMode = mode) }
            }
            if (settings.queueMode == QueueMode.SPLIT) Note(R.string.queue_split_text)
        }
        Section(R.string.timeout) {
            // A restored backup may contain a time that isn't in the list.
            val options = (Timeouts + settings.timeoutMinutes).distinct()
            Chips(options, settings.timeoutMinutes, { timeoutName(it) }) { minutes ->
                edit { it.copy(timeoutMinutes = minutes) }
            }
            Note(R.string.timeout_text)
        }
        Section(R.string.stay_dark) {
            SwitchRow(R.string.ignore_silent, settings.ignoreSilent) { on -> edit { it.copy(ignoreSilent = on) } }
            SwitchRow(R.string.respect_dnd, settings.respectDnd) { on -> edit { it.copy(respectDnd = on) } }
            SwitchRow(R.string.pocket_detection, settings.pocketDetection, R.string.pocket_detection_text) { on ->
                edit { it.copy(pocketDetection = on) }
            }
            SwitchRow(R.string.bedtime, settings.bedtimeEnabled) { on -> edit { it.copy(bedtimeEnabled = on) } }
            if (settings.bedtimeEnabled) {
                ActionRow(R.string.bedtime_start, timeText(context, settings.bedtimeStart)) {
                    pickTime(context, settings.bedtimeStart) { time -> edit { it.copy(bedtimeStart = time) } }
                }
                ActionRow(R.string.bedtime_end, timeText(context, settings.bedtimeEnd)) {
                    pickTime(context, settings.bedtimeEnd) { time -> edit { it.copy(bedtimeEnd = time) } }
                }
            }
            SliderRow(R.string.min_battery, settings.minBatteryPercent.toFloat(), 0f..100f, 5f, percent) { value ->
                edit { it.copy(minBatteryPercent = value.roundToInt()) }
            }
        }
        Section(R.string.battery_light) {
            SwitchRow(R.string.charging_light, settings.chargingLight, R.string.charging_light_text) { on ->
                edit { it.copy(chargingLight = on) }
            }
            SwitchRow(R.string.low_battery_light, settings.lowBatteryLight, R.string.low_battery_light_text) { on ->
                edit { it.copy(lowBatteryLight = on) }
            }
            if (settings.lowBatteryLight) {
                SliderRow(R.string.low_battery, settings.lowBatteryPercent.toFloat(), 0f..100f, 5f, percent) { value ->
                    edit { it.copy(lowBatteryPercent = value.roundToInt()) }
                }
                if (settings.lowBatteryPercent <= settings.minBatteryPercent) Note(R.string.low_battery_conflict)
            }
        }
    }
}

@Composable
private fun timeoutName(minutes: Int): String = when {
    minutes == 0 -> stringResource(R.string.no_limit)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.hours, minutes / 60, minutes / 60)
    else -> stringResource(R.string.minutes, minutes)
}

private val QueueMode.title: Int
    get() = when (this) {
        QueueMode.SPLIT -> R.string.queue_split
        QueueMode.CYCLE -> R.string.queue_cycle
        QueueMode.HIGHEST_PRIORITY -> R.string.queue_priority
    }

/** In the phone's 12 or 24 hour format. */
private fun timeText(context: Context, minuteOfDay: Int): String {
    val time = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
        set(Calendar.MINUTE, minuteOfDay % 60)
    }
    return DateFormat.getTimeFormat(context).format(time.time)
}

private fun pickTime(context: Context, minuteOfDay: Int, onPick: (Int) -> Unit) = TimePickerDialog(
    context,
    { _, hour, minute -> onPick(hour * 60 + minute) },
    minuteOfDay / 60,
    minuteOfDay % 60,
    DateFormat.is24HourFormat(context),
).show()
