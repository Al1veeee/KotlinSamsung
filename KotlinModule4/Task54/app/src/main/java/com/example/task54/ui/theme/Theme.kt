package com.example.task54.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = CompassBlue,
    secondary = CompassMist,
    tertiary = CompassAlert,
    background = CompassNight,
    surface = CompassSteel,
    onPrimary = CompassNight,
    onBackground = CompassSilver,
    onSurface = CompassSilver,
    onSurfaceVariant = CompassMist
)

private val LightColorScheme = lightColorScheme(
    primary = CompassBlue,
    secondary = CompassSteel,
    tertiary = CompassAlert,
    background = Color(0xFFF4F8FB),
    surface = Color(0xFFFFFFFF),
    onPrimary = CompassNight,
    onBackground = CompassNight,
    onSurface = CompassNight,
    onSurfaceVariant = Color(0xFF486175)
)

@Composable
fun Task54Theme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
