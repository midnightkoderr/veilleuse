package com.veilleuse.data

import com.veilleuse.core.AppRule
import com.veilleuse.core.Blink
import com.veilleuse.core.KeywordRule
import com.veilleuse.core.LedSettings
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {

    @Test
    fun `a backup restores the settings and rules`() {
        val settings = LedSettings(
            timeoutMinutes = 15,
            appRules = mapOf("a.b" to AppRule(color = -1)),
            keywordRules = listOf(KeywordRule("Zoë \"Z\"")),
        )
        assertEquals(settings, ledSettingsFromBackup(settings.toBackup()))
    }

    @Test
    fun `broken and foreign files are rejected`() {
        val whole = LedSettings().toBackup()
        val files = listOf(
            "",
            "not json",
            "[]",
            "{}",
            whole.dropLast(5),
            whole.replace("\"veilleuse\"", "\"other\""),
            """{"app":"veilleuse","settings":{}}""",
            """{"app":"veilleuse","formatVersion":1}""",
            """{"app":"veilleuse","formatVersion":1,"settings":7}""",
        )
        for (file in files) assertThrows(file, NotABackupException::class.java) { ledSettingsFromBackup(file) }
    }

    @Test
    fun `a newer format is rejected`() {
        val file = """{"app":"veilleuse","formatVersion":2,"settings":{}}"""
        assertThrows(NewerBackupException::class.java) { ledSettingsFromBackup(file) }
    }

    @Test
    fun `values out of range are limited`() {
        val file = """{"app":"veilleuse","formatVersion":1,"settings":{
            "brightness":9,"timeoutMinutes":-5,"bedtimeStart":-1,"bedtimeEnd":5000,
            "minBatteryPercent":300,"lowBatteryPercent":-3,"defaultColor":255,
            "blink":{"onMs":0,"offMs":9999999}}}"""
        val expected = LedSettings(
            brightness = 1f,
            timeoutMinutes = 0,
            bedtimeStart = 0,
            bedtimeEnd = 1439,
            minBatteryPercent = 100,
            lowBatteryPercent = 0,
            defaultColor = 0xFF0000FF.toInt(),
            blink = Blink(onMs = 50, offMs = 60_000),
        )
        assertEquals(expected, ledSettingsFromBackup(file))
    }

    @Test
    fun `backup names contain the time and are recognised`() {
        val name = backupName(LocalDateTime.of(2026, 3, 4, 5, 6, 7))
        assertEquals("veilleuse-backup-2026-03-04-050607.json", name)
        assertTrue(isBackupName(name))
        assertTrue(isBackupName("veilleuse-backup-2026-03-04-050607 (1).json"))
        assertFalse(isBackupName("other.json"))
    }
}
