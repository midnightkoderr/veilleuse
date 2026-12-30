package com.veilleuse.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veilleuse.R
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.LedSettings
import com.veilleuse.service.SetupStatus
import com.veilleuse.service.setupStatus

@Composable
fun HomeScreen(app: VeilleuseApp, settings: LedSettings, onOpen: (Place) -> Unit, bar: @Composable () -> Unit) {
    val context = LocalContext.current
    val state by app.ledState.state.collectAsStateWithLifecycle()
    val setup = rememberSetupStatus()
    val queue = remember(state, settings.queueMode) {
        state.queue(settings.queueMode, hideBattery = false).map { it.color to it.blink }
    }
    val lights = remember(queue, settings.defaultColor, settings.blink) {
        queue.ifEmpty { listOf(settings.defaultColor to settings.blink) }
    }

    Scaffold(bottomBar = bar) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(padding),
        ) {
            PhonePreview(
                settings.appearance,
                lights,
                settings.splitsLight,
                Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            )
            Header(settings.enabled, queue.size, settings.splitsLight) { on ->
                app.settings.edit { it.copy(enabled = on) }
            }
            if (!setup.canLight) {
                Section {
                    ActionRow(
                        R.string.setup_missing,
                        stringResource(R.string.setup_missing_text),
                        RowIcon.WARNING,
                    ) { onOpen(Place.SETUP) }
                }
            }
            Section(R.string.stay_dark) {
                SwitchRow(R.string.pocket_detection, settings.pocketDetection, icon = RowIcon.POCKET) { on ->
                    app.settings.edit { it.copy(pocketDetection = on) }
                }
                SwitchRow(R.string.respect_dnd, settings.respectDnd, icon = RowIcon.DND) { on ->
                    app.settings.edit { it.copy(respectDnd = on) }
                }
                SwitchRow(R.string.bedtime, settings.bedtimeEnabled, icon = RowIcon.BEDTIME) { on ->
                    app.settings.edit { it.copy(bedtimeEnabled = on) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The name of the app, what the light is about to do, and its main switch. */
@Composable
private fun Header(enabled: Boolean, waiting: Int, together: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                when {
                    !enabled -> stringResource(R.string.light_off)
                    waiting == 0 -> stringResource(R.string.no_lights)
                    together -> pluralStringResource(R.plurals.waiting_lights_together, waiting, waiting)
                    else -> pluralStringResource(R.plurals.waiting_lights, waiting, waiting)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = null)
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
