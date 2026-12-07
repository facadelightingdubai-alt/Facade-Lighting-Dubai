package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val SquareCutDarkColorScheme = darkColorScheme(
    primary = SignalAmber,
    onPrimary = ObsidianBg,
    primaryContainer = SignalAmberContainer,
    onPrimaryContainer = SignalAmberOnContainer,
    secondary = ElectricCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = ElectricCyanOnContainer,
    tertiary = EmeraldSuccess,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = TextPrimary,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = GraphiteSurface,
    onSurface = TextPrimary,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteElevated,
    surfaceContainerHigh = GraphiteCard,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder.copy(alpha = 0.6f),
    error = CrimsonError,
    onError = TextPrimary,
    errorContainer = CrimsonContainer,
    onErrorContainer = TextPrimary
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun SquareCutTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SquareCutDarkColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
