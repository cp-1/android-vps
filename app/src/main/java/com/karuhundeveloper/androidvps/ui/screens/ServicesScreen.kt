package com.karuhundeveloper.androidvps.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.RuntimeKind
import com.karuhundeveloper.androidvps.core.RuntimeUi
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.Divider
import com.karuhundeveloper.androidvps.ui.EmptyHint
import com.karuhundeveloper.androidvps.ui.LogText
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.StatusDot
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.statusColor
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Surface
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun ServicesScreen(state: ServerState, controller: ServerController, allowBack: Boolean = true) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var phpExtensionsOpen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = allowBack && phpExtensionsOpen) { phpExtensionsOpen = false }
    if (phpExtensionsOpen) {
        PhpExtensionsScreen(controller, onBack = { phpExtensionsOpen = false })
        return
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            ScreenTitle(stringResource(R.string.ui_services), stringResource(R.string.ui_supervised_processes_runtimes_databases_and))
            Spacer(Modifier.height(14.dp))
            SegmentedRow(listOf(stringResource(R.string.ui_processes), stringResource(R.string.ui_runtimes), stringResource(R.string.ui_databases), stringResource(R.string.ui_schedules)), mode) { mode = it }
        }
        when (mode) {
            0 -> ServicesList(state, controller)
            1 -> RuntimesList(controller, onPhpExtensions = { phpExtensionsOpen = true })
            2 -> DatabasesList(state, controller)
            else -> SchedulesSection(state, controller)
        }
    }
}

@Composable
private fun SegmentedRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Surface)
            .border(1.dp, Line, RoundedCornerShape(10.dp))
            .padding(4.dp),
    ) {
        labels.forEachIndexed { index, label ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (index == selected) Accent else Color.Transparent)
                    .selectable(selected = index == selected, role = Role.Tab) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (index == selected) AccentInk else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ServicesList(state: ServerState, controller: ServerController) {
    var expanded by remember { mutableStateOf<String?>(null) }
    var showPorts by remember { mutableStateOf(false) }
    var editPort by remember { mutableStateOf<ServicePort?>(null) }
    var projectId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Panel {
                Text(stringResource(R.string.ui_service_ports), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(stringResource(R.string.ui_change_local_listeners_without_reinstalling), color = TextSecondary)
                TextButton(onClick = { showPorts = true }) { Text(stringResource(R.string.ui_manage_ports)) }
            }
        }
        if (state.services.isEmpty()) {
            item { Panel { EmptyHint(stringResource(R.string.ui_no_services_installed_install_the)) } }
        }
        items(state.services, key = { it.id }) { service ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(service.status, 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(service.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(service.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    StatusPill(service.status)
                }

                if (service.message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        service.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (service.status == SvcStatus.ERROR) Danger else TextSecondary,
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        statusText(service.status),
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor(service.status),
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        expanded = if (expanded == service.id) null else service.id
                    }) {
                        Text(
                            if (expanded == service.id) stringResource(R.string.ui_hide_logs) else stringResource(R.string.ui_logs),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    if (service.status == SvcStatus.RUNNING || service.status == SvcStatus.STARTING) {
                        FilledIconButton(
                            onClick = { controller.stopService(service.id) },
                            modifier = Modifier.size(48.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = SurfaceRaised,
                                contentColor = Danger,
                            ),
                        ) {
                            Icon(
                                Icons.Outlined.Stop,
                                contentDescription = stringResource(R.string.ui_stop_1_s, (service.label).toString()),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        FilledIconButton(
                            onClick = { controller.startService(service.id) },
                            modifier = Modifier.size(48.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Accent,
                                contentColor = AccentInk,
                            ),
                        ) {
                            Icon(
                                Icons.Outlined.PlayArrow,
                                contentDescription = stringResource(R.string.ui_start_1_s, (service.label).toString()),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                val managedPort = when (service.id) {
                    "nginx", "caddy" -> ServicePort.WEB
                    "node" -> ServicePort.NODE
                    "mariadb" -> ServicePort.MARIADB
                    "postgres" -> ServicePort.POSTGRES
                    "ssh" -> ServicePort.SSH
                    else -> null
                }
                if (managedPort != null || (service.port != null && service.id.startsWith("project:"))) {
                    TextButton(onClick = {
                        if (managedPort != null) editPort = managedPort
                        else projectId = service.id.removePrefix("project:")
                    }) { Text(stringResource(R.string.ui_edit_port)) }
                }
                if (expanded == service.id) {
                    Spacer(Modifier.height(8.dp))
                    Divider()
                    Spacer(Modifier.height(8.dp))
                    val problem = service.logs.lastOrNull {
                        it.contains("[ERROR]", ignoreCase = true) ||
                            it.contains("address already in use", ignoreCase = true) ||
                            it.contains("[emerg]", ignoreCase = true)
                    }
                    if (service.status == SvcStatus.ERROR && problem != null) {
                        Text(problem, style = MaterialTheme.typography.bodySmall, color = Danger)
                    }
                    LogText(service.logs, maxLines = 16)
                }
            }
        }
    }
    if (showPorts) {
        ServicePortsDialog(state, onDismiss = { showPorts = false }, onEdit = {
            showPorts = false
            editPort = it
        })
    }
    editPort?.let { port ->
        EditListenerDialog(
            title = port.title,
            current = state.ports.getValue(port),
            note = when (port) {
                ServicePort.MCP -> stringResource(R.string.ui_disable_mcp_in_settings_first)
                ServicePort.MARIADB, ServicePort.POSTGRES ->
                    stringResource(R.string.ui_finish_active_work_stop_the)
                else -> stringResource(R.string.ui_stop_the_affected_service_save)
            },
            onDismiss = { editPort = null },
            onSave = { controller.changePort(port, it) },
        )
    }
    projectId?.let { id ->
        controller.projects.find(id)?.let { project ->
            EditListenerDialog(
                title = project.name,
                current = project.port,
                note = stringResource(R.string.ui_the_new_port_is_also),
                onDismiss = { projectId = null },
                onSave = { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    controller.projects.changePort(id, it)
                } },
            )
        }
    }
}

@Composable
private fun RuntimesList(controller: ServerController, onPhpExtensions: () -> Unit) {
    val runtimes by controller.runtimes.state.collectAsStateWithLifecycle()
    val busy by controller.runtimes.busy.collectAsStateWithLifecycle()
    val log by controller.runtimes.log.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // Jump to the operation log as soon as an install starts, then keep it in view.
    LaunchedEffect(busy, log.size) {
        if (busy != null && log.isNotEmpty()) {
            delay(120)
            runCatching { listState.animateScrollToItem(RuntimeKind.entries.size) }
        }
    }

    if (!controller.rootfs.installed) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Panel { EmptyHint(stringResource(R.string.ui_install_debian_from_home_before_cdca7b2)) }
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(RuntimeKind.entries, key = { it.name }) { kind ->
            RuntimeCard(
                kind = kind,
                entries = runtimes.filter { it.kind == kind },
                busyId = busy,
                controller = controller,
                onPhpExtensions = onPhpExtensions,
            )
        }
        if (log.isNotEmpty()) {
            item {
                Panel {
                    Text(
                        if (busy != null) stringResource(R.string.ui_working) else stringResource(R.string.ui_last_operation),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    if (busy != null) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = Accent,
                            trackColor = TextSecondary.copy(alpha = 0.15f),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LogText(log, maxLines = 14)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuntimeCard(
    kind: RuntimeKind,
    entries: List<RuntimeUi>,
    busyId: String?,
    controller: ServerController,
    onPhpExtensions: () -> Unit,
) {
    val busy = busyId != null
    val default = controller.runtimes.defaultVersion(kind)
    val available = controller.runtimes.availableVersions(kind)
        .filter { version -> entries.none { it.version == version } }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(kind.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            if (default != null) {
                Text(
                    stringResource(R.string.ui_default_1_s, (default).toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = Accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Accent.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            } else if (entries.isEmpty()) {
                Text(stringResource(R.string.ui_not_installed), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }

        if (entries.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(description(kind), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }

        entries.forEachIndexed { index, entry ->
            if (index > 0) Divider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(entry.label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text(
                        entry.detail,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = TextSecondary,
                        maxLines = 1,
                    )
                }
                if (supportsDefault(kind)) {
                    if (entry.version == default) {
                        Text(stringResource(R.string.ui_default), style = MaterialTheme.typography.labelSmall, color = Accent)
                    } else {
                        TextButton(
                            onClick = { controller.runtimes.setDefault(kind, entry.version) },
                            enabled = !busy,
                        ) {
                            Text(stringResource(R.string.ui_set_default), style = MaterialTheme.typography.labelSmall, color = Accent)
                        }
                    }
                }
                TextButton(
                    onClick = { controller.runtimes.uninstall(kind, entry.version) },
                    enabled = !busy,
                ) {
                    Text(stringResource(R.string.ui_remove), style = MaterialTheme.typography.labelSmall, color = Danger)
                }
            }
        }

        if (kind == RuntimeKind.PHP && entries.isNotEmpty()) {
            TextButton(onClick = onPhpExtensions) { Text(stringResource(R.string.ui_php_extensions), color = Accent) }
        }

        if (available.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                available.forEach { version ->
                    val id = "${kind.key}:$version"
                    val installing = busyId == id
                    OutlinedButton(
                        onClick = { controller.runtimes.install(kind, version) },
                        enabled = !busy,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            when {
                                installing -> stringResource(R.string.runtime_installing)
                                version.isBlank() -> stringResource(R.string.ui_install)
                                else -> stringResource(R.string.ui_install_1_s, (version).toString())
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (installing) TextSecondary else Accent,
                        )
                    }
                }
            }
        }

        if (busyId != null && busyId.startsWith("${kind.key}:")) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Accent,
                trackColor = TextSecondary.copy(alpha = 0.15f),
            )
        }
    }
}

@Composable
private fun DatabasesList(state: ServerState, controller: ServerController) {
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DatabasesSection(state, controller)
        }
    }
}

private fun supportsDefault(kind: RuntimeKind): Boolean = when (kind) {
    RuntimeKind.PHP, RuntimeKind.NODE, RuntimeKind.GO -> true
    else -> false
}

@Composable
private fun description(kind: RuntimeKind): String = when (kind) {
    RuntimeKind.PHP -> stringResource(R.string.ui_install_several_php_versions_side)
    RuntimeKind.NODE -> stringResource(R.string.ui_node_versions_come_from_nvm)
    RuntimeKind.GO -> stringResource(R.string.ui_official_go_arm64_tarballs_kept)
    RuntimeKind.PYTHON -> stringResource(R.string.ui_optional_uses_uv_with_python)
    RuntimeKind.CADDY -> stringResource(R.string.ui_a_second_web_server_switch)
    RuntimeKind.MARIADB -> stringResource(R.string.ui_mysql_compatible_database_bound_to)
    RuntimeKind.POSTGRES -> stringResource(R.string.ui_supervised_sql_on_the_configured)
    RuntimeKind.SSH -> stringResource(R.string.ui_openssh_server_for_remote_shell)
    RuntimeKind.SUPERVISOR -> stringResource(R.string.ui_runs_laravel_queue_workers_and)
}

@Composable
private fun statusText(status: SvcStatus): String = when (status) {
    SvcStatus.RUNNING -> stringResource(R.string.ui_process_is_up)
    SvcStatus.STARTING -> stringResource(R.string.ui_starting)
    SvcStatus.ERROR -> stringResource(R.string.ui_process_failed)
    SvcStatus.STOPPED -> stringResource(R.string.ui_stopped)
}
