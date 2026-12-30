package com.veilleuse.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

data class SetupStatus(
    val notifications: Boolean,
    val overlay: Boolean,
    val battery: Boolean,
    val turnScreenOn: Boolean,
) {
    /** Without these two there is no light at all. The others only make it reliable. */
    val canLight: Boolean get() = notifications && overlay
}

fun setupStatus(context: Context) = SetupStatus(
    notifications = LedNotificationListenerService.hasAccess(context),
    overlay = context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == context.packageName },
    battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
    turnScreenOn = canTurnScreenOn(context),
)

/** Users can only allow this since Android 14; before that, every app may turn the screen on. */
val hasTurnScreenOnSetting: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

// checkSelfPermission() doesn't see what the user chose for this kind of permission.
private fun canTurnScreenOn(context: Context): Boolean = !hasTurnScreenOnSetting ||
    context.getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(OP_TURN_SCREEN_ON, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED

/** The constants for these two are not part of the public API. */
private const val OP_TURN_SCREEN_ON = "android:turn_screen_on"
private const val ACTION_TURN_SCREEN_ON_SETTINGS = "android.settings.TURN_SCREEN_ON_SETTINGS"

/** Phone makers that stop background apps unless the user allows them to start by themselves. */
enum class PhoneMaker { XIAOMI, OPPO, VIVO, SAMSUNG, HUAWEI, OTHER }

fun phoneMaker(name: String = Build.MANUFACTURER): PhoneMaker = when (name.lowercase()) {
    "xiaomi", "redmi", "poco" -> PhoneMaker.XIAOMI
    "oneplus", "oppo", "realme" -> PhoneMaker.OPPO
    "vivo", "iqoo" -> PhoneMaker.VIVO
    "samsung" -> PhoneMaker.SAMSUNG
    "huawei", "honor" -> PhoneMaker.HUAWEI
    else -> PhoneMaker.OTHER
}

/** Each function returns false if this phone has no such screen. */
object SetupScreens {

    fun notificationAccess(context: Context): Boolean {
        val component = ComponentName(context, LedNotificationListenerService::class.java).flattenToString()
        return context.openFirst(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component),
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
        )
    }

    fun accessibility(context: Context) = context.openFirst(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    /** Google Play restricts this request, but the app isn't published there. */
    @SuppressLint("BatteryLife")
    fun batteryExemption(context: Context) = context.openFirst(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(context)),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    )

    fun turnScreenOn(context: Context) = context.openFirst(
        Intent(ACTION_TURN_SCREEN_ON_SETTINGS, packageUri(context)),
        Intent(ACTION_TURN_SCREEN_ON_SETTINGS),
        appInfoIntent(context),
    )

    fun appInfo(context: Context) = context.openFirst(appInfoIntent(context))

    /**
     * These screens are undocumented and move between system versions, so the app info screen,
     * which links to most of them, is always the last resort.
     */
    fun backgroundStart(context: Context, maker: PhoneMaker): Boolean {
        val screens = when (maker) {
            PhoneMaker.XIAOMI -> listOf(
                "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            )
            PhoneMaker.OPPO -> listOf(
                "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
                "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
            )
            PhoneMaker.VIVO -> listOf(
                "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
            )
            PhoneMaker.SAMSUNG -> listOf(
                "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            )
            PhoneMaker.HUAWEI -> listOf(
                "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            )
            PhoneMaker.OTHER -> emptyList()
        }
        val intents = screens.map { (app, screen) -> Intent().setClassName(app, screen) } + appInfoIntent(context)
        return context.openFirst(*intents.toTypedArray())
    }

    private fun appInfoIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))

    private fun packageUri(context: Context) = Uri.fromParts("package", context.packageName, null)

    private fun Context.openFirst(vararg intents: Intent): Boolean = intents.any { intent ->
        try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            // The screen exists, but only the phone maker's own apps may open it.
            false
        }
    }
}
