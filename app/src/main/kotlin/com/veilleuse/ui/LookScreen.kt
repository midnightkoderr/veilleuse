package com.veilleuse.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import com.veilleuse.core.Appearance
import com.veilleuse.core.EdgeShape
import com.veilleuse.core.LedSettings
import com.veilleuse.core.LedStyle
import kotlin.math.roundToInt

typealias Edit = ((LedSettings) -> LedSettings) -> Unit

@Composable
fun LookScreen(settings: LedSettings, edit: Edit, onPosition: () -> Unit, onBack: () -> Unit) {
    val saved = settings.appearance
    // Follows the sliders while they move.
    var look by remember(saved) { mutableStateOf(saved) }
    val lights = remember(settings.defaultColor, settings.blink) { listOf(settings.defaultColor to settings.blink) }

    Scaffold(topBar = { TopBar(stringResource(R.string.look), onBack) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // Stays in place, so that every change below is visible.
            LightPreview(
                look,
                lights,
                Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(MaterialTheme.shapes.extraLarge),
            )
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                Section(R.string.style) {
                    Chips(LedStyle.entries, saved.style, { stringResource(it.title) }) { style ->
                        edit { it.copy(appearance = it.appearance.copy(style = style)) }
                    }
                    StyleSettings(saved, { look = it }) { change ->
                        edit { it.copy(appearance = change(it.appearance)) }
                    }
                    if (saved.style != LedStyle.EDGE) {
                        ActionRow(R.string.position, stringResource(R.string.position_text), onClick = onPosition)
                    }
                }
                Section(R.string.blink) {
                    BlinkEditor(settings.blink) { blink -> edit { it.copy(blink = blink) } }
                }
                Section(R.string.default_color) {
                    Note(R.string.default_color_text)
                    ColorPicker(settings.defaultColor) { color -> edit { it.copy(defaultColor = color) } }
                }
                Section(R.string.brightness) {
                    SliderRow(
                        R.string.panel_brightness,
                        settings.brightness * 100,
                        1f..100f,
                        1f,
                        { stringResource(R.string.percent, it.roundToInt()) },
                    ) { percent -> edit { it.copy(brightness = percent / 100) } }
                    Note(R.string.brightness_text)
                }
            }
        }
    }
}

@Composable
private fun StyleSettings(
    look: Appearance,
    onPreview: (Appearance) -> Unit,
    onChange: ((Appearance) -> Appearance) -> Unit,
) {
    @Composable
    fun DpSlider(
        title: Int,
        value: Float,
        range: ClosedFloatingPointRange<Float>,
        set: Appearance.(Float) -> Appearance,
    ) = SliderRow(
        title,
        value,
        range,
        0.5f,
        { stringResource(R.string.dp, it) },
        onPreview = { onPreview(look.set(it)) },
    ) { size -> onChange { it.set(size) } }

    when (look.style) {
        LedStyle.DIODE -> DpSlider(R.string.size, look.sizeDp, Appearance.SIZE_DP) { copy(sizeDp = it) }
        LedStyle.CUTOUT_RING -> {
            DpSlider(R.string.ring_gap, look.ringGapDp, Appearance.RING_GAP_DP) { copy(ringGapDp = it) }
            DpSlider(R.string.ring_stroke, look.ringStrokeDp, Appearance.RING_STROKE_DP) { copy(ringStrokeDp = it) }
            DpSlider(R.string.ring_x, look.ringOffsetXDp, Appearance.RING_OFFSET_DP) { copy(ringOffsetXDp = it) }
            DpSlider(R.string.ring_y, look.ringOffsetYDp, Appearance.RING_OFFSET_DP) { copy(ringOffsetYDp = it) }
        }
        LedStyle.EDGE -> {
            Chips(EdgeShape.entries, look.edgeShape, { stringResource(it.title) }) { shape ->
                onChange { it.copy(edgeShape = shape) }
            }
            DpSlider(R.string.size, look.sizeDp, Appearance.SIZE_DP) { copy(sizeDp = it) }
        }
    }
}

private val EdgeShape.title: Int
    get() = when (this) {
        EdgeShape.TOP_GLOW -> R.string.edge_top
        EdgeShape.LEFT_CORNER -> R.string.edge_left
        EdgeShape.RIGHT_CORNER -> R.string.edge_right
    }
