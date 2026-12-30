package com.veilleuse.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.drawable.Drawable
import android.view.accessibility.AccessibilityEvent
import com.veilleuse.ReplyActivity
import com.veilleuse.VeilleuseApp
import com.veilleuse.core.LedSignal
import com.veilleuse.overlay.LedOverlayController
import com.veilleuse.overlay.Messages

/**
 * Only a host for the overlay window. An accessibility overlay may cover the lock screen and is not
 * a background activity start, which HyperOS, ColorOS and others block. The service subscribes to
 * no events and can't read the screen (see res/xml/accessibility_service.xml).
 */
class LedOverlayAccessibilityService : AccessibilityService() {

    private var controller: LedOverlayController? = null

    override fun onServiceConnected() {
        controller?.stop()
        val app = application as VeilleuseApp
        controller = LedOverlayController(this, app.ledState, app.settings.settings, app.draftLook, messages, app.log)
            .also { it.start() }
    }

    private val messages = object : Messages {
        override fun icon(signal: LedSignal): Drawable? = LedNotificationListenerService.icon(signal.key)
        override fun read(signal: LedSignal): Message? = LedNotificationListenerService.read(signal.key)
        override fun reply(message: Message) = ReplyActivity.open(this@LedOverlayAccessibilityService, message)

        override fun markAsRead(message: Message) {
            // Not every app offers it. Removing the notification at least ends the light.
            if (!message.markAsRead(this@LedOverlayAccessibilityService)) {
                LedNotificationListenerService.dismiss(message.key)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun release() {
        controller?.stop()
        controller = null
    }
}
