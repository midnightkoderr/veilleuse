package com.veilleuse.data

import com.veilleuse.core.AppIcon
import com.veilleuse.core.AppRule
import com.veilleuse.core.AppTheme
import com.veilleuse.core.Appearance
import com.veilleuse.core.Blink
import com.veilleuse.core.BlinkPattern
import com.veilleuse.core.EdgeShape
import com.veilleuse.core.KeywordRule
import com.veilleuse.core.KeywordTarget
import com.veilleuse.core.LedSettings
import com.veilleuse.core.LedStyle
import com.veilleuse.core.QueueMode
import com.veilleuse.core.RingShape
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsJsonTest {

    @Test
    fun `every setting survives saving and loading`() {
        val settings = LedSettings(
            enabled = false,
            defaultColor = -5,
            blink = Blink(BlinkPattern.CUSTOM, 200, 2500, listOf(-3, -4)),
            appearance = Appearance(
                LedStyle.EDGE, 7.3f, 0.1f, 0.2f, -3f, 4f, 5f, 6f, EdgeShape.LEFT_CORNER, true, RingShape.PILL, 8f, -9f,
            ),
            queueMode = QueueMode.HIGHEST_PRIORITY,
            brightness = 0.5f,
            timeoutSeconds = 95,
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
            theme = AppTheme.LIGHT,
            icon = AppIcon.CANDLE,
            chargingRing = true,
            transferRing = true,
            gaugePercent = true,
            showWhileUsing = true,
            lightOnMove = true,
            darkIcons = true,
            readMessages = true,
            droplet = true,
            singleTapWakes = true,
            forgetOnUnlock = true,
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

    @Test
    fun `a time limit saved in minutes still works`() {
        fun seconds(json: String) = ledSettingsFromJson(json).timeoutSeconds
        assertEquals(15 * 60, seconds("""{"timeoutMinutes":15}"""))
        assertEquals(0, seconds("""{"timeoutMinutes":0}"""))
        assertEquals(24 * 3600, seconds("""{"timeoutMinutes":999999999}"""))
        assertEquals(20, seconds("""{"timeoutMinutes":15,"timeoutSeconds":20}"""))
        assertEquals(24 * 3600, seconds("""{"timeoutSeconds":999999}"""))
    }

    @Test
    fun `more colors are opaque, limited and optional`() {
        fun colors(json: String) = ledSettingsFromJson("{\"blink\":{\"moreColors\":$json}}").blink.moreColors
        assertEquals(listOf(0xFF00FF00.toInt(), 0xFF0000FF.toInt()), colors("[65280,\"?\",null,255]"))
        assertEquals(Blink.MAX_MORE_COLORS, colors("[1,2,3,4,5,6,7,8]").size)
        assertEquals(emptyList<Int>(), colors("7"))
        assertEquals(emptyList<Int>(), ledSettingsFromJson("{\"blink\":{\"onMs\":500}}").blink.moreColors)
    }

    @Test
    fun `an appearance out of range is limited`() {
        val json = """{"appearance":{"sizeDp":500,"x":-1,"y":2,"ringStrokeDp":0}}"""
        val expected = Appearance(sizeDp = 14f, x = 0f, y = 1f, ringStrokeDp = 1f)
        assertEquals(expected, ledSettingsFromJson(json).appearance)
    }
}
