package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
internal fun ServicePortsDialog(state: ServerState, onDismiss: () -> Unit, onEdit: (ServicePort) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_service_ports)) },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(stringResource(R.string.ui_configured_tcp_listeners_databases_remain), color = TextSecondary)
                ServicePort.entries.forEach { service ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(service.title, style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.ui_port_1_s, (state.ports.getValue(service)).toString()), color = TextSecondary)
                        }
                        ActionButton(stringResource(R.string.ui_edit_port), Icons.Outlined.Edit) { onEdit(service) }
                    }
                }
                Text(
                    stringResource(R.string.ui_site_ports_live_in_projects),
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_close)) } },
    )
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
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.ui_1_s_port, (title).toString())) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(note, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it.filter { digit -> digit in '0'..'9' }.take(5)
                        error = null
                    },
                    label = { Text(stringResource(R.string.ui_tcp_port_1024_65535)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !saving,
                )
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = candidate != null && candidate in 1024..65535 && candidate != current && !saving,
                onClick = {
                    val value = candidate ?: return@TextButton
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
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.ui_cancel)) } },
    )
}
