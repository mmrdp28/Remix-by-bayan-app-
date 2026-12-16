package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = JadePrimaryDark,
    onPrimary = JadeOnPrimaryDark,
    primaryContainer = JadePrimaryContainerDark,
    onPrimaryContainer = JadeOnPrimaryContainerDark,
    secondary = MoonlightGoldDark,
    onSecondary = MoonlightOnGoldDark,
    secondaryContainer = MoonlightGoldContainerDark,
    onSecondaryContainer = MoonlightOnGoldContainerDark,
    tertiary = SkyTertiaryDark,
    onTertiary = SkyOnTertiaryDark,
    tertiaryContainer = SkyTertiaryContainerDark,
    onTertiaryContainer = SkyOnTertiaryContainerDark,
    background = ForestBackgroundDark,
    onBackground = CreamInkOnBackgroundDark,
    surface = ForestSurfaceDark,
    onSurface = CreamInkOnBackgroundDark,
    surfaceVariant = ForestSurfaceVariantDark,
    onSurfaceVariant = MutedSageOnSurfaceVariantDark,
    outline = ForestOutlineDark,
    outlineVariant = ForestOutlineVariantDark,
    error = SoftCoralErrorDark
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = EmeraldOnPrimaryLight,
    primaryContainer = EmeraldPrimaryContainerLight,
    onPrimaryContainer = EmeraldOnPrimaryContainerLight,
    secondary = GoldSecondaryLight,
    onSecondary = GoldOnSecondaryLight,
    secondaryContainer = GoldSecondaryContainerLight,
    onSecondaryContainer = GoldOnSecondaryContainerLight,
    tertiary = SapphireTertiaryLight,
    onTertiary = SapphireOnTertiaryLight,
    tertiaryContainer = SapphireTertiaryContainerLight,
    onTertiaryContainer = SapphireOnTertiaryContainerLight,
    background = ParchmentBackgroundLight,
    onBackground = InkOnBackgroundLight,
    surface = PaperSurfaceLight,
    onSurface = InkOnBackgroundLight,
    surfaceVariant = SandSurfaceVariantLight,
    onSurfaceVariant = SlateOnSurfaceVariantLight,
    outline = ParchmentOutlineLight,
    outlineVariant = ParchmentOutlineVariantLight,
    error = CrimsonErrorLight
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
