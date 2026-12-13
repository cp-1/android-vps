package com.karuhundeveloper.androidvps.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private fun VpsPalette.asColors(base: ColorScheme) = base.copy(
    primary = action,
    onPrimary = onAction,
    primaryContainer = raised,
    onPrimaryContainer = text,
    secondary = muted,
    onSecondary = canvas,
    secondaryContainer = raised,
    onSecondaryContainer = text,
    tertiary = success,
    onTertiary = if (this == DarkVpsPalette) canvas else onAction,
    background = canvas,
    onBackground = text,
    surface = panel,
    onSurface = text,
    surfaceVariant = raised,
    onSurfaceVariant = muted,
    surfaceTint = action,
    surfaceContainerLowest = canvas,
    surfaceContainerLow = panel,
    surfaceContainer = panel,
    surfaceContainerHigh = raised,
    surfaceContainerHighest = raised,
    outline = border,
    outlineVariant = border,
    error = danger,
    onError = onDanger,
)

private val DarkColors = DarkVpsPalette.asColors(darkColorScheme())
private val LightColors = LightVpsPalette.asColors(lightColorScheme())

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun AndroidVpsTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalVpsPalette provides if (dark) DarkVpsPalette else LightVpsPalette) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
