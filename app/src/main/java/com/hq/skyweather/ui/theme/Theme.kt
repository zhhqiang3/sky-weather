package com.hq.skyweather.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SkyColorScheme = lightColorScheme(
    primary = SkyBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE9FB),
    onPrimaryContainer = Color(0xFF0E2B52),
    secondary = Color(0xFF4F6E9B),
    onSecondary = Color.White,
    secondaryContainer = ChipBackground,
    onSecondaryContainer = Navy,
    tertiary = WarmOrange,
    onTertiary = Color.White,
    background = PageBackground,
    onBackground = Navy,
    surface = CardWhite,
    onSurface = Navy,
    surfaceVariant = Color(0xFFEEF2F8),
    onSurfaceVariant = NavySoft,
    outline = Color(0xFFB9C4D4),
    outlineVariant = Divider,
    error = AqiMedium,
    onError = Color.White,
)

@Composable
fun SkyWeatherTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SkyColorScheme,
        typography = SkyTypography,
        content = content,
    )
}