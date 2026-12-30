package com.veilleuse.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.AppTheme

enum class Place { HOME, SETUP, LOOK, POSITION, APPS, RULES, CONDITIONS, DESIGN, BACKUP }

private val StackSaver = listSaver<SnapshotStateList<Place>, String>(
    save = { stack -> stack.map { it.name } },
    restore = { names -> names.map(Place::valueOf).toMutableStateList() },
)

@Composable
fun VeilleuseUi(app: VeilleuseApp) {
    val stack = rememberSaveable(saver = StackSaver) { mutableStateListOf(Place.HOME) }
    val states = rememberSaveableStateHolder()
    val loaded by app.settings.settings.collectAsStateWithLifecycle()
    val place = stack.last()

    fun open(next: Place) {
        // A second tap can arrive before the first one has changed the screen.
        if (stack.last() == place) stack.add(next)
    }

    fun back() {
        if (stack.size > 1 && stack.last() == place) {
            stack.removeAt(stack.lastIndex)
            states.removeState(place)
        }
    }

    BackHandler(enabled = stack.size > 1, onBack = ::back)
    Surface {
        val settings = loaded ?: return@Surface
        states.SaveableStateProvider(place) {
            when (place) {
                Place.HOME -> HomeScreen(app, settings, ::open)
                Place.SETUP -> SetupScreen(::back)
                Place.LOOK -> LookScreen(settings, app.settings::edit, { open(Place.POSITION) }, ::back)
                // Its background is the black screen of the light, whatever the theme is.
                Place.POSITION -> VeilleuseTheme(AppTheme.BLACK) {
                    Surface { PositionScreen(settings, app.settings::edit, ::back) }
                }
                Place.APPS -> AppsScreen(app, settings, ::back)
                Place.RULES -> RulesScreen(settings, app.settings::edit, ::back)
                Place.CONDITIONS -> ConditionsScreen(settings, app.settings::edit, ::back)
                Place.DESIGN -> DesignScreen(settings, app.settings::edit, ::back)
                Place.BACKUP -> BackupScreen(app, ::back)
            }
        }
    }
}
