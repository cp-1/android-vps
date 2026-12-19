package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.imePadding
import com.karuhundeveloper.androidvps.ui.AdaptivePair
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.DeleteOutline
import com.karuhundeveloper.androidvps.ui.BorderedButton
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.AppDialog
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.BuildConfig
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.AppRelease
import com.karuhundeveloper.androidvps.core.Rootfs
import com.karuhundeveloper.androidvps.core.RuntimeKind
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.core.Updater
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.AppLanguage
import com.karuhundeveloper.androidvps.ui.CopyLogsButton
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.SectionHeader
import com.karuhundeveloper.androidvps.ui.bytes
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.AppTheme
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PHANTOM_COMMAND =
    "adb shell device_config put activity_manager max_phantom_processes 2147483647"


internal enum class SettingsPage(val title: Int, val description: Int, val icon: ImageVector) {
    DEVICE(R.string.settings_device, R.string.settings_device_description, Icons.Outlined.BatteryChargingFull),
    SERVER(R.string.settings_server, R.string.settings_server_description, Icons.Outlined.Dns),
    BACKUPS(R.string.settings_backups, R.string.settings_backups_description, Icons.Outlined.Backup),
    SSH(R.string.settings_ssh, R.string.settings_ssh_description, Icons.Outlined.VpnKey),
    MCP(R.string.settings_mcp, R.string.settings_mcp_description, Icons.Outlined.SettingsEthernet),
    WEB(R.string.settings_web, R.string.settings_web_description, Icons.Outlined.Public),
    APPEARANCE(R.string.settings_appearance, R.string.settings_appearance_description, Icons.Outlined.Palette),
    LANGUAGE(R.string.settings_language, R.string.settings_language_description, Icons.Outlined.Language),
    UPDATES(R.string.settings_updates, R.string.settings_updates_description, Icons.Outlined.SystemUpdate),
    ABOUT(R.string.settings_about, R.string.settings_about_description, Icons.Outlined.Info),
    DEBIAN(R.string.settings_debian, R.string.settings_debian_description, Icons.Outlined.Storage),
}

@Composable
internal fun SettingsScreen(
    state: ServerState,
    controller: ServerController,
    page: SettingsPage?,
    onSelectPage: (SettingsPage) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    appTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
) {
    val context = LocalContext.current
    val power = context.getSystemService(PowerManager::class.java)
    var ignoring by remember {
        mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName))
    }
    var confirmReset by remember { mutableStateOf(false) }
    val projectImportBusy by controller.projects.busy.collectAsStateWithLifecycle()
    val runtimes by controller.runtimes.state.collectAsStateWithLifecycle()
    val sshInstalled = runtimes.any { it.kind == RuntimeKind.SSH }
    val caddyInstalled = runtimes.any { it.kind == RuntimeKind.CADDY }
    var portText by remember(state.sshPort) { mutableStateOf(state.sshPort.toString()) }
    var mcpPortText by remember(state.mcpPort) { mutableStateOf(state.mcpPort.toString()) }
    var sshPortError by remember { mutableStateOf<String?>(null) }
    var mcpPortError by remember { mutableStateOf<String?>(null) }
    var savingPort by remember { mutableStateOf(false) }
    var manifestMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val exportManifest = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = runCatching {
            context.contentResolver.openOutputStream(uri)?.use {
                it.write(controller.projects.manifestJson().toByteArray())
            } ?: error(context.getString(R.string.ui_could_not_open_the_selected))
        }
        manifestMessage = result.fold(
            onSuccess = { context.getString(R.string.ui_manifest_exported) },
            onFailure = { context.getString(R.string.ui_export_failed_1_s, (it.message).toString()) },
        )
    }
    val importManifest = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = runCatching {
            val text = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()
                ?.use { it.readText() }
                ?: error(context.getString(R.string.ui_could_not_read_the_selected))
            controller.projects.importManifest(text)
        }
        manifestMessage = result.fold(
            onSuccess = { it ?: context.getString(R.string.ui_manifest_imported_check_the_projects) },
            onFailure = { context.getString(R.string.ui_import_failed_1_s, (it.message).toString()) },
        )
    }

    var backupBusy by remember { mutableStateOf(false) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var pendingBackup by remember { mutableStateOf<File?>(null) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }

    val saveBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/gzip"),
    ) { uri ->
        val file = pendingBackup
        pendingBackup = null
        if (uri == null || file == null) {
            backupBusy = false
            backupMessage = context.getString(R.string.ui_export_canceled)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { it.copyTo(out) }
                    } ?: error(context.getString(R.string.ui_could_not_open_the_selected))
                }
                backupMessage = context.getString(R.string.ui_backup_saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                backupMessage = context.getString(R.string.ui_save_failed_1_s, (e.message).toString())
            } finally {
                backupBusy = false
            }
        }
    }

    val pickRestore = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null && !backupBusy) pendingRestore = uri
    }

    fun restoreBackup(uri: Uri) {
        if (backupBusy) return
        backupBusy = true
        backupMessage = context.getString(R.string.ui_restoring)
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val staged = File.createTempFile("avps-restore-", ".tar.gz", context.cacheDir)
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            staged.outputStream().use { input.copyTo(it) }
                        } ?: error(context.getString(R.string.ui_could_not_read_the_selected))
                        controller.backups.restore(staged).getOrThrow()
                    } finally {
                        staged.delete()
                    }
                }
                backupMessage = context.getString(R.string.ui_backup_restored_project_files_were)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                backupMessage = context.getString(R.string.ui_restore_failed_1_s, (e.message).toString())
            } finally {
                backupBusy = false
            }
        }
    }

    fun createBackup(includeDatabases: Boolean) {
        if (backupBusy) return
        backupBusy = true
        backupMessage = context.getString(R.string.ui_creating_backup)
        scope.launch {
            try {
                val result = controller.backups.create(includeDatabases = includeDatabases).getOrThrow()
                pendingBackup = result.file
                backupMessage = buildString {
                    append(context.getString(R.string.ui_projects_1_s, (result.projects).toString()))
                    if (includeDatabases) append(context.getString(R.string.ui_databases_1_s, (result.databases).toString()))
                    else append(context.getString(R.string.ui_databases_excluded))
                    append(context.getString(R.string.ui_1_s_choose_where_to, (bytes(result.bytes)).toString()))
                }
                val name = if (includeDatabases) "androidvps-backup.tar.gz" else "androidvps-projects.tar.gz"
                saveBackup.launch(name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pendingBackup = null
                backupBusy = false
                backupMessage = context.getString(R.string.ui_backup_failed_1_s, (e.message).toString())
            }
        }
    }

    pendingRestore?.let { uri ->
        AppDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text(stringResource(R.string.ui_restore_this_backup)) },
            text = {
                Text(stringResource(R.string.ui_matching_files_and_data_in))
            },
            confirmButton = {
                DialogButton(tone = DialogTone.DESTRUCTIVE, onClick = { pendingRestore = null; restoreBackup(uri) }) { Text(stringResource(R.string.ui_restore)) }
            },
            dismissButton = {
                DialogButton(tone = DialogTone.SECONDARY, onClick = { pendingRestore = null }) { Text(stringResource(R.string.ui_cancel)) }
            },
        )
    }

    val updater = remember { Updater(context) }
    val databaseState by controller.databases.state.collectAsStateWithLifecycle()
    var releases by remember { mutableStateOf(updater.cachedReleases()) }
    var checking by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var showChangelog by remember { mutableStateOf(false) }
    var changelog by remember { mutableStateOf(updater.cachedChangelog()) }
    var changelogLoading by remember { mutableStateOf(false) }
    val latest = updater.latestStable(releases)
    val hasUpdate = latest?.let(updater::isNewer) == true

    fun checkForUpdates() {
        if (checking || !updater.updatesEnabled) return
        checking = true
        updateError = null
        scope.launch {
            runCatching { updater.releases() }
                .onSuccess { releases = it }
                .onFailure { updateError = it.message ?: context.getString(R.string.ui_could_not_reach_github) }
            checking = false
        }
    }

    fun downloadAndInstall(release: AppRelease) {
        if (downloading || backupBusy || databaseState.busy || state.installing || !updater.updatesEnabled) return
        if (!updater.canInstallPackages()) {
            updateError = context.getString(R.string.ui_allow_this_app_to_install)
            updater.requestInstallPermission()
            return
        }
        downloading = true
        progress = 0f
        updateError = null
        scope.launch {
            try {
                val apk = updater.download(release) { value -> progress = value }
                if (backupBusy || controller.databases.state.value.busy || controller.state.value.installing) {
                    updateError = context.getString(R.string.ui_finish_the_backup_database_operation)
                } else {
                    updater.install(apk)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateError = e.message ?: context.getString(R.string.ui_could_not_install_the_update)
            } finally {
                downloading = false
            }
        }
    }

    fun openChangelog() {
        showChangelog = true
        if (changelogLoading) return
        changelogLoading = true
        scope.launch {
            changelog = updater.changelog()
            changelogLoading = false
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        ignoring = power.isIgnoringBatteryOptimizations(context.packageName)
    }

    // Separate scroll state for the index and each detail page; shared operation state stays above.
    val settingsScroll = rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize().imePadding()) {
        settingsScroll.SaveableStateProvider(page?.name ?: "index") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(PageSpacing.Content),
                verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
            ) {
                if (page == null) {
                    ScreenTitle(stringResource(R.string.ui_settings), stringResource(R.string.ui_choose_what_you_want_to))
                    SettingsIndex(onSelectPage)
                } else {
                    ScreenTitle(stringResource(page.title), stringResource(page.description))
                }
                when (page) {
                    null -> Unit
                    SettingsPage.DEVICE -> {
                        Panel {
                            Text(stringResource(R.string.ui_battery_optimization), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (ignoring) {
                                    stringResource(R.string.ui_exempt_from_battery_optimization_android)
                                } else {
                                    stringResource(R.string.ui_not_exempt_some_phones_stop)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(12.dp))
                            BorderedButton(
                                icon = Icons.Outlined.BatterySaver,
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                Uri.parse("package:${context.packageName}"),
                                            )
                                        )
                                    }
                                },
                                enabled = !ignoring,
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
                            ) {
                                Text(if (ignoring) stringResource(R.string.ui_already_exempt) else stringResource(R.string.ui_request_exemption))
                            }
                        }

                        Panel {
                            Text(stringResource(R.string.ui_phantom_process_killer), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.ui_android_12_may_kill_child),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SurfaceRaised)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    PHANTOM_COMMAND,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = TextPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                BorderedButton(icon = Icons.Outlined.ContentCopy, onClick = { copy(context, PHANTOM_COMMAND) }) {
                                    Text(stringResource(R.string.ui_copy), color = Accent)
                                }
                            }
                        }
                    }
                    SettingsPage.SERVER -> {
                        Panel {
                            Row {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.ui_local_address), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        state.localIp?.let { "http://$it:${state.webPort}" } ?: stringResource(R.string.ui_not_connected_to_wi_fi),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            LogCardActions(modifier = Modifier.fillMaxWidth()) {
                                LogOutlineAction(stringResource(R.string.ui_export_logs), Icons.Outlined.Share) {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.ui_androidvps_diagnostics))
                                        putExtra(Intent.EXTRA_TEXT, controller.exportLogs())
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.ui_export_logs)))
                                    }
                                }
                                CopyLogsButton(hasContent = true) { controller.exportLogs() }
                            }
                        }
                    }
                    SettingsPage.BACKUPS -> {
                        Panel {
                            Text(stringResource(R.string.ui_project_backup), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.ui_full_backup_includes_projects_and),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(6.dp))
                            ActionRow(columns = 3) {
                                ActionButton(stringResource(R.string.ui_full_backup), Icons.Outlined.Backup, enabled = !backupBusy) {
                                    createBackup(includeDatabases = true)
                                }
                                ActionButton(stringResource(R.string.ui_restore), Icons.Outlined.Restore, enabled = !backupBusy) {
                                    pickRestore.launch(arrayOf("application/gzip", "application/x-gzip", "*/*"))
                                }
                                ActionButton(stringResource(R.string.ui_back_up_projects_only), Icons.Outlined.FolderOpen, enabled = !backupBusy) {
                                    createBackup(includeDatabases = false)
                                }
                            }
                            if (backupBusy) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Accent,
                                    trackColor = TextSecondary.copy(alpha = 0.15f),
                                )
                            }
                            backupMessage?.let {
                                Spacer(Modifier.height(6.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.ui_restoring_merges_files_into_the),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                        Panel {
                            Text(stringResource(R.string.ui_project_manifest), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.ui_export_the_project_list_name),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(6.dp))
                            ActionRow(columns = 2) {
                                ActionButton(stringResource(R.string.ui_export), Icons.Outlined.Upload) {
                                    exportManifest.launch("androidvps-projects.json")
                                }
                                ActionButton(stringResource(R.string.ui_import), Icons.Outlined.Download) {
                                    importManifest.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            }
                            manifestMessage?.let {
                                Spacer(Modifier.height(4.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }
                    SettingsPage.SSH -> {
                        Panel {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.ui_ssh_server), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        when {
                                            !sshInstalled -> stringResource(R.string.ui_install_openssh_from_services_runtimes)
                                            state.sshEnabled -> stringResource(R.string.ui_listening_on_port_1_s, (state.sshPort).toString())
                                            else -> stringResource(R.string.ui_installed_but_stopped)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                Switch(
                                    checked = state.sshEnabled,
                                    onCheckedChange = { controller.setSshEnabled(it) },
                                    modifier = Modifier.semantics {
                                        contentDescription = context.getString(R.string.ui_enable_ssh_server)
                                    },
                                    enabled = sshInstalled,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = AccentInk,
                                        checkedTrackColor = Accent,
                                        uncheckedThumbColor = TextSecondary,
                                        uncheckedTrackColor = SurfaceRaised,
                                    ),
                                )
                            }
                            if (sshInstalled) {
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = portText,
                                    onValueChange = { raw -> portText = raw.filter { it.isDigit() }.take(5) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    isError = sshPortError != null,
                                    supportingText = if (sshPortError != null) { { Text(sshPortError.orEmpty()) } } else null,
                                    label = { Text(stringResource(R.string.ui_port), color = TextSecondary) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Accent,
                                        unfocusedBorderColor = Line,
                                        focusedContainerColor = SurfaceRaised,
                                        unfocusedContainerColor = SurfaceRaised,
                                        cursorColor = Accent,
                                    ),
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(R.string.ui_password_sign_in), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                        Text(
                                            if (state.sshPasswordAuth) {
                                                stringResource(R.string.ui_allowed_set_a_root_password)
                                            } else {
                                                stringResource(R.string.ui_disabled_use_a_key_in)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    Switch(
                                        checked = state.sshPasswordAuth,
                                        onCheckedChange = { controller.setSshPasswordAuth(it) },
                                        modifier = Modifier.semantics {
                                            contentDescription = context.getString(R.string.ui_allow_ssh_password_sign_in)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = AccentInk,
                                            checkedTrackColor = Accent,
                                            uncheckedThumbColor = TextSecondary,
                                            uncheckedTrackColor = SurfaceRaised,
                                        ),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                AdaptivePair(
                                    primary = {
                                        Text(
                                            stringResource(R.string.ui_allowed_range_1024_65535_put),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    },
                                    secondary = {
                                        BorderedButton(
                                            icon = Icons.Outlined.Save,
                                            onClick = {
                                                portText.toIntOrNull()?.let { port ->
                                                    savingPort = true
                                                    scope.launch {
                                                        try { sshPortError = controller.changePort(ServicePort.SSH, port) }
                                                        finally { savingPort = false }
                                                    }
                                                }
                                            },
                                            enabled = !savingPort && (portText.toIntOrNull() ?: 0) in 1024..65535 &&
                                                portText.toIntOrNull() != state.sshPort,
                                        ) {
                                            Text(stringResource(R.string.ui_apply), color = Accent)
                                        }
                                    },
                                )
                            }
                        }
                    }
                    SettingsPage.MCP -> {
                        Panel {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.ui_mcp_server), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        when {
                                            !state.mcpEnabled -> stringResource(R.string.ui_off_let_ai_clients_manage)
                                            state.mcpRunning -> stringResource(R.string.settings_mcp_listening, state.mcpEndpoint ?: state.mcpPort.toString())
                                            else -> stringResource(R.string.ui_enabled_but_not_listening_check)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                Switch(
                                    checked = state.mcpEnabled,
                                    onCheckedChange = { controller.setMcpEnabled(it) },
                                    modifier = Modifier.semantics {
                                        contentDescription = context.getString(R.string.ui_enable_mcp_server)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = AccentInk,
                                        checkedTrackColor = Accent,
                                        uncheckedThumbColor = TextSecondary,
                                        uncheckedTrackColor = SurfaceRaised,
                                    ),
                                )
                            }
                            if (state.mcpEnabled) {
                                state.mcpEndpoint?.let { endpoint ->
                                    Spacer(Modifier.height(12.dp))
                                    AdaptivePair(
                                        primary = {
                                            Text(endpoint, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = Accent)
                                        },
                                        secondary = {
                                            BorderedButton(icon = Icons.Outlined.ContentCopy, onClick = {
                                                copy(context, endpoint, context.getString(R.string.ui_mcp_endpoint))
                                            }) { Text(stringResource(R.string.ui_copy)) }
                                        },
                                    )
                                    Text(
                                        stringResource(R.string.ui_mcp_client_url_add_the),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                    )
                                }
                                state.mcpError?.let { error ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(error, style = MaterialTheme.typography.labelSmall, color = Danger)
                                }
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = mcpPortText,
                                    onValueChange = { raw -> mcpPortText = raw.filter { it.isDigit() }.take(5) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    isError = mcpPortError != null,
                                    supportingText = if (mcpPortError != null) { { Text(mcpPortError.orEmpty()) } } else null,
                                    label = { Text(stringResource(R.string.ui_port), color = TextSecondary) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Accent,
                                        unfocusedBorderColor = Line,
                                        focusedContainerColor = SurfaceRaised,
                                        unfocusedContainerColor = SurfaceRaised,
                                        cursorColor = Accent,
                                    ),
                                )
                                Spacer(Modifier.height(6.dp))
                                AdaptivePair(
                                    primary = {
                                        Text(
                                            stringResource(R.string.ui_allowed_range_1024_65535_outbound),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    },
                                    secondary = {
                                        BorderedButton(
                                            icon = Icons.Outlined.Save,
                                            onClick = {
                                                mcpPortText.toIntOrNull()?.let { port ->
                                                    savingPort = true
                                                    scope.launch {
                                                        try { mcpPortError = controller.changePort(ServicePort.MCP, port) }
                                                        finally { savingPort = false }
                                                    }
                                                }
                                            },
                                            enabled = !savingPort && (mcpPortText.toIntOrNull() ?: 0) in 1024..65535 &&
                                                mcpPortText.toIntOrNull() != state.mcpPort,
                                        ) {
                                            Text(stringResource(R.string.ui_apply), color = Accent)
                                        }
                                    },
                                )
                                Spacer(Modifier.height(10.dp))
                                ToggleRow(
                                    title = stringResource(R.string.ui_allow_lan_access),
                                    detail = if (state.mcpAllowLan) {
                                        stringResource(R.string.ui_listening_on_all_interfaces_any)
                                    } else {
                                        stringResource(R.string.ui_loopback_only_use_127_0)
                                    },
                                    checked = state.mcpAllowLan,
                                    description = stringResource(R.string.ui_allow_mcp_connections_from_the),
                                    onCheckedChange = { controller.setMcpAllowLan(it) },
                                )
                                Spacer(Modifier.height(10.dp))
                                ToggleRow(
                                    title = stringResource(R.string.ui_shell_command_tool),
                                    detail = if (state.mcpAllowShell) {
                                        stringResource(R.string.ui_run_command_can_execute_anything)
                                    } else {
                                        stringResource(R.string.ui_disabled_management_tools_can_still)
                                    },
                                    checked = state.mcpAllowShell,
                                    description = stringResource(R.string.ui_allow_the_mcp_shell_command),
                                    onCheckedChange = { controller.setMcpAllowShell(it) },
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(stringResource(R.string.ui_bearer_token), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text(
                                    stringResource(R.string.ui_every_request_must_send_this),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                                Spacer(Modifier.height(6.dp))
                                ActionRow {
                                    ActionButton(stringResource(R.string.ui_copy_token), Icons.Outlined.ContentCopy) {
                                        copy(context, controller.mcpToken(), context.getString(R.string.ui_mcp_token))
                                    }
                                    BorderedButton(
                                        icon = Icons.Outlined.VpnKey,
                                        onClick = {
                                            val token = controller.regenerateMcpToken()
                                            copy(context, token, context.getString(R.string.ui_mcp_token))
                                        },
                                    ) {
                                        Text(stringResource(R.string.ui_new_token), color = TextSecondary)
                                    }
                                }
                                Text(
                                    stringResource(R.string.ui_mcp_runs_while_the_androidvps),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                    SettingsPage.WEB -> {
                        Panel(Modifier.selectableGroup()) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .selectable(
                                        selected = state.webServer == "nginx",
                                        enabled = true,
                                        role = Role.RadioButton,
                                        onClick = { controller.setWebServer("nginx") },
                                    )
                                    .heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("nginx", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        stringResource(R.string.ui_installed_with_the_stack_listens, (state.webPort).toString()),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                RadioButton(
                                    selected = state.webServer == "nginx",
                                    onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = TextSecondary),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth()
                                    .selectable(
                                        selected = state.webServer == "caddy",
                                        enabled = caddyInstalled,
                                        role = Role.RadioButton,
                                        onClick = { controller.setWebServer("caddy") },
                                    )
                                    .heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Caddy", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        if (caddyInstalled) {
                                            stringResource(R.string.ui_installed_uses_etc_caddy_caddyfile, (state.webPort).toString())
                                        } else {
                                            stringResource(R.string.ui_install_caddy_from_services_runtimes)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                RadioButton(
                                    selected = state.webServer == "caddy",
                                    onClick = null,
                                    enabled = caddyInstalled,
                                    colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = TextSecondary),
                                )
                            }
                        }
                    }
                    SettingsPage.APPEARANCE -> {
                        Panel(Modifier.selectableGroup()) {
                            AppTheme.entries.forEachIndexed { index, option ->
                                if (index > 0) HorizontalDivider(color = Line)
                                val selected = appTheme == option
                                Row(
                                    Modifier.fillMaxWidth()
                                        .selectable(selected = selected, role = Role.RadioButton) {
                                            if (!selected) onThemeChange(option)
                                        }
                                        .heightIn(min = PageSpacing.ToolbarHeight)
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = selected, onClick = null)
                                    Column(Modifier.weight(1f)) {
                                        Text(stringResource(option.label), style = MaterialTheme.typography.titleSmall)
                                        Text(stringResource(option.description), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                    SettingsPage.LANGUAGE -> {
                        Panel {
                            Column(Modifier.selectableGroup()) {
                                AppLanguage.entries.forEach { option ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().selectable(
                                            selected = language == option,
                                            role = Role.RadioButton,
                                            onClick = { if (option != language) onLanguageChange(option) },
                                        ).heightIn(min = 56.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(selected = language == option, onClick = null)
                                        Spacer(Modifier.width(12.dp))
                                        Text(option.displayName, color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                    SettingsPage.UPDATES -> {
                        Panel {
                            Text(
                                "AndroidVPS ${updater.currentVersion}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                when {
                                    checking -> stringResource(R.string.ui_checking_github_releases)
                                    updateError != null -> updateError!!
                                    !updater.updatesEnabled -> stringResource(R.string.ui_preview_build_stable_updates_are)
                                    latest == null -> stringResource(R.string.ui_no_signed_fork_release_found)
                                    hasUpdate -> stringResource(R.string.ui_1_s_is_available_you, (latest.name).toString(), (updater.currentVersion).toString())
                                    else -> stringResource(R.string.ui_you_are_on_the_latest)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (updateError != null) Danger else TextSecondary,
                            )
                            if (hasUpdate && latest != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    buildString {
                                        append(latest.tag)
                                        latest.apk?.size?.takeIf { it > 0 }?.let {
                                            append(" · ")
                                            append("%.1f MB".format(it / 1024.0 / 1024.0))
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                            if (downloading) {
                                Spacer(Modifier.height(12.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Accent,
                                    trackColor = TextSecondary.copy(alpha = 0.15f),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    stringResource(R.string.ui_downloading_1_s, ((progress * 100).toInt()).toString()),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            BorderedButton(
                                onClick = { checkForUpdates() },
                                icon = Icons.Outlined.Refresh,
                                enabled = updater.updatesEnabled && !checking && !downloading,
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(containerColor = SurfaceRaised, contentColor = Accent),
                            ) {
                                Text(if (checking) stringResource(R.string.ui_checking) else stringResource(R.string.ui_check_for_updates))
                            }
                            if (hasUpdate && latest != null) {
                                Spacer(Modifier.height(8.dp))
                                BorderedButton(
                                    onClick = { downloadAndInstall(latest) },
                                    icon = Icons.Outlined.Download,
                                    enabled = updater.updatesEnabled && !checking && !downloading &&
                                        !backupBusy && !databaseState.busy && !state.installing,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
                                ) {
                                    Text(if (downloading) stringResource(R.string.ui_downloading) else stringResource(R.string.ui_download_and_install))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            ActionRow(columns = 2) {
                                ActionButton(stringResource(R.string.ui_changelog), Icons.Outlined.Article) { openChangelog() }
                                ActionButton("GitHub", Icons.Outlined.OpenInNew, color = TextSecondary) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updater.releasesPage)))
                                    }
                                }
                            }
                        }
                    }
                    SettingsPage.ABOUT -> {
                        Panel {
                            Text("AndroidVPS ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(R.string.ui_debian_runs_under_proot_proot),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.terminal_license),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                    SettingsPage.DEBIAN -> {
                        Panel {
                            Text(stringResource(R.string.ui_debian_root_filesystem), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                when {
                                    state.installing -> stringResource(R.string.ui_working)
                                    state.phase is Rootfs.Phase.Ready -> stringResource(R.string.ui_installed_in_app_storage_removing)
                                    else -> stringResource(R.string.ui_not_installed_3f9f25d)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(12.dp))
                            BorderedButton(
                                onClick = { confirmReset = true },
                                icon = Icons.Outlined.DeleteOutline,
                                enabled = state.phase is Rootfs.Phase.Ready && !state.installing && !backupBusy && projectImportBusy == null,
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SurfaceRaised,
                                    contentColor = Danger,
                                ),
                            ) {
                                Text(stringResource(R.string.ui_remove_debian))
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmReset) {
        AppDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.ui_remove_debian_15f6005)) },
            text = { Text(stringResource(R.string.ui_every_file_database_and_site)) },
            confirmButton = {
                DialogButton(
                    tone = DialogTone.DESTRUCTIVE,
                    onClick = { confirmReset = false; controller.reset() },
                    enabled = !backupBusy && !state.installing && projectImportBusy == null,
                ) {
                    Text(stringResource(R.string.ui_remove))
                }
            },
            dismissButton = {
                DialogButton(tone = DialogTone.SECONDARY, onClick = { confirmReset = false }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }

    if (showChangelog) {
        AppDialog(
            bodyScrolls = true,
            onDismissRequest = { showChangelog = false },
            title = { Text(stringResource(R.string.ui_changelog)) },
            text = {
                Column {
                    if (changelogLoading) {
                        Text(
                            stringResource(R.string.ui_fetching_the_latest_changelog),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    SelectionContainer {
                        Text(
                            changelog.ifBlank { stringResource(R.string.ui_no_changelog_yet) },
                            modifier = Modifier
                                .heightIn(max = 460.dp)
                                .verticalScroll(rememberScrollState()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            },
            confirmButton = {
                DialogButton(onClick = { showChangelog = false }) {
                    Text(stringResource(R.string.ui_close))
                }
            },
        )
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsIndex(onSelect: (SettingsPage) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val columns = if (maxWidth >= 680.dp * density.fontScale.coerceAtLeast(1f)) 2 else 1
        val gapPx = with(density) { 12.dp.roundToPx() }
        val width = Modifier.width(with(density) { ((constraints.maxWidth - gapPx * (columns - 1)) / columns).toDp() })
        FlowRow(
            maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsGroup(stringResource(R.string.ui_system), listOf(SettingsPage.DEVICE, SettingsPage.SERVER, SettingsPage.WEB), onSelect, width)
            SettingsGroup(stringResource(R.string.ui_data), listOf(SettingsPage.BACKUPS), onSelect, width)
            SettingsGroup(stringResource(R.string.ui_remote_access), listOf(SettingsPage.SSH, SettingsPage.MCP), onSelect, width)
            SettingsGroup(stringResource(R.string.ui_application), listOf(SettingsPage.APPEARANCE, SettingsPage.LANGUAGE, SettingsPage.UPDATES, SettingsPage.ABOUT), onSelect, width)
            SettingsGroup(stringResource(R.string.ui_maintenance), listOf(SettingsPage.DEBIAN), onSelect, width)
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    pages: List<SettingsPage>,
    onSelect: (SettingsPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader(title)
        Panel {
            pages.forEachIndexed { index, page ->
                if (index > 0) HorizontalDivider(color = Line)
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable(role = Role.Button) { onSelect(page) }
                        .heightIn(min = 56.dp)
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(page.icon, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(page.title), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(stringResource(page.description), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }
    }
}

private fun copy(context: Context, text: String, label: String = "AndroidVPS") {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun ToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    description: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .semantics { contentDescription = description }
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AccentInk,
                checkedTrackColor = Accent,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceRaised,
            ),
        )
    }
}
