package com.veilleuse

import android.app.Application
import com.veilleuse.core.LedSettings
import com.veilleuse.core.LedSignal
import com.veilleuse.core.LedStateManager
import com.veilleuse.core.SignalSource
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Holds what the two system-bound services and the UI share. */
class VeilleuseApp : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var test: Job? = null

    val ledState = LedStateManager()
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

    /** Adds a light that works like a real one, but goes away by itself. */
    fun testLight(settings: LedSettings) {
        test?.cancel()
        val signal = LedSignal(
            key = TEST_KEY,
            packageName = "",
            color = settings.defaultColor,
            blink = settings.blink,
            source = SignalSource.TEST,
            postTime = 0,
        )
        ledState.put(signal, alert = true)
        test = scope.launch {
            delay(TEST_MS)
            ledState.remove(TEST_KEY)
        }
    }

    private companion object {
        const val TEST_KEY = "test"
        const val TEST_MS = 60_000L
        const val LISTENER_GRACE_MS = 10_000L
    }
}
