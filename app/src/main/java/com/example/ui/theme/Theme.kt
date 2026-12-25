package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ApexDarkColorScheme = darkColorScheme(
    primary = CyanAccent,
    onPrimary = DawnSkyTop,
    secondary = SolarAmber,
    onSecondary = DawnSkyTop,
    tertiary = EmeraldSafe,
    error = CoralHazard,
    onError = DawnSkyTop,
    background = DawnSkyTop,
    onBackground = StarlightText,
    surface = DawnSurface,
    onSurface = StarlightText,
    surfaceVariant = DawnSurfaceElevated,
    onSurfaceVariant = MutedSlateText,
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ApexDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
