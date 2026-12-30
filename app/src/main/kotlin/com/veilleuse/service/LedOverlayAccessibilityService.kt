package com.veilleuse.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.veilleuse.VeilleuseApp
import com.veilleuse.overlay.LedOverlayController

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
        controller = LedOverlayController(this, app.ledState, app.settings.settings, app.draftLook)
            .also { it.start() }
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
