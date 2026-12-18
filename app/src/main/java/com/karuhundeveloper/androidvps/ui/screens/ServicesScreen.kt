package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.BorderedButton
import com.karuhundeveloper.androidvps.ui.PageHeading
import com.karuhundeveloper.androidvps.ui.PageSpacing
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.RuntimeKind
import com.karuhundeveloper.androidvps.core.RuntimeUi
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.Divider
import com.karuhundeveloper.androidvps.ui.EmptyHint
import com.karuhundeveloper.androidvps.ui.LogText
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.PrimaryButton
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.delay

internal enum class ServicesPage(
    val title: Int,
    val description: Int,
    val icon: ImageVector,
) {
    PROCESSES(R.string.ui_processes, R.string.services_processes_description, Icons.Outlined.PlayArrow),
    RUNTIMES(R.string.ui_runtimes, R.string.services_runtimes_description, Icons.Outlined.Build),
    DATABASES(R.string.ui_databases, R.string.services_databases_description, Icons.Outlined.Storage),
    SCHEDULES(R.string.ui_schedules, R.string.services_schedules_description, Icons.Outlined.Schedule),
    PORTS(R.string.ui_service_ports, R.string.ui_change_local_listeners_without_reinstalling, Icons.Outlined.SettingsEthernet),
    PHP_EXTENSIONS(R.string.ui_php_extensions, R.string.ui_check_and_configure_modules_for, Icons.Outlined.SettingsEthernet);

    val parent: ServicesPage? get() = if (this == PHP_EXTENSIONS) RUNTIMES else null
}

@Composable
internal fun ServicesScreen(
    state: ServerState,
    controller: ServerController,
    page: ServicesPage?,
    databaseRoute: DatabaseRoute,
    onDatabaseRoute: (DatabaseRoute) -> Unit,
    onOpen: (ServicesPage) -> Unit,
) {
    val servicePageState = rememberSaveableStateHolder()
    servicePageState.SaveableStateProvider(page?.name ?: "index") {
        when (page) {
            null -> ServicesIndex(onOpen)
            ServicesPage.PROCESSES -> ServicesList(state, controller)
            ServicesPage.RUNTIMES -> RuntimesList(controller) { onOpen(ServicesPage.PHP_EXTENSIONS) }
            ServicesPage.DATABASES -> servicePageState.SaveableStateProvider(databaseRoute.key) {
                DatabasesSection(state, controller, databaseRoute, onDatabaseRoute)
            }
            ServicesPage.SCHEDULES -> SchedulesSection(state, controller)
            ServicesPage.PORTS -> ServicePortsScreen(state, controller)
            ServicesPage.PHP_EXTENSIONS -> PhpExtensionsScreen(controller)
        }
    }
}

@Composable
internal fun ServicePageHeading(page: ServicesPage) = PageHeading(page.title, page.description)

@Composable
private fun ServicesIndex(onOpen: (ServicesPage) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(280.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PageSpacing.Content,
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            PageHeading(R.string.ui_services, R.string.ui_supervised_processes_runtimes_databases_and)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Panel(featured = true) {
                Text(stringResource(R.string.ui_change_local_listeners_without_reinstalling), color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.ui_manage_ports), Icons.Outlined.SettingsEthernet) {
                    onOpen(ServicesPage.PORTS)
                }
            }
        }
        gridItems(
            listOf(ServicesPage.PROCESSES, ServicesPage.RUNTIMES, ServicesPage.DATABASES, ServicesPage.SCHEDULES),
            key = { it.name },
        ) { detail ->
            Panel(Modifier.clickable(role = Role.Button) { onOpen(detail) }, verticalSpace = 4.dp) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(detail.icon, contentDescription = null, tint = Accent)
                    Text(
                        stringResource(detail.title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
                Text(stringResource(detail.description), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
internal fun ServiceActionRow(content: @Composable () -> Unit) = ActionRow(content)

@Composable
private fun ServicesList(state: ServerState, controller: ServerController) {
    var expanded by remember { mutableStateOf<String?>(null) }
    var editPort by remember { mutableStateOf<ServicePort?>(null) }
    var projectId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PageSpacing.Content,
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        item { ServicePageHeading(ServicesPage.PROCESSES) }
        if (state.services.isEmpty()) {
            item { Panel { EmptyHint(stringResource(R.string.ui_no_services_installed_install_the)) } }
        }
        items(state.services, key = { it.id }) { service ->
            Panel(verticalSpace = 6.dp) {
                // Give both the service details and status the full card width.
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(service.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    StatusPill(service.status, label = statusText(service.status))
                    Text(service.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }

                if (service.message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        service.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (service.status == SvcStatus.ERROR) Danger else TextSecondary,
                    )
                }

                Spacer(Modifier.height(4.dp))
                val running = service.status == SvcStatus.RUNNING || service.status == SvcStatus.STARTING
                val managedPort = when (service.id) {
                    "nginx", "caddy" -> ServicePort.WEB
                    "node" -> ServicePort.NODE
                    "mariadb" -> ServicePort.MARIADB
                    "postgres" -> ServicePort.POSTGRES
                    "ssh" -> ServicePort.SSH
                    else -> null
                }
                ServiceActionRow {
                    ActionButton(
                        stringResource(if (running) R.string.ui_stop else R.string.ui_start),
                        if (running) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                        color = if (running) Danger else Accent,
                    ) {
                        if (running) controller.stopService(service.id) else controller.startService(service.id)
                    }
                    if (managedPort != null || (service.port != null && service.id.startsWith("project:"))) {
                        PortEditButton {
                            if (managedPort != null) editPort = managedPort
                            else projectId = service.id.removePrefix("project:")
                        }
                    }
                }
                Divider()
                LogCardHeader(
                    title = stringResource(R.string.ui_logs),
                    lines = service.logs,
                    toggleLabel = stringResource(if (expanded == service.id) R.string.ui_hide_logs else R.string.ui_show_logs),
                    expanded = expanded == service.id,
                    showCopy = expanded == service.id,
                    onToggle = { expanded = if (expanded == service.id) null else service.id },
                )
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
                    LogText(service.logs, maxLines = 16, showCopy = false)
                }
            }
        }
    }
    editPort?.let { port ->
        EditListenerDialog(
            title = port.title,
            current = state.ports.getValue(port),
            note = servicePortEditHint(port),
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

    // Reveal the log once when an install starts; do not steal scrolling on every line.
    LaunchedEffect(busy, log.isNotEmpty()) {
        if (busy != null && log.isNotEmpty()) {
            delay(120)
            runCatching { listState.animateScrollToItem(RuntimeKind.entries.size + 1) }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PageSpacing.Content,
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        item { ServicePageHeading(ServicesPage.RUNTIMES) }
        if (!controller.rootfs.installed) {
            item { Panel { EmptyHint(stringResource(R.string.ui_install_debian_from_home_before_cdca7b2)) } }
            return@LazyColumn
        }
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
                    LogCardHeader(
                        if (busy != null) stringResource(R.string.ui_working) else stringResource(R.string.ui_last_operation),
                        log,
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
                    LogText(log, maxLines = 14, showCopy = false)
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
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(kind.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            if (default != null) {
                Text(
                    stringResource(R.string.ui_default_1_s, default),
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
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(entry.label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(
                    entry.detail,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = TextSecondary,
                )
                ServiceActionRow {
                    if (supportsDefault(kind) && entry.version != default) {
                        ActionButton(stringResource(R.string.ui_set_default), Icons.Outlined.Check, enabled = !busy) {
                            controller.runtimes.setDefault(kind, entry.version)
                        }
                    }
                    ActionButton(stringResource(R.string.ui_remove), Icons.Outlined.DeleteOutline, enabled = !busy, color = Danger) {
                        controller.runtimes.uninstall(kind, entry.version)
                    }
                }
            }
        }

        if (kind == RuntimeKind.PHP && entries.isNotEmpty()) {
            ActionButton(stringResource(R.string.ui_php_extensions), Icons.Outlined.SettingsEthernet, onClick = onPhpExtensions)
        }

        if (available.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            ServiceActionRow {
                available.forEach { version ->
                    val id = "${kind.key}:$version"
                    val installing = busyId == id
                    BorderedButton(
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        onClick = { controller.runtimes.install(kind, version) },
                        icon = Icons.Outlined.Download,
                        enabled = !busy,
                        shape = MaterialTheme.shapes.medium,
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
internal fun statusText(status: SvcStatus): String = when (status) {
    SvcStatus.RUNNING -> stringResource(R.string.ui_process_is_up)
    SvcStatus.STARTING -> stringResource(R.string.ui_starting)
    SvcStatus.ERROR -> stringResource(R.string.ui_process_failed)
    SvcStatus.STOPPED -> stringResource(R.string.ui_stopped)
}
