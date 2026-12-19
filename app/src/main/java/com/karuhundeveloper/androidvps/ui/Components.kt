package com.karuhundeveloper.androidvps.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Ink
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Success
import com.karuhundeveloper.androidvps.ui.theme.Surface
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary

@Composable
fun statusLabel(status: SvcStatus): String = when (status) {
    SvcStatus.RUNNING -> stringResource(R.string.ui_running)
    SvcStatus.STARTING -> stringResource(R.string.ui_starting)
    SvcStatus.ERROR -> stringResource(R.string.ui_error)
    SvcStatus.STOPPED -> stringResource(R.string.ui_stopped)
}

@Composable
fun statusColor(status: SvcStatus): Color = when (status) {
    SvcStatus.RUNNING -> Success
    SvcStatus.STARTING -> Accent
    SvcStatus.ERROR -> Danger
    SvcStatus.STOPPED -> TextSecondary.copy(alpha = 0.8f)
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    featured: Boolean = false,
    verticalSpace: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (featured) MaterialTheme.colorScheme.primaryContainer else Surface)
            .border(1.dp, if (featured) Line else Line.copy(alpha = 0.45f), shape)
            .padding(PageSpacing.Card),
        verticalArrangement = Arrangement.spacedBy(verticalSpace),
        content = content,
    )
}

@Composable
fun StatusDot(status: SvcStatus, size: Dp = 8.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(statusColor(status))
    )
}

@Composable
fun StatusPill(status: SvcStatus, label: String = statusLabel(status)) {
    val color = statusColor(status)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusDot(status, 6.dp)
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    BorderedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
        icon = icon ?: Icons.AutoMirrored.Outlined.ArrowForward,
        useGrid = false,
        autoStack = true,
        colors = ButtonDefaults.buttonColors(
            containerColor = Accent,
            contentColor = AccentInk,
            disabledContainerColor = Surface,
            disabledContentColor = TextSecondary,
        ),
    ) {
        Text(text, textAlign = TextAlign.Center)
    }
}

@Composable
fun SectionHeader(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
        )
        if (action != null && onAction != null) {
            ActionButton(action, onClick = onAction)
        }
    }
}

/**
 * A text-first pair: on compact panes or with large type the second item gets
 * its own line instead of squeezing a description or a control.
 */
@Composable
internal fun AdaptivePair(
    modifier: Modifier = Modifier,
    inlineAt: Dp = 300.dp,
    balanced: Boolean = false,
    primary: @Composable () -> Unit,
    secondary: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val scaledBreakpoint = inlineAt * LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (maxWidth >= scaledBreakpoint) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = if (balanced) Alignment.Top else Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { primary() }
                if (balanced) Box(Modifier.weight(1f)) { secondary() } else secondary()
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth()) { primary() }
                Box(Modifier.fillMaxWidth()) { secondary() }
            }
        }
    }
}

private data class ActionCell(val width: Dp, val stacked: Boolean)
private val LocalActionCell = staticCompositionLocalOf<ActionCell?> { null }
internal val LocalToolbarTitle = staticCompositionLocalOf<String?> { null }
private val ActionGap = 8.dp
/** Intrinsic actions by default; explicit balanced pairs or 3 short, equivalent shortcuts only. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionRow(columns: Int = 0, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val gapPx = with(density) { ActionGap.roundToPx() }
        val fontScale = density.fontScale.coerceAtLeast(1f)
        val minPairPx = with(density) { (132.dp * fontScale).roundToPx() }
        val minTriplePx = with(density) { (104.dp * fontScale).roundToPx() }
        val actualColumns = when {
            !constraints.hasBoundedWidth || columns == 0 -> 0
            columns == 3 && constraints.maxWidth >= 3 * minTriplePx + 2 * gapPx -> 3
            constraints.maxWidth >= 2 * minPairPx + gapPx -> 2
            else -> 1
        }
        val cell = if (actualColumns == 0) null else ActionCell(
            width = with(density) {
                ((constraints.maxWidth - gapPx * (actualColumns - 1)) / actualColumns).toDp()
            },
            stacked = actualColumns == 3,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (actualColumns == 0) Int.MAX_VALUE else actualColumns,
            horizontalArrangement = Arrangement.spacedBy(ActionGap),
            verticalArrangement = Arrangement.spacedBy(ActionGap),
        ) {
            val row = this
            val cellHeight = if (cell == null) Modifier else with(row) { Modifier.fillMaxRowHeight() }
            CompositionLocalProvider(LocalActionCell provides cell, LocalActionHeight provides cellHeight) { content() }
        }
    }
}

private val LocalActionHeight = staticCompositionLocalOf<Modifier> { Modifier }

@Composable
private fun actionBorder(enabled: Boolean, color: Color, focused: Boolean): BorderStroke =
    BorderStroke(
        if (focused) 2.dp else 1.dp,
        when {
            !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)
            focused -> MaterialTheme.colorScheme.onSurface
            else -> color
        },
    )

/** Keep the actual target full-size even when the artwork is compact. */
@Composable
internal fun BorderedIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    quiet: Boolean = false,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    OutlinedIconButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        border = actionBorder(enabled, if (quiet) Line.copy(alpha = 0.64f) else Line, focused),
        interactionSource = interactions,
        content = content,
    )
}

@Composable
internal fun BorderedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.medium,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    icon: ImageVector? = null,
    useGrid: Boolean = true,
    autoStack: Boolean = false,
    edge: Color = Line,
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val cell = if (useGrid) LocalActionCell.current else null
    // Shorter cells place the icon on top so a long translation gets the full width.
    val stacked = icon != null && (cell?.stacked == true || autoStack && LocalDensity.current.fontScale >= 1.7f)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.then(if (cell != null) Modifier.width(cell.width).then(LocalActionHeight.current) else Modifier)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
        shape = shape,
        border = actionBorder(enabled, edge, focused),
        interactionSource = interactions,
        colors = colors,
        contentPadding = PaddingValues(horizontal = if (cell?.stacked == true) 8.dp else 12.dp, vertical = 7.dp),
    ) {
        val scope = this
        ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(textAlign = TextAlign.Center)) {
            if (stacked && icon != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    scope.content()
                }
            } else {
                if (icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                scope.content()
            }
        }
    }
}

@Composable
internal fun BorderedChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val cell = LocalActionCell.current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier.then(if (cell != null) Modifier.width(cell.width).then(LocalActionHeight.current) else Modifier)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled, selected = selected,
            borderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedBorderColor = Accent, selectedBorderWidth = 1.dp,
        ),
    )
}

@Composable
internal fun ActionButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    color: Color = Accent,
    onClick: () -> Unit,
) {
    val actionIcon = icon ?: if (color == Danger) Icons.Outlined.DeleteOutline
        else Icons.AutoMirrored.Outlined.ArrowForward
    if (LocalDialogChrome.current) {
        DialogButton(onClick = onClick, enabled = enabled, icon = actionIcon,
            tone = if (color == Danger) DialogTone.DESTRUCTIVE else DialogTone.SECONDARY) { Text(text) }
    } else {
        BorderedButton(onClick = onClick, enabled = enabled, icon = actionIcon, autoStack = true,
            edge = if (color == Danger) Danger else Line,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = color)) { Text(text) }
    }
}

// Keep well below Android's shared Binder transaction limit, including UTF-16 encoding.
private const val MAX_COPY_LOG_CHARS = 200_000

/** Copy from the current in-memory buffer. The user's clipboard does not receive a preview of secrets. */
@Composable
fun CopyLogsButton(
    hasContent: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: () -> String,
) {
    val context = LocalContext.current
    val onCopy = { copyLogToClipboard(context, content()) }
    if (compact) {
        BorderedIconButton(onClick = onCopy, modifier = modifier, enabled = hasContent) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.logs_copy),
                modifier = Modifier.size(16.dp))
        }
    } else {
        BorderedButton(onClick = onCopy, modifier = modifier, enabled = hasContent,
            icon = Icons.Outlined.ContentCopy, useGrid = false) {
            Text(stringResource(R.string.logs_copy), style = MaterialTheme.typography.labelMedium)
        }
    }
}

internal fun copyLogToClipboard(context: Context, raw: String) {
    val feedback = runCatching {
        if (raw.isBlank()) return@runCatching null
        val truncated = raw.length > MAX_COPY_LOG_CHARS
        val tail = if (truncated) raw.takeLast(MAX_COPY_LOG_CHARS) else raw
        val text = if (Character.isLowSurrogate(tail.first())) tail.drop(1) else tail
        val clipboard = checkNotNull(context.getSystemService(ClipboardManager::class.java))
        val clip = ClipData.newPlainText(context.getString(R.string.logs_clipboard_label), text)
        clip.description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
        clipboard.setPrimaryClip(clip)
        when {
            truncated -> R.string.logs_copy_truncated
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> R.string.logs_copied
            else -> null // Android 13+ already shows its own clipboard feedback.
        }
    }.getOrElse { R.string.logs_copy_failed }
    feedback?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
}

@Composable
fun LogText(
    lines: List<String>,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    showCopy: Boolean = true,
) {
    val shown = if (lines.size > maxLines) lines.takeLast(maxLines) else lines
    Column(modifier.fillMaxWidth()) {
        if (showCopy) CopyLogsButton(
            hasContent = lines.any { it.isNotBlank() },
            modifier = Modifier.align(Alignment.End),
            compact = true,
        ) { lines.joinToString("\n") }
        Text(
            text = if (shown.isEmpty()) stringResource(R.string.ui_no_output_yet) else shown.joinToString("\n"),
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = MaterialTheme.typography.labelSmall.fontSize,
            ),
            color = TextSecondary,
            maxLines = maxLines,
        )
    }
}

@Composable
fun KeyCap(text: String, onClick: () -> Unit) {
    BorderedButton(onClick = onClick, useGrid = false, shape = RoundedCornerShape(8.dp)) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}

@Composable
fun Divider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Line.copy(alpha = 0.7f))
    )
}

@Composable
fun EmptyHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
}

@Composable
fun TerminalText(
    text: String,
    fontSize: TextUnit = MaterialTheme.typography.labelSmall.fontSize,
) {
    val foreground = TextPrimary
    val background = Surface
    val styled = remember(text, foreground, background) { ansiAnnotated(text.ifEmpty { " " }, foreground, background) }
    Text(
        text = styled,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontFamily = FontFamily.Monospace,
            fontSize = fontSize,
        ),
        color = TextPrimary,
    )
}

@Composable
fun ScreenTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    maxTitleLines: Int = Int.MAX_VALUE,
    maxSubtitleLines: Int = Int.MAX_VALUE,
) {
    val showTitle = LocalToolbarTitle.current != title
    if (showTitle || subtitle != null) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PageSpacing.HeaderGap)) {
            if (showTitle) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
                    maxLines = maxTitleLines, overflow = TextOverflow.Ellipsis)
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary,
                    maxLines = maxSubtitleLines, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun BackgroundScreen(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Ink)) { content() }
}
