package com.example.selftimer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = SelfTimerSoftAccent,
    secondary = SelfTimerAccent,
    tertiary = SelfTimerAccent,
    background = SelfTimerPrimary,
    surface = SelfTimerDarkSurface,
    surfaceVariant = SelfTimerSecondary,
    onPrimary = SelfTimerPrimary,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = SelfTimerPrimary,
    secondary = SelfTimerSecondary,
    tertiary = SelfTimerAccent,
    background = SelfTimerLightBackground,
    surface = SelfTimerLightSurface,
    surfaceVariant = SelfTimerLightSurfaceVariant,
    outline = SelfTimerOutline,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = SelfTimerPrimary,
    onSurface = SelfTimerPrimary,
)

@Composable
fun SelfTimerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme: ColorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
