package com.karuhundeveloper.androidvps.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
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
            .border(1.dp, if (featured) Line else Line.copy(alpha = 0.50f), shape)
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
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Accent,
            contentColor = AccentInk,
            disabledContainerColor = Surface,
            disabledContentColor = TextSecondary,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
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
            TextButton(onClick = onAction) {
                Text(action, style = MaterialTheme.typography.labelLarge, color = Accent)
            }
        }
    }
}

/** Keep actions visible on small screens and at large system font sizes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionRow(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

@Composable
internal fun ActionButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    color: Color = Accent,
    onClick: () -> Unit,
) {
    val label: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text)
    }
    if (LocalDialogChrome.current) {
        DialogButton(onClick = onClick, enabled = enabled,
            tone = if (color == Danger) DialogTone.DESTRUCTIVE else DialogTone.SECONDARY, content = label)
    } else {
        TextButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = color),
            content = label,
        )
    }
}

// Keep well below Android's shared Binder transaction limit, including UTF-16 encoding.
private const val MAX_COPY_LOG_CHARS = 200_000

/** Copy from the current in-memory buffer. The user's clipboard does not receive a preview of secrets. */
@Composable
fun CopyLogsButton(
    hasContent: Boolean,
    modifier: Modifier = Modifier,
    content: () -> String,
) {
    val context = LocalContext.current
    val onCopy = { copyLogToClipboard(context, content()) }
    val label: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.logs_copy), style = MaterialTheme.typography.labelMedium)
    }
    if (LocalDialogChrome.current) {
        DialogButton(onClick = onCopy, modifier = modifier, enabled = hasContent,
            tone = DialogTone.SECONDARY, content = label)
    } else {
        TextButton(onClick = onCopy, modifier = modifier, enabled = hasContent, content = label)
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
) {
    val shown = if (lines.size > maxLines) lines.takeLast(maxLines) else lines
    Column(modifier.fillMaxWidth()) {
        CopyLogsButton(
            hasContent = lines.any { it.isNotBlank() },
            modifier = Modifier.align(Alignment.End),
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
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, Line, RoundedCornerShape(8.dp)),
    ) {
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
    Column(modifier.fillMaxWidth()) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall,
            maxLines = maxTitleLines, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Spacer(Modifier.height(PageSpacing.HeaderGap))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary,
                maxLines = maxSubtitleLines, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun BackgroundScreen(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Ink)) { content() }
}
