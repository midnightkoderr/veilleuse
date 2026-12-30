package com.veilleuse.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veilleuse.R
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.LedSettings
import com.veilleuse.core.LedStyle
import com.veilleuse.service.SetupStatus
import com.veilleuse.service.setupStatus

@Composable
fun HomeScreen(app: VeilleuseApp, settings: LedSettings, onOpen: (Place) -> Unit) {
    val state by app.ledState.state.collectAsStateWithLifecycle()
    val setup = rememberSetupStatus()
    val queue = remember(state, settings.queueMode) {
        state.queue(settings.queueMode, hideBattery = false).map { it.color to it.blink }
    }

    Page(R.string.app_name, onBack = null) {
        if (!setup.canLight) {
            Section {
                ActionRow(R.string.setup_missing, stringResource(R.string.setup_missing_text)) { onOpen(Place.SETUP) }
            }
        }
        LightPreview(
            settings.appearance,
            queue.ifEmpty { listOf(settings.defaultColor to settings.blink) },
            Modifier
                .padding(horizontal = 12.dp, vertical = 12.dp)
                .fillMaxWidth()
                .height(160.dp)
                .clip(MaterialTheme.shapes.extraLarge),
        )
        Section {
            SwitchRow(R.string.light_enabled, settings.enabled) { on ->
                app.settings.edit { it.copy(enabled = on) }
            }
            BasicRow(
                if (queue.isEmpty()) {
                    stringResource(R.string.no_lights)
                } else {
                    pluralStringResource(R.plurals.waiting_lights, queue.size, queue.size)
                },
            )
        }
        Section(R.string.style) {
            Chips(LedStyle.entries, settings.appearance.style, { stringResource(it.title) }) { style ->
                app.settings.edit { it.copy(appearance = it.appearance.copy(style = style)) }
            }
            ActionRow(R.string.look, stringResource(R.string.look_text)) { onOpen(Place.LOOK) }
        }
        Section(R.string.stay_dark) {
            SwitchRow(R.string.pocket_detection, settings.pocketDetection) { on ->
                app.settings.edit { it.copy(pocketDetection = on) }
            }
            SwitchRow(R.string.respect_dnd, settings.respectDnd) { on ->
                app.settings.edit { it.copy(respectDnd = on) }
            }
            SwitchRow(R.string.bedtime, settings.bedtimeEnabled) { on ->
                app.settings.edit { it.copy(bedtimeEnabled = on) }
            }
        }
        Section(R.string.more_settings) {
            ActionRow(R.string.apps, stringResource(R.string.apps_text)) { onOpen(Place.APPS) }
            ActionRow(R.string.rules, stringResource(R.string.rules_text)) { onOpen(Place.RULES) }
            ActionRow(R.string.conditions, stringResource(R.string.conditions_text)) { onOpen(Place.CONDITIONS) }
            ActionRow(R.string.design, stringResource(R.string.design_text)) { onOpen(Place.DESIGN) }
            ActionRow(R.string.backup, stringResource(R.string.backup_text)) { onOpen(Place.BACKUP) }
            ActionRow(R.string.setup, stringResource(R.string.setup_text)) { onOpen(Place.SETUP) }
        }
    }
}

/** Read again whenever the user returns, most likely from the system settings. */
@Composable
fun rememberSetupStatus(): SetupStatus {
    val context = LocalContext.current
    var status by remember { mutableStateOf(setupStatus(context)) }
    LifecycleResumeEffect(Unit) {
        status = setupStatus(context)
        onPauseOrDispose {}
    }
    return status
}

val LedStyle.title: Int
    get() = when (this) {
        LedStyle.DIODE -> R.string.style_diode
        LedStyle.CUTOUT_RING -> R.string.style_ring
        LedStyle.EDGE -> R.string.style_edge
    }
