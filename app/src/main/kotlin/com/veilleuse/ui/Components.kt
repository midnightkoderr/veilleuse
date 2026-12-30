package com.veilleuse.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar(title: String, onBack: (() -> Unit)?) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
                }
            }
        },
    )
}

/** A scrolling screen with a title. It scrolls behind the floating [bar]. */
@Composable
fun Page(
    title: Int,
    onBack: (() -> Unit)?,
    bar: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(topBar = { TopBar(stringResource(title), onBack) }, bottomBar = bar) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(padding),
        ) {
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** A group of settings on a rounded card. */
@Composable
fun Section(title: Int? = null, content: @Composable ColumnScope.() -> Unit) {
    if (title != null) {
        Text(
            stringResource(title),
            modifier = Modifier.padding(start = 28.dp, top = 24.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    } else {
        Spacer(Modifier.height(12.dp))
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(content = content)
    }
}

@Composable
fun Note(text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun BasicRow(
    title: String,
    text: String? = null,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    ListItem(
        modifier = modifier,
        leadingContent = leading,
        supportingContent = text?.let { { Text(it) } },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) { Text(title) }
}

@Composable
fun ActionRow(title: Int, text: String? = null, icon: RowIcon? = null, onClick: () -> Unit) = BasicRow(
    stringResource(title),
    text,
    Modifier.clickable(onClick = onClick),
    leading = icon?.let { { IconTile(it) } },
    // Rows with an icon open another screen.
    trailing = icon?.let {
        {
            Icon(
                painterResource(R.drawable.ic_chevron),
                contentDescription = null,
                Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    },
)

@Composable
fun SwitchRow(
    title: Int,
    checked: Boolean,
    text: Int? = null,
    icon: RowIcon? = null,
    onChange: (Boolean) -> Unit,
) = BasicRow(
    stringResource(title),
    text?.let { stringResource(it) },
    Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
    leading = icon?.let { { IconTile(it) } },
    trailing = { Switch(checked = checked, onCheckedChange = null) },
)

/**
 * [onPreview] follows the finger. [onChange] comes once, after letting go, because saving also makes
 * the notification listener go through all notifications again.
 */
@Composable
fun SliderRow(
    title: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    label: @Composable (Float) -> String,
    onPreview: (Float) -> Unit = {},
    onChange: (Float) -> Unit,
) {
    var shown by remember(value) { mutableFloatStateOf(value) }
    // Not rememberSliderState: it would ignore later changes of the value.
    val state = remember(range) { SliderState(shown, trackRange = range) }
    state.value = shown
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row {
            Text(stringResource(title), Modifier.weight(1f))
            Text(label(shown), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            state = state,
            onValueChange = {
                shown = ((it / step).roundToInt() * step).coerceIn(range)
                onPreview(shown)
            },
            onValueChangeFinished = { onChange(shown) },
        )
    }
}

@Composable
fun <T> Chips(
    options: List<T>,
    selected: T,
    name: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    FlowRow(
        modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (option in options) {
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(name(option)) },
            )
        }
    }
}

@Composable
fun ColorDot(color: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(16.dp)
            .background(Color(color), CircleShape),
    )
}

fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
