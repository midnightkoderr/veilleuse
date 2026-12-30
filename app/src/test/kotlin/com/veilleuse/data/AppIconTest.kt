package com.veilleuse.data

import com.veilleuse.core.AppIcon
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class AppIconTest {

    /** Switching to an icon without a launcher entry would crash the app. */
    @Test
    fun `every icon has a launcher entry in the manifest`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val aliases = Regex("""android:name="\.icon\.(\w+)"""").findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(AppIcon.entries.map { it.name }, aliases)
    }
}
