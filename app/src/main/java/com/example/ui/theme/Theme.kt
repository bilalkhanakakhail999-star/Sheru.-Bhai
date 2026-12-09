package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BhaiDarkColorScheme = darkColorScheme(
    primary = SunsetAmber,
    onPrimary = ObsidianBg,
    primaryContainer = Color(0xFF452400),
    onPrimaryContainer = SunsetGold,
    secondary = ElectricCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = Color(0xFF003640),
    onSecondaryContainer = Color(0xFFB2F5FF),
    tertiary = NeonEmerald,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    error = CrimsonPulse,
    onError = TextPrimary
)

@Composable
fun BhaiCityTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BhaiDarkColorScheme,
        typography = BhaiCityTypography,
        content = content
    )
}
