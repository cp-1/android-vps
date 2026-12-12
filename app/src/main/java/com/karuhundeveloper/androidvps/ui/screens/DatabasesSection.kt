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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.core.DatabaseCredentials
import com.karuhundeveloper.androidvps.core.MariaDbPoint
import com.karuhundeveloper.androidvps.core.MariaDbPreview
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.Divider
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.SectionHeader
import com.karuhundeveloper.androidvps.ui.bytes
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Success
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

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

    SectionHeader("Databases")
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MariaDB", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    when {
                        !databases.installed -> "Install MariaDB from Services → Runtimes."
                        mariadb?.status == SvcStatus.RUNNING ->
                            "Listening on 127.0.0.1:$tcpPort. Databases are not exposed by the tunnel."
                        else -> "Installed but not running. Start it in Services → Processes."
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
            enabled = databases.installed && databases.configured && mariadb?.status == SvcStatus.RUNNING,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
        ) {
            Text("Manage databases")
        }
        if (databases.installed) {
            TextButton(onClick = { editPort = true }) { Text("Edit MariaDB port") }
        }
        if (databases.installed && !databases.configured) {
            Text(
                "The app login is missing. Stop MariaDB first, then repair the app login without removing the database.",
                style = MaterialTheme.typography.bodySmall, color = TextSecondary,
            )
            TextButton(
                onClick = { repairError = controller.repairMariaDbLogin() },
                enabled = runtimeBusy == null && mariadb?.status != SvcStatus.RUNNING && mariadb?.status != SvcStatus.STARTING,
            ) { Text("Repair app login") }
            repairError?.let { Text(it, color = Danger) }
            if (runtimeBusy == "mariadb:repair") {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else if (runtimeLog.lastOrNull()?.contains("MariaDB repair failed") == true) {
                Text("Repair failed. See the Runtimes log for the reason.", color = Danger)
            }
        }
    }

    if (editPort) {
        EditListenerDialog(
            title = "MariaDB",
            current = tcpPort,
            note = "Stop MariaDB, save the port, then start it again. Existing tables are unchanged.",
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
        title = { Text("MariaDB databases") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Reachable from this phone at 127.0.0.1:$tcpPort. The database stays off the tunnel.",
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

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("Databases", "Create", "Recovery").forEachIndexed { index, label ->
                        FilterChip(selected = tab == index, onClick = { tab = index }, label = { Text(label) })
                    }
                }
                when (tab) {
                    0 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Databases",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { scope.launch { controller.databases.refresh() } },
                                enabled = !databases.busy,
                            ) {
                                Text("Refresh", color = Accent)
                            }
                        }

                        if (databases.databases.isEmpty()) {
                            Text(
                                if (databases.busy) "Loading…" else "No application databases yet.",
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
                        DbField("Database name", name, { name = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(32) }, "app_db")
                        DbField(
                            "User",
                            user,
                            { user = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(32) },
                            "app_user (blank = derive from name)",
                        )
                        DbField("Password", password, { password = it.take(64) }, "At least 8 characters")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { password = controller.databases.generatePassword() }) {
                                Text("New password", color = Accent)
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = { copyText(context, "mysql://${user.ifBlank { "user" }}:$password@127.0.0.1:$tcpPort/${name.ifBlank { "db" }}") },
                            ) {
                                Text("Copy URL", color = TextSecondary)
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
                            Text("Create database")
                        }
                    }
                    2 -> {
                        Text(
                            "Recovery points stay in private app storage, not an external backup. " +
                                "Restore only recreates a missing database; it never overwrites an existing one.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        if (databases.recoveryPoints.isEmpty()) {
                            Text("No recovery points yet.", color = TextSecondary)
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
                                if (exists) Text("Database already exists.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                OutlinedButton(
                                    onClick = { restoreTarget = point },
                                    enabled = !databases.busy && databases.running && !exists,
                                ) { Text("Restore") }
                                Divider()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Accent)
            }
        },
        containerColor = SurfaceRaised,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
    )

    dropTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { dropTarget = null },
            title = { Text("Drop $target?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "A recovery point is saved before deletion. If it fails, nothing is deleted. " +
                            "The existing user and grants are kept. Pause project services and other writers first.",
                    )
                    TextButton(onClick = { writersStopped = !writersStopped }) {
                        Text(if (writersStopped) "✓ Writers paused" else "Confirm writers are paused")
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
                    Text("Save point and drop", color = if (writersStopped) Danger else TextSecondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { dropTarget = null }) {
                    Text("Cancel", color = TextSecondary)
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
            title = { Text("Restore ${point.database}?") },
            text = { Text("The database will be recreated from this recovery point. It will not replace an existing database. Keep its project services paused until you verify the result.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreTarget = null
                        scope.launch { controller.databases.restore(point.id) }
                    },
                    enabled = !databases.busy && databases.running,
                ) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { restoreTarget = null }) { Text("Cancel") } },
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
                Text("Drop", color = Danger)
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = onBrowse, enabled = !busy) { Text("Browse tables") }
            TextButton(onClick = onCheckpoint, enabled = !busy) { Text("Save recovery point") }
        }
        if (credentials != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "user ${credentials.user} · host ${credentials.host}:${credentials.port}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onCopy(credentials.url) }) {
                    Text("Copy", color = Accent)
                }
            }
        } else {
            Text(
                "Created outside the app; credentials are not stored.",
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
            error = e.message ?: "Could not read MariaDB."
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
                    if (selected == null) "Read-only · up to 200 base tables"
                    else "Read-only sample · up to 25 rows, 12 columns and 160 characters per text cell",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                val failure = error
                when {
                    loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    failure != null -> Text(failure, color = Danger)
                    selected == null -> {
                        if (tables.isEmpty()) Text("No base tables found.")
                        tables.forEach { table ->
                            TextButton(
                                onClick = { selected = table },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(table) }
                        }
                    }
                    else -> preview?.let { sample ->
                        if (sample.rows.isEmpty()) Text("The table has no rows.")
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
                Text(if (selected != null) "Back to tables" else "Close")
            }
        },
    )
}
