package com.veilleuse.overlay

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.WindowManager
import com.veilleuse.core.Action
import com.veilleuse.core.Appearance
import com.veilleuse.core.BatteryStatus
import com.veilleuse.core.Conditions
import com.veilleuse.core.Event
import com.veilleuse.core.EventLog
import com.veilleuse.core.Gauge
import com.veilleuse.core.LedSettings
import com.veilleuse.core.LedSignal
import com.veilleuse.core.LedStateManager
import com.veilleuse.core.LightSession
import com.veilleuse.core.LogEvent
import com.veilleuse.core.Phase
import com.veilleuse.core.batterySignal
import com.veilleuse.core.blockReason
import com.veilleuse.core.gauge
import com.veilleuse.core.logEvent
import com.veilleuse.core.testSignal
import com.veilleuse.service.Message
import com.veilleuse.service.MotionTrigger
import com.veilleuse.service.SensorPocketGuard
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Feeds system events into [LightSession] and carries out its decisions. Everything runs on the
 * main thread.
 *
 * Apps can't draw on a panel that is off, nor reliably above the system's always-on display. So the
 * light needs the screen to be on, covered by a black window at low brightness. On AMOLED the black
 * pixels are off, but the processor and the panel electronics stay awake; that is the battery cost
 * the timeout, pocket detection and battery limit keep in check.
 */
class LedOverlayController(
    private val service: AccessibilityService,
    private val ledState: LedStateManager,
    private val settingsFlow: StateFlow<LedSettings?>,
    private val draftLook: StateFlow<Appearance?>,
    private val messages: Messages,
    private val log: EventLog,
) {
    private val power = service.getSystemService(PowerManager::class.java)
    private val windows = service.getSystemService(WindowManager::class.java)
    private val audio = service.getSystemService(AudioManager::class.java)
    private val notifications = service.getSystemService(NotificationManager::class.java)

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val session = LightSession()
    private val guard = SensorPocketGuard(
        service,
        onCovered = { dispatch(Event.COVERED) },
        onUncovered = {
            holdCpu()
            dispatch(Event.UNCOVERED)
        },
    )

    private val motion = MotionTrigger(service, ::onMoved)
    private var lastGlance = -GLANCE_GAP_MS

    private var window: DarkScreen? = null
    private val view: LedView? get() = window?.light

    /** Replying needs the screen, so the light makes room like for a call. */
    private val screenMessages = object : Messages by messages {
        override fun reply(message: Message) {
            dispatch(Event.YIELD)
            messages.reply(message)
        }
    }

    /** The light above a screen in use: for trying it out, or all the time if the user wants that. */
    private var liveView: LedView? = null
    private var battery = BatteryStatus()

    /** Keeps the CPU running between "screen off" and the first frame. Always has a timeout. */
    private val cpuLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Veilleuse:start")
        .apply { setReferenceCounted(false) }

    // The second way to wake the screen, next to FLAG_TURN_SCREEN_ON. Since Android 14 it only works
    // if the user has allowed "Turn screen on"; declaring the permission is not enough.
    @Suppress("DEPRECATION")
    private val screenLock = power.newWakeLock(
        PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
        "Veilleuse:wake",
    ).apply { setReferenceCounted(false) }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    removeLive()
                    dispatch(Event.SCREEN_OFF)
                }
                Intent.ACTION_SCREEN_ON -> {
                    setTurnScreenOn(false)
                    dispatch(Event.SCREEN_ON)
                    updateLive()
                }
                Intent.ACTION_USER_PRESENT -> {
                    dispatch(Event.UNLOCKED)
                    if (settingsFlow.value?.forgetOnUnlock == true) ledState.markSeen()
                    updateLive()
                }
                Intent.ACTION_BATTERY_CHANGED -> onBatteryChanged(intent)
            }
        }
    }

    // The black window would cover the incoming call screen, so make room at once.
    private val callListener = AudioManager.OnModeChangedListener {
        if (inCall(it)) dispatch(Event.YIELD)
        updateLive()
    }

    private val probeDone = Runnable {
        when {
            power.isInteractive -> dispatch(Event.SCREEN_ON)
            guard.coveredNow -> {
                dispatch(Event.COVERED)
                guard.waitForUncover()
            }
            else -> dispatch(Event.PROBE_CLEAR)
        }
    }
    private val timedOut = Runnable { dispatch(Event.TIMED_OUT) }
    private val wake = Runnable { wakeScreen() }
    private val checkAwake = Runnable {
        if (!power.isInteractive) {
            Log.w(TAG, "The system did not let the light turn the screen on")
            dispatch(Event.WAKE_FAILED)
        }
    }
    private val lateRemoval = Runnable { removeWindow() }

    /** Notices the start of bedtime while lit. The light doesn't come back by itself afterwards. */
    private val recheck = object : Runnable {
        override fun run() {
            conditionsChanged()
            view?.gauge = gauge()
            window?.shift(SystemClock.elapsedRealtime())
            if (session.phase == Phase.LIT) main.postDelayed(this, RECHECK_MS)
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        service.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        audio.addOnModeChangedListener(service.mainExecutor, callListener)
        scope.launch { ledState.yields.collect { dispatch(Event.YIELD) } }
        scope.launch {
            var lastAlert = ledState.state.value.alertId
            combine(ledState.state, settingsFlow.filterNotNull(), ::Pair).collect { (state, settings) ->
                ledState.setBattery(batterySignal(battery, settings))
                val alerted = state.alertId != lastAlert
                if (alerted) {
                    lastAlert = state.alertId
                    dispatch(Event.NEW_SIGNAL)
                }
                conditionsChanged()
                view?.setAppearance(settings.appearance)
                view?.split = settings.splitsLight
                view?.setQueue(queue(settings))
                view?.gauge = gauge()
                window?.setSignals(iconSignals(settings))
                if (alerted && settings.droplet) newest(settings)?.let { view?.drip(it.color) }
            }
        }
        scope.launch {
            combine(ledState.state, settingsFlow, draftLook) { _, _, _ -> }.collect { updateLive() }
        }
    }

    fun stop() {
        scope.cancel()
        main.removeCallbacksAndMessages(null)
        guard.stop()
        motion.cancel()
        audio.removeOnModeChangedListener(callListener)
        service.unregisterReceiver(receiver)
        removeWindow()
        removeLive()
        if (screenLock.isHeld) screenLock.release()
        if (cpuLock.isHeld) cpuLock.release()
    }

    private fun conditionsChanged() =
        dispatch(if (inCall(audio.mode)) Event.YIELD else Event.CONDITIONS_CHANGED)

    private fun dispatch(event: Event) {
        val now = SystemClock.elapsedRealtime()
        val before = session.phase
        val allowed = allowed(log = event == Event.SCREEN_OFF || event == Event.NEW_SIGNAL)
        val action = session.on(event, allowed, !power.isInteractive, now)
        logChange(event, before)
        when (action) {
            Action.NONE -> Unit
            Action.PROBE -> probe()
            Action.SHOW -> show()
            Action.REWAKE -> wakeScreen()
            Action.HIDE -> hide(lock = false)
            Action.HIDE_AND_LOCK -> hide(lock = true)
            Action.STOP_WATCHING -> {
                main.removeCallbacks(probeDone)
                guard.stop()
            }
        }
        main.removeCallbacks(timedOut)
        val timeoutMinutes = settingsFlow.value?.timeoutMinutes ?: 0
        if (session.phase == Phase.LIT && timeoutMinutes > 0) {
            main.postDelayed(timedOut, session.remainingMs(timeoutMinutes * 60_000L, now))
        }
        if (session.resting && settingsFlow.value?.lightOnMove == true) motion.arm() else motion.cancel()
    }

    private fun onMoved() {
        val now = SystemClock.elapsedRealtime()
        // On a walk, the phone moves all the time.
        if (now - lastGlance < GLANCE_GAP_MS || !allowed()) {
            if (session.resting) motion.arm()
            return
        }
        lastGlance = now
        holdCpu()
        dispatch(Event.MOVED)
    }

    private fun logChange(event: Event, before: Phase) {
        if (session.phase == before) return
        when {
            session.phase == Phase.LIT -> log.add(LogEvent.LIT)
            session.phase == Phase.COVERED -> log.add(LogEvent.COVERED)
            event == Event.MOVED -> log.add(LogEvent.MOVED)
            before != Phase.LIT -> Unit
            event == Event.TIMED_OUT -> log.add(LogEvent.TIME_LIMIT)
            event == Event.WAKE_FAILED -> log.add(LogEvent.WAKE_FAILED)
            else -> log.add(LogEvent.ENDED)
        }
    }

    private fun allowed(log: Boolean = false): Boolean {
        val settings = settingsFlow.value ?: return false
        val clock = Calendar.getInstance()
        val conditions = Conditions(
            // Something without a known end isn't worth a screen that stays on.
            hasSignals = queue(settings).isNotEmpty() || gauge()?.fraction != null,
            battery = battery,
            minuteOfDay = clock.get(Calendar.HOUR_OF_DAY) * 60 + clock.get(Calendar.MINUTE),
            inCall = inCall(audio.mode),
        )
        val reason = blockReason(settings, conditions)
        if (log) reason?.logEvent?.let { this.log.add(it) }
        return reason == null
    }

    private fun newest(settings: LedSettings) = queue(settings).maxByOrNull { it.postTime }

    /** The listener already drops notifications hidden by DND; the battery light has to follow too. */
    private fun queue(settings: LedSettings): List<LedSignal> {
        val dnd = notifications.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        return ledState.state.value.queue(settings.queueMode, hideBattery = settings.respectDnd && dnd)
    }

    private fun iconSignals(settings: LedSettings): List<LedSignal> =
        if (settings.darkIcons) queue(settings) else emptyList()

    private fun gauge(): Gauge? = settingsFlow.value?.let {
        gauge(ledState.state.value.transfers, battery, it, SystemClock.elapsedRealtime())
    }

    private fun inCall(mode: Int) = mode == AudioManager.MODE_RINGTONE ||
        mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION

    /**
     * Waits before waking the screen: the system finishes its own screen-off transition, and the
     * sensors can tell whether the phone is in a pocket.
     */
    private fun probe() {
        holdCpu()
        if (settingsFlow.value?.pocketDetection == true) guard.start()
        main.removeCallbacks(probeDone)
        main.postDelayed(probeDone, PROBE_MS)
    }

    private fun show() {
        val settings = settingsFlow.value ?: return
        main.removeCallbacks(lateRemoval)
        removeWindow()
        removeLive()
        if (settings.pocketDetection) guard.start()

        val newView = LedView(service) { dispatch(Event.DOUBLE_TAP) }
        newView.setAppearance(settings.appearance)
        newView.split = settings.splitsLight
        newView.setQueue(queue(settings))
        newView.gauge = gauge()
        newView.singleTap = settings.singleTapWakes
        // On the first frame that can be seen, not on the ones while the screen is still off.
        if (settings.droplet) {
            newest(settings)?.let { main.postDelayed({ newView.drip(it.color) }, FIRST_DRAW_TIMEOUT_MS) }
        }
        // Wake the panel only after the black window has been drawn. Otherwise the lock screen
        // flashes first, most visibly on HyperOS. The second call is for systems that don't draw
        // windows while the screen is off.
        newView.onFirstDraw = {
            main.removeCallbacks(wake)
            main.postDelayed(wake, FRAME_MS)
        }
        main.postDelayed(wake, FIRST_DRAW_TIMEOUT_MS)
        val newWindow = DarkScreen(service, newView, screenMessages)
        newWindow.readable = settings.readMessages
        newWindow.setSignals(iconSignals(settings))
        newWindow.shift(SystemClock.elapsedRealtime())
        try {
            windows.addView(newWindow, layoutParams(settings))
            window = newWindow
        } catch (e: WindowManager.BadTokenException) {
            // The service was switched off a moment ago; stop() follows.
            Log.w(TAG, "Could not add the overlay", e)
            dispatch(Event.WAKE_FAILED)
            return
        }
        main.postDelayed(checkAwake, FIRST_DRAW_TIMEOUT_MS + WAKE_CHECK_MS)
        main.postDelayed(recheck, RECHECK_MS)
    }

    private fun wakeScreen() {
        if (session.phase != Phase.LIT || power.isInteractive) return
        setTurnScreenOn(true)
        screenLock.acquire(SCREEN_LOCK_MS)
    }

    /**
     * With this flag the window manager itself wakes the screen, for which it needs no permission.
     * It does so on every layout while the screen is off, so the flag must be gone before the screen
     * is switched off again.
     */
    @Suppress("DEPRECATION") // Deprecated for activities; other windows have no replacement.
    private fun setTurnScreenOn(on: Boolean) {
        val current = window ?: return
        val params = current.layoutParams as WindowManager.LayoutParams
        val flag = WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        if (!on && params.flags and flag == 0) return
        params.flags = if (on) params.flags or flag else params.flags and flag.inv()
        windows.updateViewLayout(current, params)
    }

    private fun hide(lock: Boolean) {
        listOf(wake, checkAwake, recheck).forEach(main::removeCallbacks)
        if (session.phase == Phase.COVERED) guard.waitForUncover() else guard.stop()
        if (screenLock.isHeld) screenLock.release()
        setTurnScreenOn(false)
        // Without the lock action, the lock screen would stay visible until the normal timeout.
        if (lock && service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)) {
            // Remove the window once the panel is off, so that the lock screen doesn't flash.
            main.postDelayed(lateRemoval, LATE_REMOVAL_MS)
        } else {
            removeWindow()
        }
    }

    private fun removeWindow() {
        window?.let { windows.removeViewImmediate(it) }
        window = null
    }

    /** Shows, updates or removes the light above the screen in use. */
    private fun updateLive() {
        val settings = settingsFlow.value ?: return
        val draft = draftLook.value
        val trying = ledState.state.value.testing || draft != null
        val wanted = trying || settings.showWhileUsing && allowed()
        if (!wanted || view != null || !power.isInteractive) {
            removeLive()
            return
        }
        val live = liveView ?: addLive() ?: return
        live.setAppearance(draft ?: settings.appearance)
        live.steady = draft != null
        live.split = !trying && settings.splitsLight
        live.setQueue(if (trying) listOf(testSignal(settings)) else queue(settings))
        live.gauge = if (trying) null else gauge()
    }

    private fun addLive(): LedView? {
        val live = LedView(service, live = true) {}
        // Touches go through to the app below, so that the settings stay usable.
        val params = overlayParams(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT)
        return try {
            windows.addView(live, params)
            liveView = live
            live
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "Could not add the live light", e)
            null
        }
    }

    private fun removeLive() {
        liveView?.let { windows.removeViewImmediate(it) }
        liveView = null
    }

    private fun layoutParams(settings: LedSettings) =
        overlayParams(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON, PixelFormat.OPAQUE).apply {
            screenBrightness = settings.brightness
            preferredDisplayModeId = slowestModeId()
        }

    private fun overlayParams(flags: Int, format: Int) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Not focusable: keys, and with them the power button, keep working as usual.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            flags or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        format,
    ).apply {
        title = "Veilleuse"
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        fitInsetsTypes = 0 // also cover the status and navigation bars
        windowAnimations = 0
    }

    /** A lower refresh rate saves power. Below about 30 Hz, fading would look choppy. */
    private fun slowestModeId(): Int {
        val display = service.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            ?: return 0
        val current = display.mode
        return display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .filter { it.refreshRate > 29f }
            .minByOrNull { it.refreshRate }
            ?.modeId ?: 0
    }

    private fun onBatteryChanged(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        val status = BatteryStatus(
            percent = level * 100 / scale,
            plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
        )
        if (status == battery) return
        val pluggedIn = status.plugged && !battery.plugged
        battery = status
        settingsFlow.value?.let { ledState.setBattery(batterySignal(status, it)) }
        if (pluggedIn && settingsFlow.value?.chargingRing == true) dispatch(Event.NEW_SIGNAL)
        conditionsChanged()
        view?.gauge = gauge()
        updateLive()
    }

    private fun holdCpu() = cpuLock.acquire(CPU_LOCK_MS)

    private companion object {
        const val TAG = "Veilleuse"
        const val PROBE_MS = 700L
        
        /** Two frames at 60 Hz, so that the drawn buffer has reached the panel. */
        const val FRAME_MS = 34L
        const val FIRST_DRAW_TIMEOUT_MS = 500L
        const val WAKE_CHECK_MS = 1500L
        const val SCREEN_LOCK_MS = 1000L
        const val LATE_REMOVAL_MS = 500L
        const val RECHECK_MS = 60_000L
        const val GLANCE_GAP_MS = 5 * 60_000L

        /** Covers probing, the first frame and the check that the screen really woke. */
        const val CPU_LOCK_MS = 4_000L
    }
}
