package com.veilleuse.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.LedSettings
import com.veilleuse.core.LedSignal
import com.veilleuse.core.LogEvent
import com.veilleuse.core.NotificationFacts
import com.veilleuse.core.Transfer
import com.veilleuse.core.isNoise
import com.veilleuse.core.resolveLook
import com.veilleuse.core.shouldLight
import com.veilleuse.core.skipReason
import com.veilleuse.core.transferSign
import com.veilleuse.data.AppColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Turns active notifications into [LedSignal]s. The system binds this service and keeps it alive,
 * so no foreground service (with its permanent notification and Android 14+ type rules) is needed.
 *
 * Titles and texts are read to compare them with the user's rules, and when the user taps an icon on
 * the dark screen to read the message (see [read]). They are never logged or stored. Android 15+ hides
 * texts with one-time codes from listeners like this one, so a keyword rule can't match those.
 */
class LedNotificationListenerService : NotificationListenerService() {

    private val app get() = application as VeilleuseApp
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settingsJob: Job? = null

    override fun onListenerConnected() {
        connected = true
        instance = this
        app.log.add(LogEvent.CONNECTED)
        settingsJob?.cancel()
        // Also runs once right away, which loads the notifications that are already there.
        settingsJob = scope.launch { app.settings.settings.filterNotNull().collect { rebuild() } }
    }

    override fun onListenerDisconnected() {
        disconnect()
        app.log.add(LogEvent.DISCONNECTED)
        // Some systems drop the binding to save power; ask for it back.
        requestRebind(ComponentName(this, LedNotificationListenerService::class.java))
    }

    override fun onDestroy() {
        disconnect()
        scope.cancel()
        super.onDestroy()
    }

    private fun disconnect() {
        connected = false
        instance = null
        settingsJob?.cancel()
        app.ledState.replaceNotifications(emptyList())
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap?) {
        // Calls and alarms open full screen, and would end up underneath the black overlay.
        if (sbn.notification.needsScreen()) app.ledState.yieldScreen()

        val settings = app.settings.settings.value ?: return // rebuild() follows once they are loaded
        val transfer = toTransfer(sbn, settings)
        if (transfer != null) {
            app.ledState.putTransfer(transfer)
            return
        }
        val signal = toSignal(sbn, rankingMap, settings, log = true) { active() }
        if (signal == null) {
            app.ledState.remove(sbn.key)
            return
        }
        val known = app.ledState.state.value.signals.any { it.key == sbn.key }
        val alertsAgain = sbn.notification.flags and Notification.FLAG_ONLY_ALERT_ONCE == 0
        app.ledState.put(signal, alert = !known || alertsAgain)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        app.ledState.remove(sbn.key)
    }

    // Do Not Disturb and channel importance both show up as ranking changes.
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = rebuild()

    override fun onInterruptionFilterChanged(interruptionFilter: Int) = rebuild()

    private fun rebuild() {
        val settings = app.settings.settings.value ?: return
        val active = active()
        val ranking = currentRanking
        app.ledState.replaceNotifications(
            active.mapNotNull { sbn -> toSignal(sbn, ranking, settings) { active } },
            active.mapNotNull { sbn -> toTransfer(sbn, settings) },
        )
    }

    private fun active(): List<StatusBarNotification> = try {
        activeNotifications?.toList().orEmpty()
    } catch (_: RuntimeException) {
        // Thrown when the binding is lost during the call; onListenerDisconnected follows.
        emptyList()
    }

    /** Null unless the notification has a progress bar that is still moving. */
    private fun toTransfer(sbn: StatusBarNotification, settings: LedSettings): Transfer? {
        if (!settings.transferRing || settings.appRules[sbn.packageName]?.enabled == false) return null
        val extras = sbn.notification.extras ?: return null
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX)
        val progress = extras.getInt(Notification.EXTRA_PROGRESS)
        val fraction = when {
            extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE) -> null
            max <= 0 || progress >= max -> return null
            else -> (progress.toFloat() / max).coerceAtLeast(0f)
        }
        return Transfer(
            key = sbn.key,
            packageName = sbn.packageName,
            fraction = fraction,
            color = settings.appRules[sbn.packageName]?.color ?: autoColor(sbn, settings),
            sign = transferSign(
                sbn.packageName,
                extras.text(Notification.EXTRA_TITLE) + "\n" + extras.text(Notification.EXTRA_TEXT),
            ),
            updatedAt = SystemClock.elapsedRealtime(),
        )
    }

    private fun autoColor(sbn: StatusBarNotification, settings: LedSettings): Int =
        app.appColors.iconColor(sbn.packageName) ?: AppColors.vivid(sbn.notification.color) ?: settings.defaultColor

    private fun toSignal(
        sbn: StatusBarNotification,
        rankingMap: RankingMap?,
        settings: LedSettings,
        log: Boolean = false,
        others: () -> List<StatusBarNotification>,
    ): LedSignal? {
        val notification = sbn.notification
        val extras = notification.extras ?: Bundle.EMPTY
        val ranking = Ranking().takeIf { rankingMap?.getRanking(sbn.key, it) == true }
        val facts = NotificationFacts(
            packageName = sbn.packageName,
            ongoing = sbn.isOngoing || notification.flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
            media = notification.category == Notification.CATEGORY_TRANSPORT ||
                extras.containsKey(Notification.EXTRA_MEDIA_SESSION),
            progress = notification.category == Notification.CATEGORY_PROGRESS ||
                extras.getInt(Notification.EXTRA_PROGRESS_MAX) > 0 ||
                extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE),
            redundantSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 &&
                others().any { it.key != sbn.key && it.groupKey == sbn.groupKey },
            importance = ranking?.importance,
            hiddenByDnd = ranking?.matchesInterruptionFilter() == false,
            suspended = ranking?.isSuspended == true,
        )
        if (!shouldLight(facts, settings)) {
            if (log && !facts.isNoise) skipReason(facts, settings)?.let { app.log.add(it, sbn.packageName) }
            return null
        }

        val look = resolveLook(
            packageName = sbn.packageName,
            title = extras.text(Notification.EXTRA_TITLE) + "\n" + extras.text(Notification.EXTRA_CONVERSATION_TITLE),
            text = extras.text(Notification.EXTRA_TEXT) + "\n" + extras.text(Notification.EXTRA_BIG_TEXT),
            settings = settings,
            autoColor = { autoColor(sbn, settings) },
        )
        return LedSignal(sbn.key, sbn.packageName, look.color, look.blink, look.source, sbn.postTime)
    }

    private fun Bundle.text(key: String): String = getCharSequence(key)?.toString().orEmpty()

    private fun Notification.needsScreen(): Boolean =
        fullScreenIntent != null || category == Notification.CATEGORY_CALL || category == Notification.CATEGORY_ALARM

    companion object {
        @Volatile
        private var connected = false

        /** Only while the system has bound the service, so it can't leak. */
        @SuppressLint("StaticFieldLeak")
        private var instance: LedNotificationListenerService? = null

        private fun find(key: String): StatusBarNotification? = instance?.active()?.firstOrNull { it.key == key }

        /** What the notification says right now, or null if it is gone or private. */
        fun read(key: String): Message? = instance?.let { service -> find(key)?.let { readMessage(service, it) } }

        fun icon(key: String): Drawable? = instance?.let { service -> find(key)?.let { statusIcon(service, it) } }

        fun dismiss(key: String) {
            instance?.cancelNotification(key)
        }

        fun hasAccess(context: Context): Boolean =
            context.getSystemService(NotificationManager::class.java)
                .isNotificationListenerAccessGranted(component(context))

        /**
         * HyperOS may leave the listener unbound after an app update and ignore requestRebind.
         * Switching the component off and on makes the system bind it again.
         */
        fun reconnectIfDropped(context: Context) {
            if (connected || !hasAccess(context)) return
            val component = component(context)
            fun setState(state: Int) =
                context.packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            setState(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            // The manifest default is "enabled", and becoming enabled triggers a new binding.
            setState(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }

        private fun component(context: Context) =
            ComponentName(context, LedNotificationListenerService::class.java)
    }
}
