package com.veilleuse.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import com.veilleuse.core.AppIcon
import com.veilleuse.core.AppTheme
import com.veilleuse.core.LedSettings

@Composable
fun DesignScreen(settings: LedSettings, edit: Edit, onBack: () -> Unit) {
    Page(R.string.design, onBack) {
        Section(R.string.theme) {
            Chips(AppTheme.entries, settings.theme, { stringResource(it.title) }) { theme ->
                edit { it.copy(theme = theme) }
            }
            Note(R.string.theme_text)
        }
        Section(R.string.app_icon) {
            FlowRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 3,
            ) {
                for (icon in AppIcon.entries) {
                    IconChoice(icon, icon == settings.icon) { edit { it.copy(icon = icon) } }
                }
            }
            Note(R.string.app_icon_text)
        }
    }
}

@Composable
private fun IconChoice(icon: AppIcon, selected: Boolean, onSelect: () -> Unit) {
    Column(
        Modifier
            .width(96.dp)
            .clip(MaterialTheme.shapes.large)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val ring = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
        Box(
            Modifier
                .border(3.dp, ring, CircleShape)
                .padding(6.dp)
                .size(60.dp)
                .clip(CircleShape)
                .background(colorResource(icon.background)),
            contentAlignment = Alignment.Center,
        ) {
            // Launchers show only the middle 72 of the 108 units, so the drawing is 1.5 times as big.
            Image(painterResource(icon.foreground), contentDescription = null, Modifier.requiredSize(90.dp))
        }
        Text(
            stringResource(icon.title),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val AppTheme.title: Int
    get() = when (this) {
        AppTheme.BLACK -> R.string.theme_black
        AppTheme.DARK -> R.string.theme_dark
        AppTheme.LIGHT -> R.string.theme_light
        AppTheme.SYSTEM -> R.string.theme_system
    }

private val AppIcon.title: Int
    get() = when (this) {
        AppIcon.GLOW -> R.string.icon_glow
        AppIcon.MOON -> R.string.icon_moon
        AppIcon.RING -> R.string.icon_ring
        AppIcon.FLAME -> R.string.icon_flame
        AppIcon.PHONE -> R.string.icon_phone
        AppIcon.DIODE -> R.string.icon_diode
    }

private val AppIcon.foreground: Int
    get() = when (this) {
        AppIcon.GLOW -> R.drawable.ic_launcher_foreground
        AppIcon.MOON -> R.drawable.ic_launcher_moon
        AppIcon.RING -> R.drawable.ic_launcher_ring
        AppIcon.FLAME -> R.drawable.ic_launcher_flame
        AppIcon.PHONE -> R.drawable.ic_launcher_phone
        AppIcon.DIODE -> R.drawable.ic_launcher_diode
    }

private val AppIcon.background: Int
    get() = when (this) {
        AppIcon.GLOW -> android.R.color.black
        AppIcon.MOON -> R.color.icon_moon
        AppIcon.RING -> R.color.icon_ring
        AppIcon.FLAME -> R.color.icon_flame
        AppIcon.PHONE -> R.color.icon_phone
        AppIcon.DIODE -> R.color.icon_diode
    }
