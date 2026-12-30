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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veilleuse.R
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.AppTheme
import com.veilleuse.core.LedSettings

enum class Place { HOME, LOOK, SETTINGS, SETUP, POSITION, APPS, RULES, CONDITIONS, EXTRAS, LOG, DESIGN, BACKUP }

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

    /** The other tabs lie on top of the first one, so that "back" returns there before it closes the app. */
    fun select(tab: Tab) {
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
        if (tab.place != Place.HOME) stack.add(tab.place)
    }

    val context = LocalContext.current
    val setup = rememberSetupStatus()
    val state by app.ledState.state.collectAsStateWithLifecycle()

    fun toggleTest() = when {
        state.testing -> app.stopTest()
        // The accessibility service draws the light. A test needs no notifications.
        !setup.overlay -> open(Place.SETUP)
        else -> {
            app.startTest()
            context.toast(context.getString(R.string.test_started))
        }
    }

    /** Every change of the look shows the real light right away, as if the test had been started. */
    fun editLook(change: (LedSettings) -> LedSettings) {
        app.settings.edit(change)
        if (setup.overlay) app.startTest()
    }

    val bar = @Composable { FloatingBar(place, state.testing, ::select, ::toggleTest) }

    BackHandler(enabled = stack.size > 1, onBack = ::back)
    Surface {
        val settings = loaded ?: return@Surface
        states.SaveableStateProvider(place) {
            when (place) {
                Place.HOME -> HomeScreen(app, settings, ::open, bar)
                Place.SETUP -> SetupScreen(::back)
                Place.SETTINGS -> SettingsScreen(::open, bar)
                Place.LOOK -> LookScreen(
                    settings,
                    ::editLook,
                    onDraft = { app.draftLook.value = it },
                    onPosition = {
                        // That screen shows the light itself.
                        app.stopTest()
                        open(Place.POSITION)
                    },
                    bar,
                )
                // Its background is the black screen of the light, whatever the theme is.
                Place.POSITION -> VeilleuseTheme(AppTheme.BLACK) {
                    Surface { PositionScreen(settings, ::editLook, ::back) }
                }
                Place.APPS -> AppsScreen(app, settings, ::back)
                Place.RULES -> RulesScreen(settings, app.settings::edit, ::back)
                Place.CONDITIONS -> ConditionsScreen(settings, app.settings::edit, ::back)
                Place.EXTRAS -> ExtrasScreen(settings, app.settings::edit, { open(Place.LOG) }, ::back)
                Place.LOG -> LogScreen(app, ::back)
                Place.DESIGN -> DesignScreen(settings, app.settings::edit, ::back)
                Place.BACKUP -> BackupScreen(app, ::back)
            }
        }
    }
}
