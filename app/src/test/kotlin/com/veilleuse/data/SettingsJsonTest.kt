package com.veilleuse.data

import com.veilleuse.core.AppRule
import com.veilleuse.core.Blink
import com.veilleuse.core.BlinkPattern
import com.veilleuse.core.KeywordRule
import com.veilleuse.core.KeywordTarget
import com.veilleuse.core.LedSettings
import com.veilleuse.core.QueueMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsJsonTest {

    @Test
    fun `every setting survives saving and loading`() {
        val settings = LedSettings(
            enabled = false,
            defaultColor = -5,
            blink = Blink(BlinkPattern.CUSTOM, 200, 2500),
            queueMode = QueueMode.HIGHEST_PRIORITY,
            brightness = 0.5f,
            timeoutMinutes = 0,
            ignoreSilent = false,
            respectDnd = false,
            pocketDetection = false,
            bedtimeEnabled = true,
            bedtimeStart = 1,
            bedtimeEnd = 2,
            minBatteryPercent = 3,
            lowBatteryLight = true,
            lowBatteryPercent = 4,
            chargingLight = true,
            appRules = mapOf("a.b" to AppRule(false, -1, Blink(BlinkPattern.HEARTBEAT)), "c" to AppRule()),
            keywordRules = listOf(KeywordRule("Ada \"A\"", KeywordTarget.TITLE, -2, Blink()), KeywordRule("x")),
        )
        assertEquals(settings, ledSettingsFromJson(settings.toJson()))
    }

    @Test
    fun `missing, unknown and broken values fall back to defaults`() {
        assertEquals(LedSettings(), ledSettingsFromJson("{}"))
        assertEquals(LedSettings(), ledSettingsFromJson("not json"))
        assertEquals(LedSettings(), ledSettingsFromJson("""{"queueMode":"NOPE","enabled":"?","blink":7}"""))
    }
}
