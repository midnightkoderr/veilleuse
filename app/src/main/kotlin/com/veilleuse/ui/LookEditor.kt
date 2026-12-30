package com.veilleuse.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import com.veilleuse.core.Appearance
import com.veilleuse.core.Blink
import com.veilleuse.core.BlinkPattern
import com.veilleuse.core.changedTo
import kotlin.math.roundToInt

private val Swatches = listOf(
    0xFFFF1744, 0xFFFF6D00, 0xFFFFC400, 0xFF76FF03, 0xFF00E676, 0xFF00E5FF,
    0xFF2979FF, 0xFF651FFF, 0xFFD500F9, 0xFFFF4081, 0xFFFFFFFF,
).map { it.toInt() }

@Composable
fun ColorPicker(color: Int, onChange: (Int) -> Unit) {
    FlowRow(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (swatch in Swatches) {
            val name = "#%06X".format(swatch and 0xFFFFFF)
            val ring = if (swatch == color) MaterialTheme.colorScheme.onSurface else Color.Transparent
            Spacer(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .selectable(swatch == color, role = Role.RadioButton) { onChange(swatch) }
                    .semantics { contentDescription = name }
                    .border(2.dp, ring, CircleShape)
                    .padding(5.dp)
                    .background(Color(swatch), CircleShape),
            )
        }
    }
    val hue = remember(color) { FloatArray(3).also { AndroidColor.colorToHSV(color, it) }[0] }
    SliderRow(R.string.hue, hue, 0f..359f, 1f, { stringResource(R.string.degrees, it.roundToInt()) }) {
        onChange(AndroidColor.HSVToColor(floatArrayOf(it, 1f, 1f)))
    }
}

@Composable
fun BlinkEditor(blink: Blink, onChange: (Blink) -> Unit) {
    Chips(BlinkPattern.entries, blink.pattern, { stringResource(it.title) }) { pattern ->
        onChange(blink.changedTo(pattern))
    }
    if (blink.pattern == BlinkPattern.STEADY) Note(R.string.steady_text)
    if (blink.pattern > BlinkPattern.STEADY) Note(R.string.moving_text)
    val milliseconds: @Composable (Float) -> String = { stringResource(R.string.milliseconds, it.roundToInt()) }
    SliderRow(R.string.blink_on, blink.onMs.toFloat(), 50f..5000f, 50f, milliseconds) {
        onChange(blink.copy(onMs = it.roundToInt()))
    }
    SliderRow(R.string.blink_off, blink.offMs.toFloat(), 0f..10_000f, 100f, milliseconds) {
        onChange(blink.copy(offMs = it.roundToInt()))
    }
}

private val BlinkPattern.title: Int
    get() = when (this) {
        BlinkPattern.PULSE -> R.string.pattern_pulse
        BlinkPattern.BREATHING -> R.string.pattern_breathing
        BlinkPattern.HEARTBEAT -> R.string.pattern_heartbeat
        BlinkPattern.CUSTOM -> R.string.pattern_custom
        BlinkPattern.STEADY -> R.string.pattern_steady
        BlinkPattern.SPINNER -> R.string.pattern_spinner
        BlinkPattern.ORBIT -> R.string.pattern_orbit
        BlinkPattern.SPARKLE -> R.string.pattern_sparkle
        BlinkPattern.RAINBOW -> R.string.pattern_rainbow
    }

/**
 * Edits the color and blink of a rule. Null means automatic. [extra] sits above them, and [onDelete]
 * adds a button for removing the rule.
 */
@Composable
fun LookDialog(
    title: String,
    look: Appearance,
    startColor: Int?,
    startBlink: Blink?,
    autoColor: Int,
    defaultBlink: Blink,
    onSave: (Int?, Blink?) -> Unit,
    onDismiss: () -> Unit,
    canSave: Boolean = true,
    onDelete: (() -> Unit)? = null,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    var color by remember { mutableStateOf(startColor) }
    var blink by remember { mutableStateOf(startBlink) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val light = (color ?: autoColor) to (blink ?: defaultBlink)
                LightPreview(
                    look,
                    remember(light) { listOf(light) },
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(MaterialTheme.shapes.large),
                )
                extra()
                SwitchRow(R.string.own_color, color != null) { color = if (it) autoColor else null }
                color?.let { current -> ColorPicker(current) { color = it } }
                SwitchRow(R.string.own_blink, blink != null) { blink = if (it) defaultBlink else null }
                blink?.let { current -> BlinkEditor(current) { blink = it } }
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.delete_rule), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(color, blink) }, enabled = canSave) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
