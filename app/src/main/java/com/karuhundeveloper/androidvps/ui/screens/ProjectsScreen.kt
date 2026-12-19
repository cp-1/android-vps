package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.outlined.DeleteOutline
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.AppDialog
import com.karuhundeveloper.androidvps.ui.PrimaryButton
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.Project
import com.karuhundeveloper.androidvps.core.ProjectHealth
import com.karuhundeveloper.androidvps.core.ProjectMode
import com.karuhundeveloper.androidvps.core.ProjectRuntime
import com.karuhundeveloper.androidvps.core.ProjectStorage
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.Divider
import com.karuhundeveloper.androidvps.ui.EmptyHint
import com.karuhundeveloper.androidvps.ui.LogText
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.SectionHeader
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.bytes
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Success
import com.karuhundeveloper.androidvps.ui.theme.Surface
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary

@Composable
internal fun ProjectsScreen(
    state: ServerState,
    controller: ServerController,
    projectId: String?,
    onOpen: (String) -> Unit,
    onOpenFolder: () -> Unit,
    onImport: (ProjectImportSource) -> Unit,
) {
    val projects by controller.projects.state.collectAsStateWithLifecycle()
    val busy by controller.projects.busy.collectAsStateWithLifecycle()
    val importOutcome by controller.projects.importOutcome.collectAsStateWithLifecycle()
    val operationLog by controller.projects.log.collectAsStateWithLifecycle()
    val diskUsage by controller.projects.diskUsage.collectAsStateWithLifecycle()
    val health by controller.health.state.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Project?>(null) }
    var removeTarget by remember { mutableStateOf<Project?>(null) }
    var expanded by rememberSaveable(projectId) { mutableStateOf<String?>(null) }
    var fileLogs by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }

    LaunchedEffect(projects) {
        controller.projects.refreshDiskUsage()
    }

    LaunchedEffect(expanded, projects) {
        val id = expanded ?: return@LaunchedEffect
        val project = projects.firstOrNull { it.id == id } ?: return@LaunchedEffect
        if (!project.hasProcess) {
            fileLogs = fileLogs + (id to controller.projects.readLogs(project))
        }
    }

    val debianReady = controller.rootfs.installed
    val selected = projects.firstOrNull { it.id == projectId }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PageSpacing.Content,
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        if (projectId == null) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val totalDisk = projects.sumOf { diskUsage[it.slug] ?: 0L }
                ScreenTitle(
                    stringResource(R.string.ui_projects),
                    if (totalDisk > 0) stringResource(R.string.ui_sites_apps_and_workers_1, bytes(totalDisk))
                    else stringResource(R.string.ui_sites_apps_and_workers_with),
                )
                if (debianReady) {
                    PrimaryButton(stringResource(R.string.ui_new), Icons.Outlined.Add, enabled = busy == null) { showCreate = true }
                    ActionRow(columns = 2) {
                        ActionButton(stringResource(R.string.project_import_zip), Icons.Outlined.UploadFile, enabled = busy == null) {
                            onImport(ProjectImportSource.ZIP)
                        }
                        ActionButton(stringResource(R.string.project_import_github), Icons.Outlined.CloudDownload, enabled = busy == null) {
                            onImport(ProjectImportSource.GITHUB)
                        }
                    }
                }
            }
          }
        }

        if (projectId == null && (busy != null || importOutcome?.error != null)) {
            item {
                Panel(verticalSpace = PageSpacing.Gap) {
                    if (busy != null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(stringResource(R.string.project_import_work))
                    }
                    importOutcome?.error?.let { Text(it, color = Danger) }
                }
            }
        }
        if (!debianReady) {
            item { Panel { EmptyHint(stringResource(R.string.ui_install_debian_from_home_before)) } }
        } else {
            if (projectId == null && projects.isEmpty()) {
                item {
                    Panel {
                        Text(stringResource(R.string.ui_no_projects_yet), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.ui_create_a_php_site_a),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }

            if (projectId == null) {
                items(projects, key = { it.id }) { project ->
                    ProjectListRow(project, state) { onOpen(project.id) }
                }
            } else if (selected != null) {
                val project = selected
                val status = projectStatus(project, state)
                val running = project.enabled && (status == SvcStatus.RUNNING || status == SvcStatus.STARTING)
                val showLogs = expanded == project.id
                val logs = if (project.hasProcess) {
                    state.services.firstOrNull { it.id == project.serviceId }?.logs.orEmpty()
                } else fileLogs[project.id].orEmpty()

                item(key = "overview") {
                    ProjectOverview(project, state, status, health[project.id])
                }
                item(key = "files") {
                    ProjectFilesCard(project, diskUsage[project.slug], controller, onOpenFolder)
                }
                item(key = "controls") {
                    ProjectControls(
                        project = project,
                        running = running,
                        status = status,
                        enabled = project.enabled,
                        onRun = {
                            if (running) controller.projects.stop(project.id)
                            else controller.projects.start(project.id)
                        },
                        onRestart = { controller.projects.restart(project.id) },
                        onEdit = { editTarget = project },
                    )
                }
                item(key = "logs") {
                    ProjectLogsCard(project, showLogs, logs) {
                        expanded = if (showLogs) null else project.id
                    }
                }
                item(key = "remove") {
                    ActionButton(stringResource(R.string.ui_remove), Icons.Outlined.DeleteOutline, color = Danger) { removeTarget = project }
                }
            } else {
                item { Panel { EmptyHint(stringResource(R.string.project_not_found)) } }
            }

            if (operationLog.isNotEmpty()) {
                item {
                    Panel {
                        LogCardHeader(
                            if (busy != null) stringResource(R.string.ui_working) else stringResource(R.string.ui_last_project_operation),
                            operationLog,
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
                        LogText(operationLog, maxLines = 14, showCopy = false)
                    }
                }
            }
        }
    }

    if (showCreate) {
        ProjectDialog(
            state = state,
            controller = controller,
            project = null,
            onDismiss = { showCreate = false },
        )
    }

    editTarget?.let { project ->
        ProjectDialog(
            state = state,
            controller = controller,
            project = project,
            onDismiss = { editTarget = null },
        )
    }

    removeTarget?.let { project ->
        AppDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(stringResource(R.string.ui_remove_1_s, (project.name).toString())) },
            text = {
                Text(
                    stringResource(R.string.project_remove_message, project.path),
                )
            },
            confirmButton = {
                DialogButton(tone = DialogTone.DESTRUCTIVE, onClick = {
                    removeTarget = null
                    controller.projects.remove(project.id)
                }) {
                    Text(stringResource(R.string.ui_remove))
                }
            },
            dismissButton = {
                DialogButton(tone = DialogTone.SECONDARY, onClick = { removeTarget = null }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }
}

@Composable
private fun ProjectListRow(project: Project, state: ServerState, onClick: () -> Unit) {
    Panel(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
        ) {
            Box(
                Modifier.size(44.dp).clip(MaterialTheme.shapes.medium)
                    .background(Accent.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.FolderOpen, null, tint = Accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    project.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${project.runtime.localizedLabel()} · ${project.mode.localizedLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                StatusPill(projectStatus(project, state))
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ProjectOverview(
    project: Project,
    state: ServerState,
    status: SvcStatus,
    health: ProjectHealth?,
) {
    val context = LocalContext.current
    val modeLabel = project.mode.localizedLabel()
    val runtimeLabel = project.runtime.localizedLabel()
    Panel(featured = true, verticalSpace = 8.dp) {
        StatusPill(status)
        Text(
            buildString {
                append(runtimeLabel)
                if (project.version.isNotBlank()) append(" ${project.version}")
                append(" · $modeLabel")
            },
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )
        if (project.urlPort != null) {
            Text(stringResource(R.string.ui_port_1_s, project.port.toString()), color = TextSecondary)
        }
        if (project.urlPort != null && status == SvcStatus.RUNNING) {
            val host = state.localIp ?: "127.0.0.1"
            val address = "http://$host:${project.port}"
            ActionButton(address, Icons.Outlined.OpenInNew) { openUrl(context, address) }
            health?.let { probe ->
                Text(
                    when (probe.up) {
                        true -> stringResource(R.string.project_local_http_response, probe.code.toString(), probe.latencyMs.toString())
                        false -> stringResource(R.string.ui_no_response_on_port_1, project.port.toString())
                        null -> stringResource(R.string.ui_checking)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (probe.up) {
                        true -> when (probe.code ?: 0) {
                            in 200..299 -> Success
                            in 400..599 -> Danger
                            else -> TextSecondary
                        }
                        false -> Danger
                        null -> TextSecondary
                    },
                )
            }
        }
    }
}

@Composable
private fun ProjectDetailValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        SelectionContainer {
            Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = TextSecondary)
        }
    }
}

@Composable
private fun ProjectFilesCard(project: Project, diskBytes: Long?, controller: ServerController, onOpenFolder: () -> Unit) {
    Panel(verticalSpace = 8.dp) {
        SectionHeader(stringResource(R.string.page_files))
        ProjectDetailValue(stringResource(R.string.files_path_label), project.path)
        Text(project.storage.localizedLabel(), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        if (project.storage == ProjectStorage.SHARED) {
            SelectionContainer {
                Text(controller.projects.hostPath(project),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = TextSecondary)
            }
        }
        if (diskBytes != null) {
            Text(stringResource(R.string.ui_1_s_on_disk, bytes(diskBytes)),
                style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        PrimaryButton(stringResource(R.string.project_open_folder), Icons.Outlined.FolderOpen, onClick = onOpenFolder)
    }
}

@Composable
private fun ProjectControls(
    project: Project,
    running: Boolean,
    status: SvcStatus,
    enabled: Boolean,
    onRun: () -> Unit,
    onRestart: () -> Unit,
    onEdit: () -> Unit,
) {
    Panel(verticalSpace = 8.dp) {
        SectionHeader(stringResource(R.string.ui_manage))
        if (!project.isSite && project.command.isNotBlank()) {
            ProjectDetailValue(stringResource(R.string.ui_start_command), project.command)
        }
        if (project.isSite && project.webRoot != ".") {
            ProjectDetailValue(stringResource(R.string.ui_web_root), project.webRoot)
        }
        ActionRow {
            ActionButton(
                text = when {
                    running -> stringResource(R.string.ui_stop)
                    status == SvcStatus.ERROR -> stringResource(R.string.ui_retry)
                    else -> stringResource(R.string.ui_start)
                },
                icon = if (running) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                color = if (running) Danger else Accent,
                onClick = onRun,
            )
            if (enabled) {
                ActionButton(
                    stringResource(R.string.ui_restart),
                    Icons.Outlined.Refresh,
                    enabled = status != SvcStatus.STARTING,
                    color = TextSecondary,
                    onClick = onRestart,
                )
            }
            ActionButton(stringResource(R.string.ui_edit), Icons.Outlined.Edit, onClick = onEdit)
        }
    }
}

@Composable
private fun ProjectLogsCard(project: Project, expanded: Boolean, logs: List<String>, onToggle: () -> Unit) {
    Panel(verticalSpace = 8.dp) {
        LogCardHeader(
            title = stringResource(R.string.ui_logs),
            lines = logs,
            toggleLabel = stringResource(if (expanded) R.string.ui_hide_logs else R.string.ui_show_logs),
            expanded = expanded,
            showCopy = expanded,
            onToggle = onToggle,
        )
        if (expanded) {
            Divider()
            LogText(logs, maxLines = 60, showCopy = false)
            if (project.isWorker) {
                Text(
                    stringResource(R.string.ui_worker_output_root_avps_logs, project.slug),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = TextSecondary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectDialog(
    state: ServerState,
    controller: ServerController,
    project: Project?,
    onDismiss: () -> Unit,
) {
    val isEdit = project != null
    val context = LocalContext.current
    var name by remember { mutableStateOf(project?.name.orEmpty()) }
    var storage by remember { mutableStateOf(project?.storage ?: ProjectStorage.INTERNAL) }
    var sharedReady by remember { mutableStateOf(controller.projects.sharedStorageReady()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        sharedReady = controller.projects.sharedStorageReady()
    }
    var runtime by remember { mutableStateOf(project?.runtime ?: ProjectRuntime.PHP) }
    val projects by controller.projects.state.collectAsStateWithLifecycle()
    val busy by controller.projects.busy.collectAsStateWithLifecycle()
    val versions = remember(runtime, project?.id, projects) {
        val installed = controller.projects.runtimeVersions(runtime)
        if (project != null && runtime == project.runtime &&
            project.version.isNotBlank() && installed.none { it == project.version }
        ) {
            installed + project.version
        } else {
            installed
        }
    }
    var version by remember(runtime, versions) {
        mutableStateOf(
            project?.version?.takeIf { runtime == project.runtime && it.isNotBlank() }
                ?: controller.projects.defaultVersion(runtime).ifBlank { versions.firstOrNull().orEmpty() },
        )
    }
    var mode by remember(runtime) { mutableStateOf(project?.mode ?: defaultMode(runtime)) }
    var port by remember {
        mutableStateOf(
            project?.port?.takeIf { it > 0 }?.toString()
                ?: controller.projects.nextPort().toString(),
        )
    }
    var webRoot by remember(runtime) {
        mutableStateOf(project?.webRoot ?: if (runtime == ProjectRuntime.PHP) "public" else ".")
    }
    var command by remember(runtime) { mutableStateOf(project?.command.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    val modes = modesFor(runtime)
    val needsVersion = runtime != ProjectRuntime.STATIC && runtime != ProjectRuntime.WORKER
    val canSave = name.isNotBlank() && (!needsVersion || versions.isNotEmpty()) &&
        (isEdit || storage != ProjectStorage.SHARED || sharedReady)

    AppDialog(
        bodyScrolls = true,
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) stringResource(R.string.ui_edit_project) else stringResource(R.string.ui_new_project)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FieldLabel(stringResource(R.string.ui_name))
                ProjectField(
                    value = name,
                    onValueChange = { name = it.take(48) },
                    placeholder = "my-laravel-app",
                )

                FieldLabel(stringResource(R.string.ui_runtime))
                if (isEdit) {
                    Text(
                        "${runtime.localizedLabel()} · ${project?.path.orEmpty()}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(R.string.ui_runtime_and_folder_cannot_change),
                        style = MaterialTheme.typography.labelSmall,
                    )
                } else {
                    ProjectChoices {
                        ProjectRuntime.entries.forEach { item ->
                            ChoiceChip(
                                label = item.localizedLabel(),
                                selected = runtime == item,
                                onClick = {
                                    runtime = item
                                    mode = defaultMode(item)
                                    version = controller.projects.defaultVersion(item)
                                    webRoot = if (item == ProjectRuntime.PHP) "public" else "."
                                    command = ""
                                    error = null
                                },
                            )
                        }
                    }
                }

                if (isEdit) {
                    FieldLabel(stringResource(R.string.ui_location))
                    Text(
                        "${project?.storage?.localizedLabel().orEmpty()} · ${project?.path.orEmpty()}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    project?.let {
                        Text(
                            controller.projects.hostPath(it),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                } else {
                    FieldLabel(stringResource(R.string.ui_location))
                    ProjectChoices {
                        ProjectStorage.entries.forEach { item ->
                            ChoiceChip(
                                label = item.localizedLabel(),
                                selected = storage == item,
                                onClick = {
                                    storage = item
                                    error = null
                                    if (item == ProjectStorage.SHARED && !sharedReady &&
                                        controller.projects.sharedStorageSupported()
                                    ) {
                                        openAllFilesAccess(context)
                                    }
                                },
                            )
                        }
                    }
                    Text(
                        if (storage == ProjectStorage.SHARED) {
                            stringResource(R.string.project_shared_storage_description, controller.projects.sharedProjectRoot().toString())
                        } else {
                            stringResource(R.string.ui_files_live_inside_debian_at)
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                    if (storage == ProjectStorage.SHARED && !sharedReady) {
                        Text(
                            if (controller.projects.sharedStorageSupported()) {
                                stringResource(R.string.ui_allow_all_files_access_so)
                            } else {
                                stringResource(R.string.ui_shared_project_storage_needs_android)
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (controller.projects.sharedStorageSupported()) {
                            DialogButton(tone = DialogTone.SECONDARY, icon = Icons.Outlined.FolderOpen, onClick = { openAllFilesAccess(context) }) {
                                Text(stringResource(R.string.ui_allow_all_files_access))
                            }
                        }
                    }
                }

                if (needsVersion) {
                    FieldLabel(stringResource(R.string.ui_version))
                    if (versions.isEmpty()) {
                        Text(
                            stringResource(R.string.ui_no_1_s_version_installed, (runtime.localizedLabel()).toString()),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        ProjectChoices {
                            versions.forEach { item ->
                                ChoiceChip(
                                    label = if (item.isBlank()) stringResource(R.string.ui_system) else item,
                                    selected = version == item,
                                    onClick = {
                                        version = item
                                        error = null
                                    },
                                )
                            }
                        }
                    }
                    if (runtime == ProjectRuntime.PHP && mode == ProjectMode.SITE) {
                        Text(
                            stringResource(R.string.ui_site_mode_uses_the_default),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                if (modes.size > 1) {
                    FieldLabel(stringResource(R.string.ui_process_mode))
                    ProjectChoices {
                        modes.forEach { item ->
                            ChoiceChip(
                                label = item.localizedLabel(),
                                selected = mode == item,
                                enabled = item != ProjectMode.PM2 || controller.projects.pm2Available(version),
                                onClick = {
                                    mode = item
                                    error = null
                                },
                            )
                        }
                    }
                    if (mode == ProjectMode.PM2 && !controller.projects.pm2Available(version)) {
                        Text(
                            stringResource(R.string.ui_pm2_is_installed_with_a),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                if (mode != ProjectMode.SUPERVISOR) {
                    FieldLabel(stringResource(R.string.ui_port))
                    ProjectField(
                        value = port,
                        onValueChange = { port = it.filter { c -> c.isDigit() }.take(5) },
                        placeholder = "8081",
                        keyboardType = KeyboardType.Number,
                    )
                    Text(
                        stringResource(R.string.project_port_description),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                if (mode == ProjectMode.SITE) {
                    FieldLabel(stringResource(R.string.ui_web_root))
                    ProjectField(
                        value = webRoot,
                        onValueChange = { webRoot = it },
                        placeholder = if (runtime == ProjectRuntime.PHP) "public" else ".",
                    )
                    Text(
                        if (runtime == ProjectRuntime.PHP) {
                            stringResource(R.string.ui_use_public_for_laravel_the)
                        } else {
                            stringResource(R.string.ui_use_for_the_project_root)
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                } else {
                    FieldLabel(stringResource(R.string.ui_start_command))
                    ProjectField(
                        value = command,
                        onValueChange = { command = it },
                        placeholder = defaultCommand(runtime, mode),
                    )
                    Text(
                        when (runtime) {
                            ProjectRuntime.WORKER ->
                                stringResource(R.string.ui_required_runs_under_supervisor_with)
                            ProjectRuntime.PHP ->
                                stringResource(R.string.project_php_start_example)
                            else ->
                                stringResource(R.string.project_start_examples)
                        },
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                error?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            DialogButton(
                enabled = canSave && busy == null,
                onClick = {
                    val failure = if (project == null) {
                        controller.projects.create(
                            name = name,
                            runtime = runtime,
                            version = version,
                            mode = mode,
                            port = port.toIntOrNull() ?: 0,
                            webRoot = webRoot,
                            command = command,
                            storage = storage,
                        )
                    } else {
                        controller.projects.update(
                            id = project.id,
                            name = name,
                            version = version,
                            mode = mode,
                            port = port.toIntOrNull() ?: 0,
                            webRoot = webRoot,
                            command = command,
                        )
                    }
                    if (failure == null) onDismiss() else error = failure
                },
            ) {
                Text(if (isEdit) stringResource(R.string.ui_save) else stringResource(R.string.ui_create))
            }
        },
        dismissButton = {
            DialogButton(tone = DialogTone.SECONDARY, onClick = onDismiss) {
                Text(stringResource(R.string.ui_cancel))
            }
        },
    )
}

@Composable
private fun FieldLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
}

@Composable
private fun ProjectField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(placeholder, color = TextSecondary.copy(alpha = 0.7f)) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = Line,
            focusedContainerColor = Surface,
            unfocusedContainerColor = Surface,
            cursorColor = Accent,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectChoices(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = MaterialTheme.shapes.small
    val highlighted = selected && enabled
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // The compact visual pill is separate from the rounded, 48dp click target.
        Box(
            modifier = Modifier
                .heightIn(min = 30.dp)
                .clip(shape)
                .background(if (highlighted) Accent else Surface)
                .border(1.dp, if (highlighted) Accent else TextSecondary, shape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    highlighted -> AccentInk
                    !enabled -> TextSecondary
                    else -> TextPrimary
                },
                softWrap = true,
            )
        }
    }
}

private fun projectStatus(project: Project, state: ServerState): SvcStatus {
    if (!project.enabled) return SvcStatus.STOPPED
    return when (project.mode) {
        ProjectMode.SITE -> state.services.firstOrNull { it.id == state.webServer }?.status ?: SvcStatus.STOPPED
        ProjectMode.SUPERVISOR -> state.services.firstOrNull { it.id == "supervisord" }?.status ?: SvcStatus.STOPPED
        else -> state.services.firstOrNull { it.id == project.serviceId }?.status ?: SvcStatus.STOPPED
    }
}

private fun modesFor(runtime: ProjectRuntime): List<ProjectMode> = when (runtime) {
    ProjectRuntime.PHP -> listOf(ProjectMode.SITE, ProjectMode.DIRECT)
    ProjectRuntime.STATIC -> listOf(ProjectMode.SITE)
    ProjectRuntime.NODE -> listOf(ProjectMode.DIRECT, ProjectMode.PM2)
    ProjectRuntime.PYTHON, ProjectRuntime.GO -> listOf(ProjectMode.DIRECT)
    ProjectRuntime.WORKER -> listOf(ProjectMode.SUPERVISOR)
}

private fun defaultMode(runtime: ProjectRuntime): ProjectMode = when (runtime) {
    ProjectRuntime.PHP, ProjectRuntime.STATIC -> ProjectMode.SITE
    ProjectRuntime.NODE, ProjectRuntime.PYTHON, ProjectRuntime.GO -> ProjectMode.DIRECT
    ProjectRuntime.WORKER -> ProjectMode.SUPERVISOR
}

private fun defaultCommand(runtime: ProjectRuntime, mode: ProjectMode): String = when (runtime) {
    ProjectRuntime.NODE -> "node server.js"
    ProjectRuntime.PYTHON -> "python3 app.py"
    ProjectRuntime.GO -> "go run ."
    ProjectRuntime.PHP ->
        if (mode == ProjectMode.DIRECT) "\"\$PHP_BIN\" -S 0.0.0.0:{port} -t {webroot}" else ""
    ProjectRuntime.WORKER, ProjectRuntime.STATIC -> ""
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun openAllFilesAccess(context: Context) {
    runCatching {
        context.startActivity(
            Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}


@Composable
internal fun ProjectRuntime.localizedLabel(): String = when (this) {
    ProjectRuntime.STATIC -> stringResource(R.string.project_static)
    ProjectRuntime.WORKER -> stringResource(R.string.project_worker)
    else -> label
}

@Composable
private fun ProjectMode.localizedLabel(): String = when (this) {
    ProjectMode.SITE -> stringResource(R.string.project_site)
    ProjectMode.DIRECT -> stringResource(R.string.project_direct)
    else -> label
}

@Composable
private fun ProjectStorage.localizedLabel(): String =
    stringResource(if (this == ProjectStorage.INTERNAL) R.string.project_storage_app else R.string.project_storage_shared)
