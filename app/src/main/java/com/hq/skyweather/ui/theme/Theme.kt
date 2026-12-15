package com.hq.skyweather.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

private fun skyColorScheme(palette: SkyPalette) = if (palette.isDark) {
    darkColorScheme(
        primary = palette.accent,
        onPrimary = Color(0xFF0B1322),
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.ink,
        secondary = Color(0xFF9AB6D6),
        onSecondary = Color(0xFF0B1322),
        secondaryContainer = palette.chip,
        onSecondaryContainer = palette.ink,
        tertiary = WarmOrange,
        onTertiary = Color(0xFF0B1322),
        background = palette.pageBackground,
        onBackground = palette.ink,
        surface = palette.card,
        onSurface = palette.ink,
        surfaceVariant = palette.cardInset,
        onSurfaceVariant = palette.muted,
        outline = Color(0xFF44536B),
        outlineVariant = palette.divider,
        error = AqiMedium,
        onError = Color.White,
    )
} else {
    lightColorScheme(
        primary = palette.accent,
        onPrimary = Color.White,
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.ink,
        secondary = Color(0xFF4F6E9B),
        onSecondary = Color.White,
        secondaryContainer = palette.chip,
        onSecondaryContainer = palette.ink,
        tertiary = WarmOrange,
        onTertiary = Color.White,
        background = palette.pageBackground,
        onBackground = palette.ink,
        surface = palette.card,
        onSurface = palette.ink,
        surfaceVariant = palette.cardInset,
        onSurfaceVariant = palette.inkSoft,
        outline = Color(0xFFB9C4D4),
        outlineVariant = palette.divider,
        error = AqiMedium,
        onError = Color.White,
    )
}

@Composable
fun SkyWeatherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkSkyPalette else LightSkyPalette
    val colorScheme = remember(darkTheme) { skyColorScheme(palette) }
    CompositionLocalProvider(LocalSkyPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SkyTypography,
            content = content,
        )
    }
}