package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.ui.CopyLogsButton
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary

/** Wrap controls rather than clipping localized labels on a narrow card or at large font sizes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LogCardActions(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

@Composable
internal fun LogOutlineAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun LogCardHeader(
    title: String,
    lines: List<String>,
    toggleLabel: String? = null,
    expanded: Boolean = false,
    showCopy: Boolean = true,
    onToggle: (() -> Unit)? = null,
) {
    val titleContent: @Composable (Modifier) -> Unit = { modifier ->
        Text(title, modifier = modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            color = TextPrimary)
    }
    val actions: @Composable () -> Unit = {
        if (toggleLabel != null && onToggle != null) {
            LogOutlineAction(toggleLabel, if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, onToggle)
        }
        if (showCopy) {
            CopyLogsButton(hasContent = lines.any { it.isNotBlank() }) { lines.joinToString("\n") }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (maxWidth >= (if (toggleLabel == null) 220.dp else 380.dp) * fontScale) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                titleContent(Modifier.weight(1f))
                LogCardActions(content = actions)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                titleContent(Modifier.fillMaxWidth())
                LogCardActions(modifier = Modifier.fillMaxWidth(), content = actions)
            }
        }
    }
}
