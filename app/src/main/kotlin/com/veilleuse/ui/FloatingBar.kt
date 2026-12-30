package com.veilleuse.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.veilleuse.R

/** The screens that the floating panel switches between. */
enum class Tab(val place: Place, val title: Int, val icon: Int) {
    HOME(Place.HOME, R.string.tab_home, R.drawable.ic_light),
    STYLE(Place.LOOK, R.string.style, R.drawable.ic_brush),
    SETTINGS(Place.SETTINGS, R.string.settings, R.drawable.ic_sliders),
}

/** The tabs on a panel that floats above the page, with a separate round button for the test light. */
@Composable
fun FloatingBar(current: Place, testing: Boolean, onSelect: (Tab) -> Unit, onTest: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = colors.surfaceContainerHigh,
            border = BorderStroke(1.dp, colors.outlineVariant),
            shadowElevation = 8.dp,
        ) {
            Row(
                Modifier
                    .padding(6.dp)
                    .selectableGroup(),
            ) {
                for (tab in Tab.entries) TabButton(tab, tab.place == current) { onSelect(tab) }
            }
        }
        FloatingActionButton(
            onClick = onTest,
            shape = CircleShape,
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
        ) {
            Icon(
                painterResource(if (testing) R.drawable.ic_stop else R.drawable.ic_play),
                contentDescription = stringResource(if (testing) R.string.stop_test else R.string.test),
            )
        }
    }
}

/** Only the selected tab shows its name, so that the panel fits on narrow screens. */
@Composable
private fun TabButton(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .height(48.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(tab.icon),
            contentDescription = if (selected) null else stringResource(tab.title),
            tint = content,
        )
        if (selected) {
            Text(stringResource(tab.title), color = content, maxLines = 1, style = MaterialTheme.typography.labelLarge)
        }
    }
}
