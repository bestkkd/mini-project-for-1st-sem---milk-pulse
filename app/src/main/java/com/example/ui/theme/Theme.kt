package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MilkPulseLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = AmberSecondary,
    onSecondary = EmeraldOnPrimary,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = SlateTertiary,
    onTertiary = EmeraldOnPrimary,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = InkOnLight,
    background = CreamBackground,
    onBackground = InkOnLight,
    surface = CreamSurface,
    onSurface = InkOnLight,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = InkMutedOnLight,
    outline = CreamOutline,
    error = RejectRed,
    errorContainer = RejectBgLight
)

private val ColorErrorDark = androidx.compose.ui.graphics.Color(0xFFFF8787)

private val MilkPulseDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = AmberSecondaryDark,
    onSecondary = AmberOnContainer,
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = AmberOnContainerDark,
    tertiary = SlateTertiaryDark,
    onTertiary = ForestDarkBackground,
    tertiaryContainer = SlateContainerDark,
    onTertiaryContainer = CreamOnDark,
    background = ForestDarkBackground,
    onBackground = CreamOnDark,
    surface = ForestDarkSurface,
    onSurface = CreamOnDark,
    surfaceVariant = ForestDarkSurfaceVariant,
    onSurfaceVariant = CreamMutedOnDark,
    outline = ForestDarkOutline,
    error = ColorErrorDark,
    errorContainer = RejectBgDark
)

val MilkPulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MilkPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MilkPulseDarkColorScheme else MilkPulseLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MilkPulseTypography,
        shapes = MilkPulseShapes,
        content = content
    )
}
