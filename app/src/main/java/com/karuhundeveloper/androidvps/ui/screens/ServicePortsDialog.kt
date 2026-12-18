package com.karuhundeveloper.androidvps.ui.screens

import com.karuhundeveloper.androidvps.ui.BorderedButton
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.AppDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
internal fun ServicePortsScreen(state: ServerState, controller: ServerController) {
    var editingKey by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = ServicePort.entries.firstOrNull { it.name == editingKey }

    val largeText = LocalDensity.current.fontScale >= 1.4f
    LazyVerticalGrid(
        columns = if (largeText) GridCells.Fixed(1) else GridCells.Adaptive(300.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PageSpacing.Content,
        horizontalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ServicePageHeading(ServicesPage.PORTS)
        }
        items(ServicePort.entries, key = { it.name }) { service ->
            Panel {
                Text(service.title, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ui_port_1_s, state.ports.getValue(service).toString()), color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                PortEditButton(
                    onClick = { editingKey = service.name },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                stringResource(R.string.ui_site_ports_live_in_projects),
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    if (editing != null) {
        EditListenerDialog(
            title = editing.title,
            current = state.ports.getValue(editing),
            note = servicePortEditHint(editing),
            onDismiss = { editingKey = null },
            onSave = { controller.changePort(editing, it) },
        )
    }
}

@Composable
internal fun servicePortEditHint(port: ServicePort): String = when (port) {
    ServicePort.MCP -> stringResource(R.string.ui_disable_mcp_in_settings_first)
    ServicePort.MARIADB, ServicePort.POSTGRES -> stringResource(R.string.ui_finish_active_work_stop_the)
    else -> stringResource(R.string.ui_stop_the_affected_service_save)
}

@Composable
internal fun PortEditButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    BorderedButton(
        modifier = modifier.heightIn(min = 48.dp).widthIn(min = 48.dp),
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Accent),
    ) {
        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.ui_edit_port))
    }
}

@Composable
internal fun EditListenerDialog(
    title: String,
    current: Int,
    note: String,
    onDismiss: () -> Unit,
    onSave: suspend (Int) -> String?,
) {
    val scope = rememberCoroutineScope()
    var text by remember(current) { mutableStateOf(current.toString()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val candidate = text.toIntOrNull()
    val outOfRange = text.isNotEmpty() && (candidate == null || candidate !in 1024..65535)
    AppDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.ui_1_s_port, (title).toString())) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(note, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it.filter { digit -> digit in '0'..'9' }.take(5)
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    label = { Text(stringResource(R.string.ui_port)) },
                    isError = outOfRange || error != null,
                    supportingText = {
                        Text(error ?: stringResource(R.string.ui_tcp_port_1024_65535))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !saving,
                )
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            DialogButton(
                enabled = candidate != null && candidate in 1024..65535 && candidate != current && !saving,
                onClick = {
                    val value = candidate ?: return@DialogButton
                    saving = true
                    scope.launch {
                        try {
                            error = onSave(value)
                            if (error == null) onDismiss()
                        } finally {
                            saving = false
                        }
                    }
                },
            ) { Text(stringResource(R.string.ui_save_port)) }
        },
        dismissButton = { DialogButton(tone = DialogTone.SECONDARY, onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.ui_cancel)) } },
    )
}
