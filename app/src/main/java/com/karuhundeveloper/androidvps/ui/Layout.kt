package com.karuhundeveloper.androidvps.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Shared screen rhythm. Insets from the system and navbar belong to PageScaffold. */
internal object PageSpacing {
    val Gutter = 20.dp
    val Top = 24.dp
    val Bottom = 24.dp
    val Gap = 12.dp
    val Card = 16.dp
    val HeaderGap = 4.dp
    val ToolbarHeight = 56.dp
    val Content = PaddingValues(start = Gutter, end = Gutter, top = Top, bottom = Bottom)
}

@Composable
internal fun PageHeading(title: Int, subtitle: Int, modifier: Modifier = Modifier) {
    ScreenTitle(stringResource(title), stringResource(subtitle), modifier)
}

internal enum class DialogTone { SECONDARY, PRIMARY, DESTRUCTIVE }

internal val LocalDialogChrome = staticCompositionLocalOf { false }

/** Visible borders, a 48dp target, and wrapping labels in Material3's dialog action layout. */
@Composable
internal fun DialogButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: DialogTone = DialogTone.PRIMARY,
    icon: ImageVector = when (tone) {
        DialogTone.PRIMARY -> Icons.Outlined.Check
        DialogTone.SECONDARY -> Icons.Outlined.Close
        DialogTone.DESTRUCTIVE -> Icons.Outlined.DeleteOutline
    },
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val normalEdge = when (tone) {
        DialogTone.PRIMARY -> colors.primary
        DialogTone.SECONDARY -> colors.outline
        DialogTone.DESTRUCTIVE -> colors.error
    }
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val edge = when {
        !enabled -> colors.onSurface.copy(alpha = 0.42f)
        focused -> colors.onSurface
        else -> normalEdge
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.sizeIn(minWidth = 64.dp, minHeight = 48.dp),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (focused) 2.dp else 1.dp, edge),
        interactionSource = interactions,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (tone == DialogTone.SECONDARY) Color.Transparent else normalEdge.copy(alpha = 0.07f),
            disabledContainerColor = Color.Transparent,
            contentColor = if (tone == DialogTone.SECONDARY) colors.onSurface else normalEdge,
            disabledContentColor = colors.onSurface.copy(alpha = 0.55f),
        ),
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.Center)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            content()
        }
    }
}

/** A single Material dialog frame; long forms can keep their own scrolling body. */
@Composable
internal fun AppDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    bodyScrolls: Boolean = false,
) {
    val body: (@Composable () -> Unit)? = if (text == null) null else {
        {
            CompositionLocalProvider(LocalDialogChrome provides true) {
                if (bodyScrolls) text()
                else Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { text() }
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        title = title,
        text = body,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
    )
}
