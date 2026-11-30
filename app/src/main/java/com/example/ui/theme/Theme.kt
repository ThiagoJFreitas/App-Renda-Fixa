package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EditorialLightColorScheme = lightColorScheme(
    primary = EditorialEmerald,
    onPrimary = EditorialSurface,
    primaryContainer = EditorialEmeraldContainer,
    onPrimaryContainer = EditorialOnEmeraldContainer,
    secondary = EditorialGold,
    onSecondary = EditorialSurface,
    secondaryContainer = EditorialGoldContainer,
    onSecondaryContainer = EditorialOnGoldContainer,
    tertiary = EditorialEmeraldLight,
    onTertiary = EditorialSurface,
    background = EditorialIvoryBg,
    onBackground = EditorialInk,
    surface = EditorialSurface,
    onSurface = EditorialInk,
    surfaceVariant = EditorialSurfaceVariant,
    onSurfaceVariant = EditorialInkMuted,
    surfaceContainerLowest = EditorialSurface,
    surfaceContainerLow = EditorialIvoryBg,
    surfaceContainer = EditorialSurfaceContainer,
    surfaceContainerHigh = EditorialSurfaceVariant,
    outline = EditorialOutline,
    outlineVariant = EditorialOutlineVariant,
    error = EditorialError,
    onError = EditorialSurface,
    errorContainer = EditorialErrorContainer,
    onErrorContainer = EditorialError
)

private val EditorialDarkColorScheme = darkColorScheme(
    primary = GraphiteEmerald,
    onPrimary = GraphiteOnEmerald,
    primaryContainer = GraphiteEmeraldContainer,
    onPrimaryContainer = GraphiteOnEmeraldContainer,
    secondary = GraphiteGold,
    onSecondary = GraphiteOnGold,
    secondaryContainer = GraphiteGoldContainer,
    onSecondaryContainer = GraphiteOnGoldContainer,
    tertiary = EditorialEmeraldLight,
    onTertiary = GraphiteOnEmerald,
    background = GraphiteBg,
    onBackground = GraphiteText,
    surface = GraphiteSurface,
    onSurface = GraphiteText,
    surfaceVariant = GraphiteSurfaceVariant,
    onSurfaceVariant = GraphiteTextMuted,
    surfaceContainerLowest = GraphiteBg,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteSurfaceContainer,
    surfaceContainerHigh = GraphiteSurfaceVariant,
    outline = GraphiteOutline,
    outlineVariant = GraphiteOutlineVariant,
    error = GraphiteError,
    onError = GraphiteBg,
    errorContainer = GraphiteErrorContainer,
    onErrorContainer = GraphiteError
)

val EditorialShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RendaFixaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EditorialDarkColorScheme else EditorialLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = EditorialShapes,
        content = content
    )
}
