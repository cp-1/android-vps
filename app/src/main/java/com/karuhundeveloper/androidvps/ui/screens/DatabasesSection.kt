package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Restore
import com.karuhundeveloper.androidvps.ui.BorderedButton
import com.karuhundeveloper.androidvps.ui.BorderedIconButton
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import com.karuhundeveloper.androidvps.ui.AdaptivePair
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.AppDialog
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.PrimaryButton
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.SectionHeader
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.bytes
import com.karuhundeveloper.androidvps.ui.theme.Accent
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
    val notice by controller.databases.notice.collectAsStateWithLifecycle()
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
    var filter by rememberSaveable { mutableStateOf("") }
    var gridOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }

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

    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val largeText = LocalDensity.current.fontScale >= 1.25f
        val grid = gridOverride ?: (maxWidth >= 640.dp && !largeText)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
            if (databases.busy) {
                item(key = "operation-progress") {
                    Panel(verticalSpace = PageSpacing.Gap) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(stringResource(R.string.ui_loading), color = TextSecondary)
                    }
                }
            }
            notice?.let { event ->
                item(key = "operation-notice") {
                    Panel(verticalSpace = PageSpacing.Gap) {
                        Text(event.text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.bodyMedium, color = if (event.isError) Danger else Success)
                        if (event.isError) {
                            ActionButton(stringResource(R.string.ui_close), Icons.Outlined.Close) {
                                controller.databases.dismissNotice(event.id)
                            }
                        }
                    }
                }
            }
            when (route.page) {
                DatabasePage.LIST -> {
                    item { DatabaseStatus(state, controller) }
                    item(key = "database-tools") {
                        Panel(verticalSpace = PageSpacing.Gap) {
                            if (ready) {
                                PrimaryButton(
                                    text = stringResource(R.string.ui_create_database),
                                    icon = Icons.Outlined.Add,
                                    enabled = !databases.busy,
                                ) { onOpen(DatabaseRoute(DatabasePage.CREATE)) }
                            }
                            ActionRow(columns = 2) {
                                ActionButton(stringResource(R.string.ui_recovery), Icons.Outlined.Save) {
                                    onOpen(DatabaseRoute(DatabasePage.RECOVERY))
                                }
                                ActionButton(stringResource(R.string.ui_refresh), Icons.Outlined.Refresh, enabled = !databases.busy) {
                                    scope.launch { controller.databases.refresh(reportErrors = true) }
                                }
                            }
                        }
                    }
                    if (ready) {
                        if (databases.databases.isEmpty()) {
                            item {
                                Panel {
                                    Text(stringResource(if (databases.busy) R.string.ui_loading else R.string.ui_no_application_databases_yet))
                                }
                            }
                        } else {
                            item(key = "database-filter") { DatabaseNameFilter(filter) { filter = it } }
                        }
                        val visible = databases.databases.filter { it.contains(filter.trim(), ignoreCase = true) }
                        if (databases.databases.isNotEmpty() && visible.isEmpty()) {
                            item { Panel { Text(stringResource(R.string.db_filter_no_matches), color = TextSecondary) } }
                        }
                        items(visible, key = { "db:$it" }) { dbName ->
                            DatabaseListRow(dbName, table = false, enabled = !databases.busy) {
                                onOpen(DatabaseRoute(DatabasePage.DETAIL, dbName))
                            }
                        }
                    }
                }
                DatabasePage.CREATE -> {
                    if (!ready) item(key = "create-status") { DatabaseStatus(state, controller) }
                    item(key = "database-form") {
                        Panel(verticalSpace = PageSpacing.Gap) {
                            DbField(
                                label = stringResource(R.string.ui_database_name),
                                value = name,
                                onChange = { name = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(32) },
                                placeholder = "app_db",
                            )
                            DbField(
                                label = stringResource(R.string.ui_user),
                                value = user,
                                onChange = { user = it.filter { c -> c.isLetterOrDigit() || c == '_' }.take(32) },
                                helper = stringResource(R.string.ui_app_user_blank_derive_from),
                            )
                            DbField(
                                label = stringResource(R.string.ui_password),
                                value = password,
                                onChange = { password = it.take(64) },
                                helper = stringResource(R.string.ui_at_least_8_characters),
                                isPassword = true,
                            )
                            ActionButton(stringResource(R.string.ui_new_password), Icons.Outlined.VpnKey, enabled = !databases.busy) {
                                password = controller.databases.generatePassword()
                            }
                            PrimaryButton(
                                text = stringResource(R.string.ui_create_database),
                                icon = Icons.Outlined.Add,
                                enabled = ready && !databases.busy && name.isNotBlank() && password.length >= 8,
                            ) {
                                val dbName = name.trim()
                                val dbUser = user.trim().ifBlank {
                                    dbName.lowercase().replace(Regex("[^a-z0-9_]"), "_").take(24) + "_user"
                                }
                                val chosenPassword = password
                                scope.launch {
                                    val failure = controller.databases.create(dbName, dbUser, chosenPassword)
                                    if (failure == null) {
                                        name = ""
                                        user = ""
                                        password = ""
                                        onOpen(DatabaseRoute())
                                    }
                                }
                            }
                        }
                    }
                }
                DatabasePage.RECOVERY -> {
                    if (!ready) item(key = "recovery-status") { DatabaseStatus(state, controller) }
                    if (databases.recoveryPoints.isEmpty()) item {
                        Panel { Text(stringResource(R.string.ui_no_recovery_points_yet), color = TextSecondary) }
                    }
                    items(databases.recoveryPoints, key = { "point:${it.id}" }) { point ->
                        val exists = databases.databases.any { it.equals(point.database, ignoreCase = true) }
                        Panel(verticalSpace = PageSpacing.Gap) {
                            SectionHeader(point.database)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(DateFormat.getDateTimeInstance().format(Date(point.createdAt)),
                                    color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                                Text(bytes(point.bytes), color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (exists) Text(stringResource(R.string.ui_database_already_exists), color = TextSecondary)
                            BorderedButton(
                                onClick = { restoreTarget = point },
                                icon = Icons.Outlined.Restore,
                                enabled = ready && !databases.busy && !exists,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text(stringResource(R.string.ui_restore)) }
                        }
                    }
                }
                DatabasePage.DETAIL, DatabasePage.TABLE -> {
                    if (!ready) item { DatabaseStatus(state, controller) }
                    if (ready && route.page == DatabasePage.DETAIL) {
                        item(key = "actions") {
                            val credentials = databases.credentials.firstOrNull { it.name == database }
                            val exists = databases.databases.any { it == database }
                            Panel(verticalSpace = PageSpacing.Gap) {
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
                                    ActionButton(stringResource(R.string.ui_refresh), Icons.Outlined.Refresh, enabled = !loading) { refresh++ }
                                }
                                HorizontalDivider(color = Line)
                                ActionButton(stringResource(R.string.ui_drop), Icons.Outlined.DeleteOutline, enabled = exists && !databases.busy, color = Danger) {
                                    dropTarget = database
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
                                item(key = "table-list-heading") { SectionHeader(stringResource(R.string.ui_browse_tables)) }
                                if (tables.isEmpty()) {
                                    item { Panel { Text(stringResource(R.string.ui_no_base_tables_found)) } }
                                } else {
                                    item(key = "table-filter") { DatabaseNameFilter(filter) { filter = it } }
                                }
                                val visible = tables.filter { it.contains(filter.trim(), ignoreCase = true) }
                                if (tables.isNotEmpty() && visible.isEmpty()) {
                                    item { Panel { Text(stringResource(R.string.db_filter_no_matches), color = TextSecondary) } }
                                }
                                items(visible, key = { "table:$it" }) { tableName ->
                                    DatabaseListRow(tableName, table = true) {
                                        onOpen(DatabaseRoute(DatabasePage.TABLE, database, tableName))
                                    }
                                }
                            }
                            else -> preview?.let { sample ->
                                item(key = "sample-tools") {
                                    Panel(verticalSpace = PageSpacing.Gap) {
                                        Text(stringResource(R.string.ui_read_only_sample_up_to), color = TextSecondary)
                                        if (sample.rows.isEmpty()) {
                                            Text(stringResource(R.string.ui_the_table_has_no_rows))
                                        } else {
                                            ActionButton(
                                                stringResource(if (grid) R.string.db_sample_view_cards else R.string.db_sample_view_grid),
                                                if (grid) Icons.Outlined.ViewList else Icons.Outlined.TableChart,
                                            ) { gridOverride = !grid }
                                            if (grid) Text(stringResource(R.string.db_sample_scroll_hint), color = TextSecondary)
                                        }
                                    }
                                }
                                if (sample.rows.isNotEmpty()) {
                                    if (grid) {
                                        item(key = "sample-grid") { DatabaseSampleGrid(sample) }
                                    } else {
                                        itemsIndexed(sample.rows, key = { index, _ -> "sample:$index" }) { index, row ->
                                            DatabaseSampleCard(index, sample.columns, row)
                                        }
                                    }
                                }
                            }
                        }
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
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                            value = writersStopped,
                            role = Role.Checkbox,
                            onValueChange = { writersStopped = it },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
                    ) {
                        Checkbox(checked = writersStopped, onCheckedChange = null)
                        Text(stringResource(R.string.ui_confirm_writers_are_paused), Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                DialogButton(
                    tone = DialogTone.DESTRUCTIVE,
                    onClick = {
                        dropTarget = null
                        scope.launch {
                            controller.databases.drop(target)
                            onOpen(DatabaseRoute(DatabasePage.RECOVERY))
                        }
                    },
                    enabled = writersStopped && !databases.busy,
                ) {
                    Text(stringResource(R.string.ui_save_point_and_drop))
                }
            },
            dismissButton = {
                DialogButton(tone = DialogTone.SECONDARY, onClick = { dropTarget = null }) {
                    Text(stringResource(R.string.ui_cancel))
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
                DialogButton(
                    onClick = {
                        restoreTarget = null
                        scope.launch { controller.databases.restore(point.id) }
                    },
                    enabled = !databases.busy && databases.running &&
                        databases.databases.none { it.equals(point.database, ignoreCase = true) },
                ) { Text(stringResource(R.string.ui_restore)) }
            },
            dismissButton = { DialogButton(tone = DialogTone.SECONDARY, onClick = { restoreTarget = null }) { Text(stringResource(R.string.ui_cancel)) } },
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
                Text(label, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(if (table) R.string.db_open_table_sample else R.string.ui_browse_tables),
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.Outlined.ChevronRight, null, tint = TextSecondary)
        }
    }
}

@Composable
private fun DatabaseNameFilter(value: String, onChange: (String) -> Unit) {
    val label = stringResource(R.string.files_filter)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.take(128)) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        )
    }
}

private fun sampleCell(value: String?): String =
    value?.replace("\n", "↵")?.replace("\r", "")?.replace("\t", "⇥") ?: "NULL"

@Composable
private fun DatabaseSampleCard(index: Int, headings: List<String>, row: List<String?>) {
    Panel(verticalSpace = PageSpacing.Gap) {
        SectionHeader(stringResource(R.string.db_sample_row, index + 1))
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap)) {
                headings.forEachIndexed { column, title ->
                    val value = row.getOrNull(column)
                    if (column > 0) HorizontalDivider(color = Line.copy(alpha = 0.45f))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                        Text(sampleCell(value), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            color = if (value == null) TextSecondary else TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun DatabaseSampleGrid(sample: MariaDbPreview) {
    val cellWidth = 168.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val cellStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
    Panel {
        SelectionContainer {
            Column(Modifier.horizontalScroll(rememberScrollState()).clip(MaterialTheme.shapes.small)) {
                Row(Modifier.background(SurfaceRaised)) {
                    sample.columns.forEach { heading ->
                        Text(heading, Modifier.width(cellWidth).padding(8.dp),
                            style = MaterialTheme.typography.titleSmall, color = Accent)
                    }
                }
                sample.rows.forEachIndexed { index, row ->
                    HorizontalDivider(Modifier.width(cellWidth * sample.columns.size), color = Line.copy(alpha = 0.4f))
                    Row(if (index % 2 == 0) Modifier else Modifier.background(SurfaceRaised)) {
                        sample.columns.indices.forEach { column ->
                            val value = row.getOrNull(column)
                            Text(sampleCell(value), Modifier.width(cellWidth).padding(8.dp), style = cellStyle,
                                color = if (value == null) TextSecondary else TextPrimary)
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

    Panel(featured = true, verticalSpace = PageSpacing.Gap) {
        AdaptivePair(
            inlineAt = 238.dp,
            primary = { SectionHeader("MariaDB") },
            secondary = { StatusPill(mariadb?.status ?: SvcStatus.STOPPED) },
        )
        Text(
            when {
                !databases.installed -> stringResource(R.string.ui_install_mariadb_from_services_runtimes)
                mariadb?.status == SvcStatus.RUNNING ->
                    stringResource(R.string.ui_listening_on_127_0_0, tcpPort.toString())
                else -> stringResource(R.string.ui_installed_but_not_running_start)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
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
    placeholder: String? = null,
    helper: String? = null,
    isPassword: Boolean = false,
) {
    var visible by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(label) },
            placeholder = { if (placeholder != null) Text(placeholder, color = TextSecondary) },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Ascii,
                autoCorrectEnabled = false,
            ),
            visualTransformation = if (isPassword && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = if (isPassword) {
                {
                    BorderedIconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = stringResource(if (visible) R.string.db_hide_password else R.string.db_show_password),
                        )
                    }
                }
            } else null,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent,
                unfocusedBorderColor = Line,
                focusedContainerColor = SurfaceRaised,
                unfocusedContainerColor = SurfaceRaised,
                cursorColor = Accent,
            ),
        )
        if (helper != null) Text(helper, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    val clip = ClipData.newPlainText("AndroidVPS", text)
    clip.description.extras = PersistableBundle().apply {
        putBoolean("android.content.extra.IS_SENSITIVE", true)
    }
    clipboard.setPrimaryClip(clip)
}

