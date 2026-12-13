package com.karuhundeveloper.androidvps.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
    val body: (@Composable () -> Unit)? = if (text == null || bodyScrolls) text else {
        { Box(Modifier.verticalScroll(rememberScrollState())) { text() } }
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
