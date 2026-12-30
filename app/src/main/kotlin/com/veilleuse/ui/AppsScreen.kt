package com.veilleuse.ui

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.AppRule
import com.veilleuse.core.LedSettings
import com.veilleuse.data.InstalledApp
import com.veilleuse.data.installedApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppsScreen(app: VeilleuseApp, settings: LedSettings, onBack: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var onlyChanged by rememberSaveable { mutableStateOf(false) }
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InstalledApp?>(null) }
    val apps by produceState<List<InstalledApp>?>(null) {
        val notifying = app.ledState.state.value.signals.map { it.packageName }.filter { it.isNotEmpty() }
        value = installedApps(app, settings.appRules.keys + notifying)
    }

    fun change(packageName: String, transform: (AppRule) -> AppRule) = app.settings.edit { old ->
        val rule = transform(old.appRules[packageName] ?: AppRule())
        // A rule that changes nothing is no rule.
        old.copy(appRules = if (rule == AppRule()) old.appRules - packageName else old.appRules + (packageName to rule))
    }

    Scaffold(topBar = { TopBar(stringResource(R.string.apps), onBack) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.search_apps)) },
                singleLine = true,
            )
            FlowRow(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = onlyChanged,
                    onClick = { onlyChanged = !onlyChanged },
                    label = { Text(stringResource(R.string.only_changed)) },
                )
                FilterChip(
                    selected = showSystem,
                    onClick = { showSystem = !showSystem },
                    label = { Text(stringResource(R.string.show_system)) },
                )
            }
            val all = apps
            if (all == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Column
            }
            val query = search.trim()
            val shown = all.filter { item ->
                val changed = item.packageName in settings.appRules
                val found = item.label.contains(query, ignoreCase = true) ||
                    item.packageName.contains(query, ignoreCase = true)
                (item.hasLauncherIcon || showSystem || changed) &&
                    (!onlyChanged || changed) && found
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.packageName }) { item ->
                    AppRow(
                        item,
                        settings.appRules[item.packageName] ?: AppRule(),
                        onEnabled = { on -> change(item.packageName) { it.copy(enabled = on) } },
                        onClick = { editing = item },
                    )
                }
                if (shown.isEmpty()) item { Note(R.string.no_apps) }
            }
        }
    }

    editing?.let { item ->
        val rule = settings.appRules[item.packageName] ?: AppRule()
        val iconColor by produceState<Int?>(null, item) {
            value = withContext(Dispatchers.IO) { app.appColors.iconColor(item.packageName) }
        }
        LookDialog(
            title = item.label,
            look = settings.appearance,
            startColor = rule.color,
            startBlink = rule.blink,
            autoColor = iconColor ?: settings.defaultColor,
            defaultBlink = settings.blink,
            onSave = { color, blink ->
                change(item.packageName) { it.copy(color = color, blink = blink) }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun AppRow(item: InstalledApp, rule: AppRule, onEnabled: (Boolean) -> Unit, onClick: () -> Unit) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, item.packageName) {
        value = withContext(Dispatchers.IO) { loadIcon(context, item.packageName) }
    }
    BasicRow(
        item.label,
        if (rule.color != null || rule.blink != null) stringResource(R.string.has_own_look) else null,
        Modifier.clickable(onClick = onClick),
        leading = {
            Box(Modifier.size(40.dp)) {
                icon?.let { Image(it, contentDescription = null, Modifier.fillMaxSize()) }
            }
        },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                rule.color?.let { ColorDot(it, Modifier.padding(end = 12.dp)) }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = onEnabled,
                    modifier = Modifier.semantics { contentDescription = item.label },
                )
            }
        },
    )
}

private fun loadIcon(context: Context, packageName: String): ImageBitmap? {
    val icon = try {
        context.packageManager.getApplicationIcon(packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        return null
    }
    val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
    icon.setBounds(0, 0, ICON_PX, ICON_PX)
    icon.draw(Canvas(bitmap))
    return bitmap.asImageBitmap()
}

private const val ICON_PX = 120
