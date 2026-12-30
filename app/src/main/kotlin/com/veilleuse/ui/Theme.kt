package com.veilleuse.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.veilleuse.core.AppTheme
import com.veilleuse.core.isDark

/** The accents follow the wallpaper in every theme. */
@Composable
fun VeilleuseTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        !theme.isDark(isSystemInDarkTheme()) -> dynamicLightColorScheme(context)
        theme == AppTheme.DARK -> dynamicDarkColorScheme(context)
        else -> dynamicDarkColorScheme(context).copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF101010),
            surfaceContainerHigh = Color(0xFF1A1A1A),
            surfaceContainerHighest = Color(0xFF242424),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
