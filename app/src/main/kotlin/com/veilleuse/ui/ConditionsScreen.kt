package com.veilleuse.ui

import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import com.veilleuse.core.LedSettings
import com.veilleuse.core.QueueMode
import java.util.Calendar
import kotlin.math.roundToInt

/** In seconds. */
private val Timeouts = listOf(5 * 60, 15 * 60, 30 * 60, 3600, 3 * 3600, 0)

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
            var typing by rememberSaveable { mutableStateOf(false) }
            // A custom time gets its own chip. Null opens the dialog.
            val options = (Timeouts + settings.timeoutSeconds).distinct() + null
            Chips(options, settings.timeoutSeconds, { timeoutName(it) }) { seconds ->
                if (seconds == null) typing = true else edit { it.copy(timeoutSeconds = seconds) }
            }
            if (typing) {
                TimeoutDialog(
                    settings.timeoutSeconds,
                    onSave = { seconds ->
                        edit { it.copy(timeoutSeconds = seconds) }
                        typing = false
                    },
                    onDismiss = { typing = false },
                )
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
private fun timeoutName(seconds: Int?): String = when {
    seconds == null -> stringResource(R.string.custom_timeout)
    seconds == 0 -> stringResource(R.string.no_limit)
    seconds % 3600 == 0 -> pluralStringResource(R.plurals.hours, seconds / 3600, seconds / 3600)
    else -> listOf(
        R.string.hours_short to seconds / 3600,
        R.string.minutes to seconds / 60 % 60,
        R.string.seconds to seconds % 60,
    ).filter { (_, value) -> value > 0 }.map { (unit, value) -> stringResource(unit, value) }.joinToString(" ")
}

/** Each field may go past 59, so 90 minutes can be typed as such. */
@Composable
private fun TimeoutDialog(current: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    fun start(value: Int) = if (value == 0) "" else value.toString()
    var hours by rememberSaveable { mutableStateOf(start(current / 3600)) }
    var minutes by rememberSaveable { mutableStateOf(start(current / 60 % 60)) }
    var seconds by rememberSaveable { mutableStateOf(start(current % 60)) }
    fun number(text: String) = text.toIntOrNull() ?: 0
    val total = number(hours) * 3600 + number(minutes) * 60 + number(seconds)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.timeout)) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(R.string.field_hours, hours, Modifier.weight(1f)) { hours = it }
                    NumberField(R.string.field_minutes, minutes, Modifier.weight(1f)) { minutes = it }
                    NumberField(R.string.field_seconds, seconds, Modifier.weight(1f)) { seconds = it }
                }
                Text(
                    stringResource(R.string.custom_timeout_range),
                    Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(total) }, enabled = total in LedSettings.CUSTOM_TIMEOUT_SECONDS) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NumberField(label: Int, value: String, modifier: Modifier, onChange: (String) -> Unit) = OutlinedTextField(
    value = value,
    // Five digits are enough for 24 hours in seconds, and can't overflow.
    onValueChange = { text -> onChange(text.filter { it in '0'..'9' }.take(5)) },
    modifier = modifier,
    label = { Text(stringResource(label), maxLines = 1) },
    placeholder = { Text("0") },
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    singleLine = true,
)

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
