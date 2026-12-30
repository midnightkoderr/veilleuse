package com.veilleuse

import android.app.Application
import com.veilleuse.core.Appearance
import com.veilleuse.core.EventLog
import com.veilleuse.core.LedStateManager
import com.veilleuse.core.testSignal
import com.veilleuse.data.AppColors
import com.veilleuse.data.Backups
import com.veilleuse.data.SettingsRepository
import com.veilleuse.data.applyIcon
import com.veilleuse.data.applyTheme
import com.veilleuse.service.LedNotificationListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Holds what the two system-bound services and the UI share. */
class VeilleuseApp : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var test: Job? = null

    val ledState = LedStateManager()
    val log = EventLog()

    /** The look while a slider is moving, before it is saved. The real light shows it live. */
    val draftLook = MutableStateFlow<Appearance?>(null)

    lateinit var settings: SettingsRepository
        private set
    lateinit var appColors: AppColors
        private set
    lateinit var backups: Backups
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this, scope)
        appColors = AppColors(this, scope)
        backups = Backups(this, settings)
        // Collected here and not in the settings screen, so that a restored backup applies them too.
        val saved = settings.settings.filterNotNull()
        scope.launch { saved.map { it.theme }.distinctUntilChanged().collect { applyTheme(this@VeilleuseApp, it) } }
        scope.launch { saved.map { it.icon }.distinctUntilChanged().collect { applyIcon(this@VeilleuseApp, it) } }
        scope.launch {
            // Give the system time to bind the listener by itself first.
            delay(LISTENER_GRACE_MS)
            LedNotificationListenerService.reconnectIfDropped(this@VeilleuseApp)
        }
    }

    /**
     * Shows the light right away, above the app, and also on the dark screen if the phone gets locked.
     * It follows changes of the settings and goes away by itself.
     */
    fun startTest() {
        test?.cancel()
        test = scope.launch {
            withTimeoutOrNull(TEST_MS) {
                settings.settings.filterNotNull().map(::testSignal).distinctUntilChanged()
                    .collect { ledState.put(it, alert = true) }
            }
            ledState.removeTest()
        }
    }

    fun stopTest() {
        test?.cancel()
        ledState.removeTest()
    }

    private companion object {
        const val TEST_MS = 60_000L
        const val LISTENER_GRACE_MS = 10_000L
    }
}
