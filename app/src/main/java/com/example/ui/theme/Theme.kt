package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AirXrDarkColorScheme = darkColorScheme(
    primary = AirCyan,
    onPrimary = VoidBlack,
    primaryContainer = AirCyanDim,
    onPrimaryContainer = AirCyan,
    secondary = AuroraViolet,
    onSecondary = IceWhite,
    secondaryContainer = AuroraVioletDim,
    onSecondaryContainer = IceWhite,
    tertiary = SunriseGold,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = IceWhite,
    surface = DeepObsidian,
    onSurface = IceWhite,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = MistGrey,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = DeepObsidian,
    surfaceContainer = GlassSurface,
    surfaceContainerHigh = GlassSurfaceHigh,
    outline = GlassBorder,
    outlineVariant = GlassBorder.copy(alpha = 0.55f),
    error = CoralAlert,
    onError = VoidBlack,
    errorContainer = CoralDim,
    onErrorContainer = CoralAlert,
)

private val AirXrShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AirXrTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AirXrDarkColorScheme,
        typography = AirXrTypography,
        shapes = AirXrShapes,
        content = content,
    )
}
