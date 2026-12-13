package com.karuhundeveloper.androidvps.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private fun VpsPalette.asColors(base: ColorScheme, dark: Boolean) = base.copy(
    primary = action,
    onPrimary = onAction,
    primaryContainer = raised,
    onPrimaryContainer = text,
    secondary = muted,
    onSecondary = canvas,
    secondaryContainer = raised,
    onSecondaryContainer = text,
    tertiary = success,
    onTertiary = if (dark) canvas else onAction,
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

private val DarkColors = DarkVpsPalette.asColors(darkColorScheme(), dark = true)
private val LightColors = LightVpsPalette.asColors(lightColorScheme(), dark = false)
private val AmoledColors = AmoledVpsPalette.asColors(darkColorScheme(), dark = true)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
internal fun AndroidVpsTheme(preference: AppTheme, dark: Boolean, content: @Composable () -> Unit) {
    val palette = when {
        preference == AppTheme.AMOLED -> AmoledVpsPalette
        dark -> DarkVpsPalette
        else -> LightVpsPalette
    }
    val colors = when {
        preference == AppTheme.AMOLED -> AmoledColors
        dark -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalVpsPalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
