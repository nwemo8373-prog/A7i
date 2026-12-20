package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NegmDarkColorScheme = darkColorScheme(
    primary = NegmSapphire,
    onPrimary = NegmTextPrimary,
    primaryContainer = NegmDeepAccent,
    onPrimaryContainer = NegmIceBlue,
    secondary = NegmCyan,
    onSecondary = NegmVoid,
    secondaryContainer = NegmSurfaceElevated,
    onSecondaryContainer = NegmIceBlue,
    tertiary = NegmEmerald,
    onTertiary = NegmVoid,
    background = NegmVoid,
    onBackground = NegmTextPrimary,
    surface = NegmObsidian,
    onSurface = NegmTextPrimary,
    surfaceVariant = NegmSurfaceCard,
    onSurfaceVariant = NegmTextSecondary,
    surfaceContainerLowest = NegmVoid,
    surfaceContainerLow = NegmObsidian,
    surfaceContainer = NegmNavy,
    surfaceContainerHigh = NegmSurfaceCard,
    surfaceContainerHighest = NegmSurfaceElevated,
    outline = NegmBorderSubtle,
    outlineVariant = NegmBorderSubtle.copy(alpha = 0.6f),
    error = NegmCrimson,
    onError = NegmTextPrimary,
)

private val NegmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NegmAITheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NegmDarkColorScheme,
        typography = NegmTypography,
        shapes = NegmShapes,
        content = content,
    )
}
