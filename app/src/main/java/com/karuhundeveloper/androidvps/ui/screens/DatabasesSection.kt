package com.karuhundeveloper.androidvps.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.DatabaseCredentials
import com.karuhundeveloper.androidvps.core.MariaDbPoint
import com.karuhundeveloper.androidvps.core.MariaDbPreview
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.Divider
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.SectionHeader
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.bytes
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Success
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun DatabasesSection(state: ServerState, controller: ServerController) {
    val databases by controller.databases.state.collectAsStateWithLifecycle()
    val mariadb = state.services.firstOrNull { it.id == "mariadb" }
    var showDialog by remember { mutableStateOf(false) }
    var editPort by remember { mutableStateOf(false) }
    var repairError by remember { mutableStateOf<String?>(null) }
    val runtimeBusy by controller.runtimes.busy.collectAsStateWithLifecycle()
    val runtimeLog by controller.runtimes.log.collectAsStateWithLifecycle()
    val tcpPort = state.ports.getValue(ServicePort.MARIADB)

    LaunchedEffect(mariadb?.status) {
        controller.databases.refresh()
    }

    SectionHeader(stringResource(R.string.ui_databases))
    Panel(featured = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MariaDB", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    when {
                        !databases.installed -> stringResource(R.string.ui_install_mariadb_from_services_runtimes)
                        mariadb?.status == SvcStatus.RUNNING ->
                            stringResource(R.string.ui_listening_on_127_0_0, (tcpPort).toString())
                        else -> stringResource(R.string.ui_installed_but_not_running_start)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            StatusPill(mariadb?.status ?: SvcStatus.STOPPED)
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { showDialog = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = databases.installed && databases.configured && mariadb?.status == SvcStatus.RUNNING,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
        ) {
            Icon(Icons.Outlined.Storage, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.ui_manage_databases))
        }
        if (databases.installed) {
            ActionButton(stringResource(R.string.ui_edit_mariadb_port), Icons.Outlined.Edit) { editPort = true }
        }
        if (databases.installed && !databases.configured) {
            Text(
                stringResource(R.string.ui_the_app_login_is_missing),
                style = MaterialTheme.typography.bodySmall, color = TextSecondary,
            )
            ActionButton(
                stringResource(R.string.ui_repair_app_login), Icons.Outlined.Build,
                enabled = runtimeBusy == null && mariadb?.status != SvcStatus.RUNNING && mariadb?.status != SvcStatus.STARTING,
            ) { repairError = controller.repairMariaDbLogin() }
            repairError?.let { Text(it, color = Danger) }
            if (runtimeBusy == "mariadb:repair") {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (runtimeLog.lastOrNull()?.contains("MariaDB repair failed") == true) {
                Text(stringResource(R.string.ui_repair_failed_see_the_runtimes), color = Danger)
            }
        }
    }

    if (editPort) {
        EditListenerDialog(
            title = "MariaDB",
            current = tcpPort,
            note = stringResource(R.string.ui_stop_mariadb_save_the_port),
            onDismiss = { editPort = false },
            onSave = { controller.changePort(ServicePort.MARIADB, it) },
        )
    }
    if (showDialog) {
        DatabaseDialog(controller, tcpPort) { showDialog = false }
    }
}

@Composable
private fun DatabaseDialog(controller: ServerController, tcpPort: Int, onDismiss: () -> Unit) {
    val databases by controller.databases.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf(controller.databases.generatePassword()) }
    var dropTarget by remember { mutableStateOf<String?>(null) }
    var previewTarget by remember { mutableStateOf<String?>(null) }
    var restoreTarget by remember { mutableStateOf<MariaDbPoint?>(null) }
    var tab by remember { mutableStateOf(0) }
    var writersStopped by remember(dropTarget) { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        controller.databases.refresh()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_mariadb_databases)) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.ui_reachable_from_this_phone_at, (tcpPort).toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )

                databases.error?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger)
                }
                databases.message?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Success)
                }
                if (databases.busy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Accent,
                        trackColor = TextSecondary.copy(alpha = 0.15f),
                    )
                }

                ActionRow {
                    listOf(stringResource(R.string.ui_databases), stringResource(R.string.ui_create), stringResource(R.string.ui_recovery)).forEachIndexed { index, label ->
                        FilterChip(selected = tab == index, onClick = { tab = index }, label = { Text(label) })
                    }
                }
                when (tab) {
                    0 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.ui_databases),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { scope.launch { controller.databases.refresh() } },
                                enabled = !databases.busy,
                            ) {
                                Text(stringResource(R.string.ui_refresh), color = Accent)
                            }
                        }

                        if (databases.databases.isEmpty()) {
                            Text(
                                if (databases.busy) stringResource(R.string.ui_loading) else stringResource(R.string.ui_no_application_databases_yet),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        } else {
                            databases.databases.forEach { dbName ->
                                val credentials = databases.credentials.firstOrNull { it.name == dbName }
                                DatabaseRow(
                                    name = dbName,
                                    credentials = credentials,
                                    busy = databases.busy,
                                    onCopy = { copyText(context, it) },
                                    onBrowse = { previewTarget = dbName },
                                    onCheckpoint = { scope.launch { controller.databases.checkpoint(dbName) } },
                                    onDrop = { dropTarget = dbName },
                                )
                            }
                        }
                    }
                    1 -> {
                        DbField(stringResource(R.string.ui_database_name), name, { name = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(32) }, "app_db")
                        DbField(
                            stringResource(R.string.ui_user),
                            user,
                            { user = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(32) },
                            stringResource(R.string.ui_app_user_blank_derive_from),
                        )
                        DbField(stringResource(R.string.ui_password), password, { password = it.take(64) }, stringResource(R.string.ui_at_least_8_characters))
                        ActionRow {
                            ActionButton(stringResource(R.string.ui_new_password), Icons.Outlined.VpnKey) {
                                password = controller.databases.generatePassword()
                            }
                            ActionButton(stringResource(R.string.ui_copy_url), Icons.Outlined.ContentCopy, color = TextSecondary) {
                                copyText(context, "mysql://${user.ifBlank { "user" }}:$password@127.0.0.1:$tcpPort/${name.ifBlank { "db" }}")
                            }
                        }
                        Button(
                            onClick = {
                                val dbName = name.trim()
                                val dbUser = user.trim().ifBlank {
                                    dbName.lowercase().replace(Regex("[^a-z0-9_]"), "_").take(24) + "_user"
                                }
                                scope.launch {
                                    val failure = controller.databases.create(dbName, dbUser, password)
                                    if (failure == null) {
                                        name = ""
                                        user = ""
                                        password = controller.databases.generatePassword()
                                        tab = 0
                                    }
                                }
                            },
                            enabled = !databases.busy && name.isNotBlank() && password.length >= 8,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
                        ) {
                            Text(stringResource(R.string.ui_create_database))
                        }
                    }
                    2 -> {
                        Text(
                            stringResource(R.string.database_recovery_storage),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        if (databases.recoveryPoints.isEmpty()) {
                            Text(stringResource(R.string.ui_no_recovery_points_yet), color = TextSecondary)
                        }
                        databases.recoveryPoints.forEach { point ->
                            val exists = databases.databases.any { it.equals(point.database, ignoreCase = true) }
                            Column {
                                Text(point.database, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    DateFormat.getDateTimeInstance().format(Date(point.createdAt)) + " · " + bytes(point.bytes),
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                if (exists) Text(stringResource(R.string.ui_database_already_exists), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                OutlinedButton(
                                    onClick = { restoreTarget = point },
                                    enabled = !databases.busy && databases.running && !exists,
                                ) { Text(stringResource(R.string.ui_restore)) }
                                Divider()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.ui_close), color = Accent)
            }
        },
        containerColor = SurfaceRaised,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
    )

    dropTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { dropTarget = null },
            title = { Text(stringResource(R.string.ui_drop_1_s, (target).toString())) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(R.string.database_recovery_before_drop),
                    )
                    TextButton(onClick = { writersStopped = !writersStopped }) {
                        Text(if (writersStopped) stringResource(R.string.ui_writers_paused) else stringResource(R.string.ui_confirm_writers_are_paused))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dropTarget = null
                        tab = 2
                        scope.launch { controller.databases.drop(target) }
                    },
                    enabled = writersStopped && !databases.busy,
                ) {
                    Text(stringResource(R.string.ui_save_point_and_drop), color = if (writersStopped) Danger else TextSecondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { dropTarget = null }) {
                    Text(stringResource(R.string.ui_cancel), color = TextSecondary)
                }
            },
            containerColor = SurfaceRaised,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
        )
    }
    restoreTarget?.let { point ->
        AlertDialog(
            onDismissRequest = { restoreTarget = null },
            title = { Text(stringResource(R.string.ui_restore_1_s, (point.database).toString())) },
            text = { Text(stringResource(R.string.ui_the_database_will_be_recreated)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreTarget = null
                        scope.launch { controller.databases.restore(point.id) }
                    },
                    enabled = !databases.busy && databases.running,
                ) { Text(stringResource(R.string.ui_restore)) }
            },
            dismissButton = { TextButton(onClick = { restoreTarget = null }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
    previewTarget?.let { database ->
        DatabaseBrowser(database, controller) { previewTarget = null }
    }

}

@Composable
private fun DatabaseRow(
    name: String,
    credentials: DatabaseCredentials?,
    busy: Boolean,
    onCopy: (String) -> Unit,
    onBrowse: () -> Unit,
    onCheckpoint: () -> Unit,
    onDrop: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDrop, enabled = !busy) {
                Text(stringResource(R.string.ui_drop), color = Danger)
            }
        }
        ActionRow {
            ActionButton(stringResource(R.string.ui_browse_tables), Icons.Outlined.TableChart, enabled = !busy, onClick = onBrowse)
            ActionButton(stringResource(R.string.ui_save_recovery_point), Icons.Outlined.Save, enabled = !busy, onClick = onCheckpoint)
        }
        if (credentials != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ui_user_1_s_host_2, (credentials.user).toString(), (credentials.host).toString(), (credentials.port).toString()),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onCopy(credentials.url) }) {
                    Text(stringResource(R.string.ui_copy), color = Accent)
                }
            }
        } else {
            Text(
                stringResource(R.string.ui_created_outside_the_app_credentials),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Divider()
    }
}

@Composable
private fun DbField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label, color = TextSecondary) },
        placeholder = { Text(placeholder, color = TextSecondary) },
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent,
            unfocusedBorderColor = Line,
            focusedContainerColor = SurfaceRaised,
            unfocusedContainerColor = SurfaceRaised,
            cursorColor = Accent,
        ),
    )
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    val clip = ClipData.newPlainText("AndroidVPS", text)
    clip.description.extras = PersistableBundle().apply {
        putBoolean("android.content.extra.IS_SENSITIVE", true)
    }
    clipboard.setPrimaryClip(clip)
}

@Composable
private fun DatabaseBrowser(database: String, controller: ServerController, onClose: () -> Unit) {
    val context = LocalContext.current
    var tables by remember(database) { mutableStateOf<List<String>>(emptyList()) }
    var selected by remember(database) { mutableStateOf<String?>(null) }
    var preview by remember(database) { mutableStateOf<MariaDbPreview?>(null) }
    var loading by remember(database) { mutableStateOf(true) }
    var error by remember(database) { mutableStateOf<String?>(null) }

    LaunchedEffect(database, selected) {
        val table = selected
        preview = null
        loading = true
        error = null
        try {
            if (table == null) tables = controller.databases.tables(database)
            else preview = controller.databases.preview(database, table)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: context.getString(R.string.ui_could_not_read_mariadb)
        } finally {
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (selected != null) selected = null else onClose() },
        title = { Text(selected ?: database) },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    if (selected == null) stringResource(R.string.ui_read_only_up_to_200)
                    else stringResource(R.string.ui_read_only_sample_up_to),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                val failure = error
                when {
                    loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    failure != null -> Text(failure, color = Danger)
                    selected == null -> {
                        if (tables.isEmpty()) Text(stringResource(R.string.ui_no_base_tables_found))
                        tables.forEach { table ->
                            TextButton(
                                onClick = { selected = table },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(table) }
                        }
                    }
                    else -> preview?.let { sample ->
                        if (sample.rows.isEmpty()) Text(stringResource(R.string.ui_the_table_has_no_rows))
                        SelectionContainer {
                            Column(Modifier.horizontalScroll(rememberScrollState())) {
                                val cellStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                                Text(sample.columns.joinToString("  |  "), style = cellStyle, color = Accent)
                                sample.rows.forEach { row ->
                                    Text(
                                        row.joinToString("  |  ") {
                                            it?.replace("\n", "↵")?.replace("\r", "")?.replace("\t", "⇥") ?: "NULL"
                                        },
                                        style = cellStyle,
                                        color = TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (selected != null) selected = null else onClose() }) {
                Text(if (selected != null) stringResource(R.string.ui_back_to_tables) else stringResource(R.string.ui_close))
            }
        },
    )
}
