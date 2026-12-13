package com.karuhundeveloper.androidvps.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal data class VpsPalette(
    val canvas: Color, val panel: Color, val raised: Color, val border: Color,
    val text: Color, val muted: Color, val action: Color, val onAction: Color,
    val success: Color, val danger: Color, val onDanger: Color,
)

internal val DarkVpsPalette = VpsPalette(
    canvas = Color(0xFF0C1320), panel = Color(0xFF131E2E), raised = Color(0xFF1A283B), border = Color(0xFF536882),
    text = Color(0xFFF1F5FC), muted = Color(0xFFB7C8DF), action = Color(0xFF99BEFF), onAction = Color(0xFF081F44),
    success = Color(0xFF83D8AE), danger = Color(0xFFFFADB3), onDanger = Color(0xFF430B16),
)

internal val LightVpsPalette = VpsPalette(
    canvas = Color(0xFFF3F6FB), panel = Color(0xFFFFFFFF), raised = Color(0xFFEAF0F9), border = Color(0xFF8396B0),
    text = Color(0xFF14243A), muted = Color(0xFF485E77), action = Color(0xFF1D4FA7), onAction = Color(0xFFFFFFFF),
    success = Color(0xFF136544), danger = Color(0xFFA1243F), onDanger = Color(0xFFFFFFFF),
)

internal val AmoledVpsPalette = VpsPalette(
    canvas = Color(0xFF000000), panel = Color(0xFF111519), raised = Color(0xFF1B2228), border = Color(0xFF6F858D),
    text = Color(0xFFF0F8FA), muted = Color(0xFFB6CBD1), action = Color(0xFF82E4D1), onAction = Color(0xFF052C26),
    success = Color(0xFF90DFAA), danger = Color(0xFFFFADB3), onDanger = Color(0xFF430B16),
)

internal val LocalVpsPalette = staticCompositionLocalOf { DarkVpsPalette }

val Ink: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.canvas
val Surface: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.panel
val SurfaceRaised: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.raised
val Line: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.border
val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.text
val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.muted
val Accent: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.action
val AccentInk: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.onAction
val Success: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.success
val Danger: Color @Composable @ReadOnlyComposable get() = LocalVpsPalette.current.danger
