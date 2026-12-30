package com.veilleuse.ui

import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.veilleuse.R
import com.veilleuse.service.PhoneMaker
import com.veilleuse.service.SetupScreens
import com.veilleuse.service.hasTurnScreenOnSetting
import com.veilleuse.service.phoneMaker

@Composable
fun SetupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val status = rememberSetupStatus()
    val maker = remember { phoneMaker() }
    val noScreen = stringResource(R.string.no_such_screen)
    fun check(opened: Boolean) {
        if (!opened) context.toast(noScreen)
    }

    Page(R.string.setup, onBack) {
        Section(R.string.setup_required) {
            Step(R.string.step_notifications, R.string.step_notifications_text, status.notifications) {
                check(SetupScreens.notificationAccess(context))
            }
            Step(R.string.step_overlay, R.string.step_overlay_text, status.overlay) {
                check(SetupScreens.accessibility(context))
            }
        }
        if (!status.canLight) {
            Section(R.string.restricted) {
                Note(R.string.restricted_text)
                ActionRow(R.string.open_app_info) { check(SetupScreens.appInfo(context)) }
            }
        }
        Section(R.string.setup_reliable) {
            if (hasTurnScreenOnSetting) {
                Step(R.string.step_wake, R.string.step_wake_text, status.turnScreenOn) {
                    check(SetupScreens.turnScreenOn(context))
                }
            }
            Step(R.string.step_battery, R.string.step_battery_text, status.battery) {
                check(SetupScreens.batteryExemption(context))
            }
            if (maker != PhoneMaker.OTHER) {
                ActionRow(R.string.step_background, stringResource(maker.instructions)) {
                    check(SetupScreens.backgroundStart(context, maker))
                }
                Note(R.string.step_background_note)
            }
        }
    }
}

@Composable
private fun Step(title: Int, text: Int, done: Boolean, onClick: () -> Unit) = BasicRow(
    stringResource(title),
    stringResource(text),
    Modifier.clickable(onClick = onClick),
    trailing = {
        Text(
            stringResource(if (done) R.string.step_done else R.string.step_open),
            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
    },
)

private val PhoneMaker.instructions: Int
    get() = when (this) {
        PhoneMaker.XIAOMI -> R.string.maker_xiaomi
        PhoneMaker.OPPO -> R.string.maker_oppo
        PhoneMaker.VIVO -> R.string.maker_vivo
        PhoneMaker.SAMSUNG -> R.string.maker_samsung
        PhoneMaker.HUAWEI, PhoneMaker.OTHER -> R.string.maker_huawei
    }
