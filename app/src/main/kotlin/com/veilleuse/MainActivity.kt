package com.veilleuse

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.veilleuse.core.AppTheme
import com.veilleuse.core.isDark
import com.veilleuse.ui.VeilleuseTheme
import com.veilleuse.ui.VeilleuseUi

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as VeilleuseApp
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            // Until the settings are loaded, look like the start screen.
            val theme = settings?.theme ?: AppTheme.SYSTEM
            val dark = theme.isDark(isSystemInDarkTheme())
            LaunchedEffect(dark) {
                // The theme can differ from the phone's, so the bar icons must follow the theme.
                val bars = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(bars, bars)
            }
            VeilleuseTheme(theme) { VeilleuseUi(app) }
        }
    }
}
