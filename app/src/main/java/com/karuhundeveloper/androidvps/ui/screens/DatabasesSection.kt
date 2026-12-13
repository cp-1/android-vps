package com.karuhundeveloper.androidvps.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.MariaDbPoint
import com.karuhundeveloper.androidvps.core.MariaDbPreview
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.AppDialog
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.ScreenTitle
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

internal enum class DatabasePage { LIST, DETAIL, TABLE, CREATE, RECOVERY }

internal data class DatabaseRoute(
    val page: DatabasePage = DatabasePage.LIST,
    val database: String = "",
    val table: String = "",
) {
    val parent: DatabaseRoute? get() = when (page) {
        DatabasePage.LIST -> null
        DatabasePage.TABLE -> DatabaseRoute(DatabasePage.DETAIL, database)
        else -> DatabaseRoute()
    }

    val key get() = "${page.name}:${database.length}:$database:$table"

    companion object {
        val Saver = listSaver<DatabaseRoute, String>(
            save = { listOf(it.page.name, it.database, it.table) },
            restore = { values ->
                DatabasePage.entries.firstOrNull { it.name == values.getOrNull(0) }
                    ?.let { DatabaseRoute(it, values.getOrNull(1).orEmpty(), values.getOrNull(2).orEmpty()) }
            },
        )
    }
}

@Composable
internal fun DatabasesSection(
    state: ServerState,
    controller: ServerController,
    route: DatabaseRoute,
    onOpen: (DatabaseRoute) -> Unit,
) {
    val databases by controller.databases.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val ready = databases.installed && databases.configured && databases.running
    val tcpPort = state.ports.getValue(ServicePort.MARIADB)
    val mariadb = state.services.firstOrNull { it.id == "mariadb" }
    val database = route.database
    val table = route.table
    var dropTarget by remember { mutableStateOf<String?>(null) }
    var restoreTarget by remember { mutableStateOf<MariaDbPoint?>(null) }
    var writersStopped by remember(dropTarget) { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember {
        mutableStateOf(if (route.page == DatabasePage.CREATE) controller.databases.generatePassword() else "")
    }
    var tables by remember { mutableStateOf<List<String>>(emptyList()) }
    var preview by remember { mutableStateOf<MariaDbPreview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadedTables by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(mariadb?.status) { controller.databases.refresh() }
    LaunchedEffect(ready, database, table, refresh) {
        if (!ready || (route.page != DatabasePage.DETAIL && route.page != DatabasePage.TABLE)) return@LaunchedEffect
        loading = true
        error = null
        try {
            if (route.page == DatabasePage.DETAIL) {
                tables = controller.databases.tables(database)
                loadedTables = true
            } else preview = controller.databases.preview(database, table)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: context.getString(R.string.ui_could_not_read_mariadb)
        } finally {
            loading = false
        }
    }

    // Wait for real rows before recreating the saved list. A short loading-only list
    // would clamp the saved index after returning from a table sample.
    if (route.page == DatabasePage.DETAIL && ready && !loadedTables && loading) {
        Column(Modifier.fillMaxSize().padding(PageSpacing.Content),
            verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap)) {
            ScreenTitle(database, stringResource(R.string.ui_read_only_up_to_200), maxTitleLines = 2)
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PageSpacing.Content,
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        item(key = "heading") {
            when (route.page) {
                DatabasePage.LIST -> ServicePageHeading(ServicesPage.DATABASES)
                DatabasePage.CREATE -> ScreenTitle(stringResource(R.string.ui_create_database),
                    stringResource(R.string.ui_reachable_from_this_phone_at, tcpPort.toString()))
                DatabasePage.RECOVERY -> ScreenTitle(stringResource(R.string.ui_recovery), stringResource(R.string.database_recovery_storage))
                DatabasePage.DETAIL -> ScreenTitle(database, stringResource(R.string.ui_read_only_up_to_200), maxTitleLines = 2)
                DatabasePage.TABLE -> ScreenTitle(table, stringResource(R.string.db_table_page_description, database), maxTitleLines = 2)
            }
        }
        if (databases.busy || databases.error != null || databases.message != null) {
            item(key = "operation") {
                Panel {
                    if (databases.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    databases.error?.let { Text(it, color = Danger) }
                    databases.message?.let { Text(it, color = Success) }
                }
            }
        }
        when (route.page) {
            DatabasePage.LIST -> {
                item { DatabaseStatus(state, controller) }
                item {
                    Panel {
                        ActionRow {
                            ActionButton(stringResource(R.string.ui_create_database), Icons.Outlined.Add,
                                enabled = ready && !databases.busy) { onOpen(DatabaseRoute(DatabasePage.CREATE)) }
                            ActionButton(stringResource(R.string.ui_recovery), Icons.Outlined.Save) {
                                onOpen(DatabaseRoute(DatabasePage.RECOVERY))
                            }
                            ActionButton(stringResource(R.string.ui_refresh), Icons.Outlined.Refresh, enabled = !databases.busy) {
                                scope.launch { controller.databases.refresh() }
                            }
                        }
                    }
                }
                if (ready) {
                    if (databases.databases.isEmpty()) {
                        item { Panel { Text(stringResource(if (databases.busy) R.string.ui_loading else R.string.ui_no_application_databases_yet)) } }
                    }
                    items(databases.databases, key = { "db:$it" }) { dbName ->
                        DatabaseListRow(dbName, table = false, enabled = !databases.busy) {
                            onOpen(DatabaseRoute(DatabasePage.DETAIL, dbName))
                        }
                    }
                }
            }
            DatabasePage.CREATE -> item {
                Panel(verticalSpace = PageSpacing.Gap) {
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
                                    onOpen(DatabaseRoute())
                                }
                            }
                        },
                        enabled = ready && !databases.busy && name.isNotBlank() && password.length >= 8,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
                    ) {
                        Text(stringResource(R.string.ui_create_database))
                    }
                }
            }
            DatabasePage.RECOVERY -> {
                if (databases.recoveryPoints.isEmpty()) item {
                    Panel { Text(stringResource(R.string.ui_no_recovery_points_yet), color = TextSecondary) }
                }
                items(databases.recoveryPoints, key = { "point:${it.id}" }) { point ->
                    val exists = databases.databases.any { it.equals(point.database, ignoreCase = true) }
                    Panel {
                        Text(point.database, style = MaterialTheme.typography.titleMedium)
                        Text(DateFormat.getDateTimeInstance().format(Date(point.createdAt)) + " · " + bytes(point.bytes),
                            color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        if (exists) Text(stringResource(R.string.ui_database_already_exists), color = TextSecondary)
                        ActionButton(stringResource(R.string.ui_restore), enabled = ready && !databases.busy && !exists) {
                            restoreTarget = point
                        }
                    }
                }
            }
            DatabasePage.DETAIL, DatabasePage.TABLE -> {
                if (!ready) item { DatabaseStatus(state, controller) }
                if (ready && route.page == DatabasePage.DETAIL) {
                    item(key = "actions") {
                        val credentials = databases.credentials.firstOrNull { it.name == database }
                        val exists = databases.databases.any { it == database }
                        Panel {
                            if (credentials != null) Text(
                                stringResource(R.string.ui_user_1_s_host_2, credentials.user, credentials.host, credentials.port.toString()),
                                color = TextSecondary,
                            ) else Text(stringResource(R.string.ui_created_outside_the_app_credentials), color = TextSecondary)
                            ActionRow {
                                if (credentials != null) ActionButton(stringResource(R.string.ui_copy_url), Icons.Outlined.ContentCopy) {
                                    copyText(context, credentials.url)
                                }
                                ActionButton(stringResource(R.string.ui_save_recovery_point), Icons.Outlined.Save,
                                    enabled = exists && !databases.busy) { scope.launch { controller.databases.checkpoint(database) } }
                                ActionButton(stringResource(R.string.ui_drop), enabled = exists && !databases.busy, color = Danger) {
                                    dropTarget = database
                                }
                                ActionButton(stringResource(R.string.ui_refresh), Icons.Outlined.Refresh, enabled = !loading) { refresh++ }
                            }
                        }
                    }
                }
                if (ready) {
                    val failure = error
                    when {
                        loading && route.page == DatabasePage.TABLE -> item {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        failure != null -> item {
                            Panel {
                                Text(failure, color = Danger)
                                ActionButton(stringResource(R.string.ui_refresh), Icons.Outlined.Refresh) { refresh++ }
                            }
                        }
                        route.page == DatabasePage.DETAIL -> {
                            if (tables.isEmpty()) item { Panel { Text(stringResource(R.string.ui_no_base_tables_found)) } }
                            items(tables, key = { "table:$it" }) { tableName ->
                                DatabaseListRow(tableName, table = true) {
                                    onOpen(DatabaseRoute(DatabasePage.TABLE, database, tableName))
                                }
                            }
                        }
                        else -> preview?.let { sample -> item { DatabaseSample(sample) } }
                    }
                }
            }
        }
    }

    dropTarget?.let { target ->
        AppDialog(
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
                        scope.launch {
                            controller.databases.drop(target)
                            onOpen(DatabaseRoute(DatabasePage.RECOVERY))
                        }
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
        )
    }
    restoreTarget?.let { point ->
        AppDialog(
            onDismissRequest = { restoreTarget = null },
            title = { Text(stringResource(R.string.ui_restore_1_s, (point.database).toString())) },
            text = { Text(stringResource(R.string.ui_the_database_will_be_recreated)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreTarget = null
                        scope.launch { controller.databases.restore(point.id) }
                    },
                    enabled = !databases.busy && databases.running &&
                        databases.databases.none { it.equals(point.database, ignoreCase = true) },
                ) { Text(stringResource(R.string.ui_restore)) }
            },
            dismissButton = { TextButton(onClick = { restoreTarget = null }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}

@Composable
private fun DatabaseListRow(
    label: String,
    table: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Panel(Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
        ) {
            Icon(if (table) Icons.Outlined.TableChart else Icons.Outlined.Storage, null, tint = Accent)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(if (table) R.string.db_open_table_sample else R.string.ui_browse_tables),
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = TextSecondary)
        }
    }
}

@Composable
private fun DatabaseSample(sample: MariaDbPreview) {
    Panel(verticalSpace = PageSpacing.Gap) {
        Text(stringResource(R.string.ui_read_only_sample_up_to), color = TextSecondary)
        if (sample.rows.isEmpty()) Text(stringResource(R.string.ui_the_table_has_no_rows))
        val cellStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        SelectionContainer {
            Column(Modifier.horizontalScroll(rememberScrollState()).clip(MaterialTheme.shapes.small)) {
                Row(Modifier.background(SurfaceRaised)) {
                    sample.columns.forEach { heading ->
                        Text(heading, Modifier.width(156.dp).padding(8.dp), style = MaterialTheme.typography.titleSmall,
                            color = Accent, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                sample.rows.forEachIndexed { index, row ->
                    HorizontalDivider(Modifier.width(156.dp * sample.columns.size), color = Line.copy(alpha = 0.4f))
                    Row(if (index % 2 == 0) Modifier else Modifier.background(SurfaceRaised)) {
                        sample.columns.indices.forEach { column ->
                            val cell = row.getOrNull(column)?.replace("\n", "↵")?.replace("\r", "")?.replace("\t", "⇥")
                            Text(cell ?: "NULL", Modifier.width(156.dp).padding(8.dp), style = cellStyle,
                                color = if (cell == null) TextSecondary else TextPrimary, maxLines = 3,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DatabaseStatus(state: ServerState, controller: ServerController) {
    val databases by controller.databases.state.collectAsStateWithLifecycle()
    val mariadb = state.services.firstOrNull { it.id == "mariadb" }
    var editPort by remember { mutableStateOf(false) }
    var repairError by remember { mutableStateOf<String?>(null) }
    val runtimeBusy by controller.runtimes.busy.collectAsStateWithLifecycle()
    val runtimeLog by controller.runtimes.log.collectAsStateWithLifecycle()
    val tcpPort = state.ports.getValue(ServicePort.MARIADB)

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
        shape = MaterialTheme.shapes.medium,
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

