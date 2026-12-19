package com.karuhundeveloper.androidvps.ui.screens

import com.karuhundeveloper.androidvps.ui.PageHeading
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.PageSpacing
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.DebianFiles
import com.karuhundeveloper.androidvps.core.Rootfs
import com.karuhundeveloper.androidvps.core.Project
import com.karuhundeveloper.androidvps.core.ProjectStorage
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.ui.bytes
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AndroidVpsTheme
import com.karuhundeveloper.androidvps.ui.theme.AppTheme
import com.karuhundeveloper.androidvps.ui.theme.Ink
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Surface
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import java.io.IOException
import java.nio.file.DirectoryIteratorException
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class FileResult<T>(val value: T? = null, val error: Int? = null)
private enum class SortFiles(val label: Int) {
    NAME(R.string.files_sort_name), RECENT(R.string.files_sort_recent), SIZE(R.string.files_sort_size)
}

private suspend fun <T> fileResult(operation: () -> T): FileResult<T> = withContext(Dispatchers.IO) {
    try {
        FileResult(value = operation())
    } catch (e: DebianFiles.FileProblem) {
        FileResult(error = when (e.problem) {
            DebianFiles.Problem.NOT_TEXT -> R.string.files_not_text
            DebianFiles.Problem.TOO_LARGE -> R.string.files_too_large
            DebianFiles.Problem.UNSUPPORTED -> R.string.files_provider_unsupported
        })
    } catch (_: IOException) {
        FileResult(error = R.string.files_cannot_open)
    } catch (_: DirectoryIteratorException) {
        FileResult(error = R.string.files_cannot_open)
    } catch (_: SecurityException) {
        FileResult(error = R.string.files_cannot_open)
    }
}

@Composable
internal fun FilesScreen(
    state: ServerState,
    controller: ServerController,
    allowBack: Boolean,
    project: Project? = null,
    onNavigateUpChanged: (((() -> Unit)?) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scopeParts = remember(project) {
        project?.let {
            when (it.storage) {
                ProjectStorage.INTERNAL -> listOf("root", "projects", it.slug)
                ProjectStorage.SHARED -> listOf(it.slug)
            }
        }.orEmpty()
    }
    val browser = remember(controller, project) {
        val root = if (project?.storage == ProjectStorage.SHARED) controller.paths.sharedProjects else controller.paths.rootfs
        DebianFiles(root.toPath())
    }
    val displayBase = project?.path.orEmpty()
    val guestPath: (List<String>) -> String = { parts ->
        if (parts.isEmpty()) displayBase.ifEmpty { "/" } else displayBase + parts.debianPath()
    }
    val rootName = project?.name?.visibleName() ?: stringResource(R.string.files_root)
    val installed = state.phase is Rootfs.Phase.Ready
    var path by rememberSaveable { mutableStateOf("/") }
    val parts = remember(path) { path.split('/').filter(String::isNotEmpty) }
    var revision by remember { mutableIntStateOf(0) }
    var preview by rememberSaveable(path, installed) { mutableStateOf<String?>(null) }
    var filterOpen by rememberSaveable(path) { mutableStateOf(false) }
    var query by rememberSaveable(path) { mutableStateOf("") }
    var layout by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var sortName by rememberSaveable { mutableStateOf(SortFiles.NAME.name) }
    val sort = SortFiles.entries.firstOrNull { it.name == sortName } ?: SortFiles.NAME
    val folders = rememberSaveableStateHolder()
    val up = { path = parts.dropLast(1).debianPath() }
    val clearFilter = { query = ""; filterOpen = false }
    val goBack: () -> Unit = {
        when {
            preview != null -> preview = null
            filterOpen -> clearFilter()
            path != "/" -> up()
            else -> Unit
        }
    }
    val canGoBack = installed && (preview != null || filterOpen || path != "/")
    val latestBack by rememberUpdatedState(goBack)
    val reportNavigateUp by rememberUpdatedState(onNavigateUpChanged)
    DisposableEffect(canGoBack) {
        reportNavigateUp?.invoke(if (canGoBack) { { latestBack() } } else null)
        onDispose { reportNavigateUp?.invoke(null) }
    }
    BackHandler(enabled = allowBack && canGoBack, onBack = goBack)

    var result by remember(path, installed) { mutableStateOf<FileResult<DebianFiles.Listing>?>(null) }
    var loading by remember(path, installed) { mutableStateOf(installed) }
    LaunchedEffect(path, revision, installed) {
        if (installed) {
            loading = true
            result = fileResult { browser.list(scopeParts + parts) }
            loading = false
        } else {
            path = "/"
        }
    }

    if (!installed) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PageSpacing.Content),
            verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap)) {
            PageHeading(R.string.page_files, R.string.page_files_subtitle)
            FileNotice(Icons.Outlined.FolderOpen, R.string.ui_install_debian_from_home)
        }
        return
    }
    val previewName = preview
    if (previewName != null) {
        FilePreview(browser, scopeParts + parts, guestPath(parts), previewName,
            showInlineBack = onNavigateUpChanged == null,
            onClose = { preview = null },
            onCopyPath = { copyFilePath(context, guestPath(parts + previewName)) },
        )
        return
    }

    val listing = result?.value
    val loadError = result?.error
    val names = remember(listing, query, sort) {
        val entries = listing?.entries.orEmpty().filter { it.name.contains(query.trim(), ignoreCase = true) }
        val byName = compareBy<DebianFiles.Entry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }.thenBy { it.name }
        val secondary = when (sort) {
            SortFiles.NAME -> byName
            SortFiles.RECENT -> compareByDescending<DebianFiles.Entry> { it.modifiedMillis }.then(byName)
            SortFiles.SIZE -> compareByDescending<DebianFiles.Entry> { if (it.kind == DebianFiles.Kind.FILE) it.size else 0L }.then(byName)
        }
        entries.sortedWith(compareBy<DebianFiles.Entry> { it.kind != DebianFiles.Kind.DIRECTORY }.then(secondary))
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
        val minimumTile = 138.dp * fontScale
        val grid = layout ?: (maxWidth >= 600.dp * fontScale)
        Column(
            Modifier.fillMaxSize().imePadding().padding(PageSpacing.Content),
            verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
        ) {
            if (filterOpen) {
                val focus = remember { FocusRequester() }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    label = { Text(stringResource(R.string.files_filter)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = { ToolIcon(Icons.Outlined.Close, R.string.ui_close, onClick = clearFilter) },
                    singleLine = true,
                )
                LaunchedEffect(focus) { focus.requestFocus() }
            } else {
                FolderToolbar(
                    parts = parts,
                    rootName = rootName,
                    total = listing?.let { names.size },
                    grid = grid,
                    sort = sort,
                    showParentAction = onNavigateUpChanged == null,
                    onNavigate = { path = it },
                    onUp = up,
                    onFilter = { filterOpen = true },
                    onLayout = { layout = !grid },
                    onSort = { sortName = it.name },
                    onRefresh = { revision++ },
                    onCopy = { copyFilePath(context, guestPath(parts)) },
                )
            }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            // Do not restore a grid against a one-row loading placeholder: that can clamp its saved index.
            if (listing == null && loadError != null) {
                FileNotice(Icons.Outlined.FolderOpen, loadError)
            }
            if (listing != null) folders.SaveableStateProvider(path) {
                LazyVerticalGrid(
                    columns = if (grid) GridCells.Adaptive(minimumTile) else GridCells.Fixed(1),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (grid) 8.dp else 0.dp),
                ) {
                    if (listing.limited) item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.files_listing_limited), Modifier.padding(8.dp), color = TextSecondary)
                    }
                    if (!loading && names.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        FileEmptyState(filtered = query.isNotBlank())
                    }
                    gridItemsIndexed(names, key = { _, entry -> entry.name }) { index, entry ->
                        FileEntryTile(entry, grid, first = index == 0, last = index == names.lastIndex) {
                            when (entry.kind) {
                                DebianFiles.Kind.DIRECTORY -> path = parts.plus(entry.name).debianPath()
                                DebianFiles.Kind.FILE -> preview = entry.name
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderToolbar(
    parts: List<String>,
    rootName: String,
    total: Int?,
    grid: Boolean,
    sort: SortFiles,
    showParentAction: Boolean,
    onNavigate: (String) -> Unit,
    onUp: () -> Unit,
    onFilter: () -> Unit,
    onLayout: () -> Unit,
    onSort: (SortFiles) -> Unit,
    onRefresh: () -> Unit,
    onCopy: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(parts) { list.scrollToItem(parts.size) }
    Column(Modifier.fillMaxWidth()) {
        LazyRow(
            state = list,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                if (parts.isEmpty()) {
                    BreadcrumbLabel(rootName, isRoot = true)
                } else {
                    BreadcrumbLink(onClick = { onNavigate("/") }) {
                        BreadcrumbLabel(rootName, isRoot = true, active = false)
                    }
                }
            }
            itemsIndexed(parts) { i, part ->
                Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = TextSecondary)
                if (i == parts.lastIndex) {
                    BreadcrumbLabel(part.visibleName())
                } else {
                    BreadcrumbLink(onClick = { onNavigate(parts.take(i + 1).debianPath()) }) {
                        BreadcrumbLabel(part.visibleName(), active = false)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                if (total != null) Text(
                    pluralStringResource(R.plurals.files_entry_count, total, total),
                    color = TextPrimary,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(stringResource(R.string.files_read_only_label),
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            ToolIcon(Icons.Outlined.Search, R.string.files_filter, onClick = onFilter)
            Box {
                ToolIcon(Icons.Outlined.MoreVert, R.string.files_options) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (showParentAction && parts.isNotEmpty()) DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_up)) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) },
                        onClick = { menu = false; onUp() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(if (grid) R.string.files_view_list else R.string.files_view_grid)) },
                        leadingIcon = { Icon(if (grid) Icons.Outlined.ViewList else Icons.Outlined.GridView, null) },
                        onClick = { menu = false; onLayout() },
                    )
                    SortFiles.entries.forEach { choice ->
                        DropdownMenuItem(
                            text = { Text(stringResource(choice.label), color = if (choice == sort) Accent else TextPrimary) },
                            leadingIcon = { Icon(Icons.Outlined.Sort, null) },
                            modifier = Modifier.semantics { selected = choice == sort },
                            trailingIcon = if (choice == sort) { { Icon(Icons.Outlined.Check, null, tint = Accent) } } else null,
                            onClick = { menu = false; onSort(choice) },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_refresh)) },
                        leadingIcon = { Icon(Icons.Outlined.Refresh, null) },
                        onClick = { menu = false; onRefresh() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_copy_path)) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = { menu = false; onCopy() },
                    )
                }
            }
        }
        HorizontalDivider(color = Line.copy(alpha = 0.32f))
    }
}

@Composable
private fun BreadcrumbLink(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) { content() }
}

@Composable
private fun BreadcrumbLabel(label: String, isRoot: Boolean = false, active: Boolean = true) {
    val color = if (active) TextPrimary else Accent
    Row(
        Modifier.padding(horizontal = if (active) 4.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isRoot) Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp), tint = color)
        Text(label,
            Modifier.widthIn(max = 156.dp).then(if (active) Modifier.semantics { heading() } else Modifier),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = color, style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ToolIcon(icon: ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(icon, stringResource(label), tint = if (enabled) Accent else TextSecondary)
    }
}

@Composable
private fun FileEntryTile(
    entry: DebianFiles.Entry, grid: Boolean, first: Boolean, last: Boolean, onOpen: () -> Unit,
) {
    val enabled = entry.kind == DebianFiles.Kind.FILE || entry.kind == DebianFiles.Kind.DIRECTORY
    val icon = when (entry.kind) {
        DebianFiles.Kind.DIRECTORY -> Icons.Outlined.Folder
        DebianFiles.Kind.LINK -> Icons.Outlined.Link
        else -> Icons.Outlined.Description
    }
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(entry.modifiedMillis, locale) {
        if (entry.modifiedMillis <= 0) "" else DateFormat.getDateInstance(DateFormat.SHORT, locale).format(Date(entry.modifiedMillis))
    }
    val detail = when (entry.kind) {
        DebianFiles.Kind.DIRECTORY -> stringResource(R.string.files_directory)
        DebianFiles.Kind.FILE -> bytes(entry.size)
        DebianFiles.Kind.LINK -> stringResource(R.string.files_link_skipped)
        else -> stringResource(R.string.files_special_skipped)
    }
    val name = entry.name.visibleName()
    val shape: Shape = when {
        grid || (first && last) -> MaterialTheme.shapes.large
        first -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        last -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
        else -> RectangleShape
    }
    val clickable = Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onOpen)
    val tint = if (entry.kind == DebianFiles.Kind.DIRECTORY) Accent else TextSecondary
    if (grid) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(SurfaceRaised).then(clickable).heightIn(min = 98.dp).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, null, Modifier.size(26.dp), tint = tint)
            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    } else {
        Column(Modifier.fillMaxWidth().clip(shape).background(Surface)) {
            if (!first) HorizontalDivider(Modifier.padding(start = 58.dp, end = 12.dp), color = Line.copy(alpha = 0.25f))
            Row(
                clickable.heightIn(min = 58.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(36.dp).clip(MaterialTheme.shapes.small)
                    .background(tint.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(20.dp), tint = tint)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (entry.kind == DebianFiles.Kind.FILE && date.isNotEmpty()) "$detail · $date" else detail,
                        color = TextSecondary, style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (enabled) Icon(Icons.Outlined.ChevronRight, null, Modifier.size(16.dp), tint = TextSecondary)
            }
        }
    }
}

@Composable
private fun FileEmptyState(filtered: Boolean) {
    val icon = if (filtered) Icons.Outlined.Search else Icons.Outlined.FolderOpen
    val title = if (filtered) R.string.files_empty else R.string.files_empty_folder
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.medium).background(SurfaceRaised),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = Accent)
        }
        Text(stringResource(title), style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FileNotice(icon: ImageVector, title: Int, modifier: Modifier = Modifier) {
    Panel(modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, Modifier.size(24.dp), tint = Accent)
            Text(stringResource(title), Modifier.weight(1f), color = TextSecondary)
        }
    }
}

@Composable
private fun FilePreview(
    browser: DebianFiles,
    parts: List<String>,
    displayFolder: String,
    name: String,
    showInlineBack: Boolean,
    onClose: () -> Unit,
    onCopyPath: () -> Unit,
) {
    var result by remember(name, parts) { mutableStateOf<FileResult<String>?>(null) }
    LaunchedEffect(name, parts) { result = fileResult { browser.readText(parts, name) } }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PageSpacing.Content),
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        Panel(verticalSpace = 4.dp) {
            ScreenTitle(name.visibleName(), displayFolder.visibleName(), maxTitleLines = 2, maxSubtitleLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showInlineBack) ToolIcon(Icons.AutoMirrored.Outlined.ArrowBack, R.string.files_back_to_folder, onClick = onClose)
                Text(stringResource(R.string.files_read_only_label), Modifier.weight(1f),
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                ToolIcon(Icons.Outlined.ContentCopy, R.string.files_copy_path, onClick = onCopyPath)
            }
        }
        val failure = result?.error
        val content = result?.value
        when {
            failure != null -> FileNotice(Icons.Outlined.Description, failure)
            content == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            content.isEmpty() -> FileNotice(Icons.Outlined.Description, R.string.files_text_empty)
            else -> Panel {
                SelectionContainer {
                    Text(content, Modifier.fillMaxWidth(), fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private fun copyFilePath(context: Context, path: String) {
    context.getSystemService(ClipboardManager::class.java)?.let {
        it.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.files_path_label), path))
        Toast.makeText(context, R.string.files_path_copied, Toast.LENGTH_SHORT).show()
    }
}

private fun List<String>.debianPath(): String = joinToString("/", prefix = "/")
private fun String.visibleName(): String = map {
    if (Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt()) '\uFFFD' else it
}.joinToString("")


@Preview(name = "Folders · Indonesian narrow", widthDp = 320, heightDp = 288, locale = "in-rID", fontScale = 1.5f)
@Composable
private fun NarrowFileManagerPreview() {
    PreviewFileFolder(dark = false)
}

@Preview(name = "Folders · Dark", widthDp = 390, heightDp = 288, locale = "en", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DarkFileManagerPreview() {
    PreviewFileFolder(dark = true)
}

@Composable
private fun PreviewFileFolder(dark: Boolean) {
    AndroidVpsTheme(if (dark) AppTheme.DARK else AppTheme.LIGHT, dark) {
        Column(
            Modifier.fillMaxSize().background(Ink).padding(PageSpacing.Content),
            verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
        ) {
            FolderToolbar(
                parts = listOf("home", "sample"),
                rootName = stringResource(R.string.files_root),
                total = 0, grid = false, sort = SortFiles.NAME, showParentAction = true,
                onNavigate = {}, onUp = {}, onFilter = {}, onLayout = {}, onSort = {},
                onRefresh = {}, onCopy = {},
            )
            FileEmptyState(filtered = false)
        }
    }
}
