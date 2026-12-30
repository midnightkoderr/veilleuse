package com.veilleuse.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.veilleuse.core.AppTheme
import com.veilleuse.core.isDark

private val DarkColors = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF00252B),
    primaryContainer = Color(0xFF004F5A),
    onPrimaryContainer = Color(0xFFB8F5FF),
    secondary = Color(0xFF8FD3DE),
    onSecondary = Color(0xFF00363D),
    secondaryContainer = Color(0xFF07414A),
    onSecondaryContainer = Color(0xFFB8F5FF),
    background = Color(0xFF111317),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF111317),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF2A2D33),
    onSurfaceVariant = Color(0xFFA9ABB6),
    surfaceContainerLowest = Color(0xFF0B0D10),
    surfaceContainerLow = Color(0xFF171A1F),
    surfaceContainer = Color(0xFF1C1F25),
    surfaceContainerHigh = Color(0xFF252930),
    surfaceContainerHighest = Color(0xFF30343C),
    outline = Color(0xFF70737E),
    outlineVariant = Color(0xFF2E3138),
)

private val BlackColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0D0D0F),
    surfaceContainer = Color(0xFF141416),
    surfaceContainerHigh = Color(0xFF1E1E21),
    surfaceContainerHighest = Color(0xFF2A2A2E),
    outlineVariant = Color(0xFF252528),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF00798A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB4EFF9),
    onPrimaryContainer = Color(0xFF00363F),
    secondary = Color(0xFF3F6870),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEEF4),
    onSecondaryContainer = Color(0xFF0B3A42),
    background = Color(0xFFF2F3F7),
    onBackground = Color(0xFF15151A),
    surface = Color(0xFFF2F3F7),
    onSurface = Color(0xFF15151A),
    surfaceVariant = Color(0xFFE4E7EE),
    onSurfaceVariant = Color(0xFF5A5C68),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFECEEF3),
    surfaceContainerHighest = Color(0xFFE1E4EB),
    outline = Color(0xFF7A7D88),
    outlineVariant = Color(0xFFDDE0E7),
)

@Composable
fun VeilleuseTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val colors = when {
        !theme.isDark(isSystemInDarkTheme()) -> LightColors
        theme == AppTheme.DARK -> DarkColors
        else -> BlackColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
