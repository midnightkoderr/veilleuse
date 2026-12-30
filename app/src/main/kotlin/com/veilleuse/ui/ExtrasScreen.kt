package com.veilleuse.ui

import androidx.compose.runtime.Composable
import com.veilleuse.R
import com.veilleuse.core.LedSettings

@Composable
fun ExtrasScreen(settings: LedSettings, edit: Edit, onBack: () -> Unit) {
    Page(R.string.extras, onBack) {
        Section(R.string.gauges) {
            SwitchRow(R.string.charging_ring, settings.chargingRing, R.string.charging_ring_text) { on ->
                edit { it.copy(chargingRing = on) }
            }
            SwitchRow(R.string.transfer_ring, settings.transferRing, R.string.transfer_ring_text) { on ->
                edit { it.copy(transferRing = on) }
            }
            if (settings.chargingRing || settings.transferRing) {
                SwitchRow(R.string.gauge_percent, settings.gaugePercent) { on -> edit { it.copy(gaugePercent = on) } }
            }
            Note(R.string.gauges_text)
        }
        Section(R.string.dark_screen) {
            SwitchRow(R.string.dark_icons, settings.darkIcons, R.string.dark_icons_text) { on ->
                edit { it.copy(darkIcons = on) }
            }
            if (settings.darkIcons) {
                SwitchRow(R.string.read_messages, settings.readMessages, R.string.read_messages_text) { on ->
                    edit { it.copy(readMessages = on) }
                }
                if (settings.readMessages) Note(R.string.read_messages_privacy)
            }
        }
        Section(R.string.more_light) {
            SwitchRow(R.string.while_using, settings.showWhileUsing, R.string.while_using_text) { on ->
                edit { it.copy(showWhileUsing = on) }
            }
            SwitchRow(R.string.light_on_move, settings.lightOnMove, R.string.light_on_move_text) { on ->
                edit { it.copy(lightOnMove = on) }
            }
        }
    }
}
