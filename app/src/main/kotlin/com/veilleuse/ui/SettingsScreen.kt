package com.veilleuse.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.veilleuse.R

@Composable
fun SettingsScreen(onOpen: (Place) -> Unit, bar: @Composable () -> Unit) {
    @Composable
    fun Link(title: Int, text: Int, icon: RowIcon, place: Place) =
        ActionRow(title, stringResource(text), icon) { onOpen(place) }

    Page(R.string.settings, onBack = null, bar = bar) {
        Section(R.string.notifications) {
            Link(R.string.apps, R.string.apps_text, RowIcon.APPS, Place.APPS)
            Link(R.string.rules, R.string.rules_text, RowIcon.RULES, Place.RULES)
            Link(R.string.conditions, R.string.conditions_text, RowIcon.CONDITIONS, Place.CONDITIONS)
            Link(R.string.extras, R.string.extras_text, RowIcon.EXTRAS, Place.EXTRAS)
        }
        Section(R.string.app) {
            Link(R.string.design, R.string.design_text, RowIcon.DESIGN, Place.DESIGN)
            Link(R.string.backup, R.string.backup_text, RowIcon.BACKUP, Place.BACKUP)
            Link(R.string.setup, R.string.setup_text, RowIcon.SETUP, Place.SETUP)
        }
    }
}
