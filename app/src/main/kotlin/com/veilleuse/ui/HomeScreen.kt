package com.veilleuse.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    val context = LocalContext.current
    val state by app.ledState.state.collectAsStateWithLifecycle()
    val setup = rememberSetupStatus()
    val queue = remember(state, settings.queueMode) {
        state.queue(settings.queueMode, hideBattery = false).map { it.color to it.blink }
    }
    val lights = remember(queue, settings.defaultColor, settings.blink) {
        queue.ifEmpty { listOf(settings.defaultColor to settings.blink) }
    }

    fun test() = when {
        !setup.canLight -> onOpen(Place.SETUP)
        !settings.enabled -> context.toast(context.getString(R.string.test_disabled))
        else -> {
            app.testLight(settings)
            context.toast(context.getString(R.string.test_started))
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = ::test,
                icon = { Icon(painterResource(R.drawable.ic_light), contentDescription = null) },
                text = { Text(stringResource(R.string.test)) },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(padding),
        ) {
            PhonePreview(
                settings.appearance,
                lights,
                Modifier
                    .fillMaxWidth()
                    .height(210.dp),
            )
            Header(settings.enabled, queue.size) { on -> app.settings.edit { it.copy(enabled = on) } }
            if (!setup.canLight) {
                Section {
                    ActionRow(
                        R.string.setup_missing,
                        stringResource(R.string.setup_missing_text),
                        RowIcon.WARNING,
                    ) { onOpen(Place.SETUP) }
                }
            }
            Section(R.string.style) {
                StyleCards(settings) { style ->
                    app.settings.edit { it.copy(appearance = it.appearance.copy(style = style)) }
                }
                ActionRow(R.string.look, stringResource(R.string.look_text), RowIcon.LOOK) { onOpen(Place.LOOK) }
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
            Section(R.string.more_settings) {
                @Composable
                fun Link(title: Int, text: Int, icon: RowIcon, place: Place) =
                    ActionRow(title, stringResource(text), icon) { onOpen(place) }

                Link(R.string.apps, R.string.apps_text, RowIcon.APPS, Place.APPS)
                Link(R.string.rules, R.string.rules_text, RowIcon.RULES, Place.RULES)
                Link(R.string.conditions, R.string.conditions_text, RowIcon.CONDITIONS, Place.CONDITIONS)
                Link(R.string.design, R.string.design_text, RowIcon.DESIGN, Place.DESIGN)
                Link(R.string.backup, R.string.backup_text, RowIcon.BACKUP, Place.BACKUP)
                Link(R.string.setup, R.string.setup_text, RowIcon.SETUP, Place.SETUP)
            }
            // Room for the button, so that it never covers the last row.
            Spacer(Modifier.height(96.dp))
        }
    }
}

/** The name of the app, what the light is about to do, and its main switch. */
@Composable
private fun Header(enabled: Boolean, waiting: Int, onChange: (Boolean) -> Unit) {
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
                    else -> pluralStringResource(R.plurals.waiting_lights, waiting, waiting)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}

/** Each style as a small live picture instead of just its name. */
@Composable
private fun StyleCards(settings: LedSettings, onSelect: (LedStyle) -> Unit) {
    val lights = remember(settings.defaultColor, settings.blink) { listOf(settings.defaultColor to settings.blink) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, top = 12.dp, end = 12.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (style in LedStyle.entries) {
            val selected = style == settings.appearance.style
            val colors = MaterialTheme.colorScheme
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.large)
                    .selectable(selected, role = Role.RadioButton) { onSelect(style) }
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LightPreview(
                    settings.appearance.copy(style = style),
                    lights,
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(MaterialTheme.shapes.large)
                        .border(2.dp, if (selected) colors.primary else colors.outlineVariant, MaterialTheme.shapes.large),
                )
                Text(
                    stringResource(style.title),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                )
            }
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
