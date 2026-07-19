package com.kiment.nightrecorder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB8FF),
    secondary = Color(0xFFC3C6D8),
    tertiary = Color(0xFFE6C9A2),
    surface = Color(0xFF14151F),
    background = Color(0xFF14151F),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3D5BA9),
    secondary = Color(0xFF585E71),
    tertiary = Color(0xFF745B2F),
)

@Composable
fun NightRecorderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
