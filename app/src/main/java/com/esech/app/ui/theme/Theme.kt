package com.esech.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EsechDarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = ObsidianVoid,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberOnContainer,
    secondary = AmberWarm,
    onSecondary = ObsidianVoid,
    secondaryContainer = ObsidianCard,
    onSecondaryContainer = StudioIvory,
    tertiary = CinemaTerracotta,
    onTertiary = StudioIvory,
    background = ObsidianVoid,
    onBackground = StudioIvory,
    surface = ObsidianSurface,
    onSurface = StudioIvory,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = StudioMist,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianElevated,
    surfaceContainerHigh = ObsidianCard,
    surfaceContainerHighest = ObsidianSubtle,
    outline = ObsidianOutline,
    outlineVariant = ObsidianSubtle,
    error = CinemaCoral,
    onError = StudioIvory,
)

private val EsechShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun EsechTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = EsechDarkColorScheme,
        typography = EsechTypography,
        shapes = EsechShapes,
        content = content,
    )
}
