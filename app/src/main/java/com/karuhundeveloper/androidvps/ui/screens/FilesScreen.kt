package com.karuhundeveloper.androidvps.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.DebianFiles
import com.karuhundeveloper.androidvps.core.Rootfs
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.bytes
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import java.io.IOException
import java.nio.file.DirectoryIteratorException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class FileResult<T>(val value: T? = null, val error: Int? = null)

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
internal fun FilesScreen(state: ServerState, controller: ServerController, allowBack: Boolean) {
    val context = LocalContext.current
    val browser = remember(controller) { DebianFiles(controller.paths.rootfs.toPath()) }
    val installed = state.phase is Rootfs.Phase.Ready
    var path by rememberSaveable { mutableStateOf("/") }
    val parts = remember(path) { path.split('/').filter(String::isNotEmpty) }
    var revision by remember { mutableIntStateOf(0) }
    var preview by remember(path, installed) { mutableStateOf<String?>(null) }
    val folders = rememberSaveableStateHolder()
    val up = { path = parts.dropLast(1).joinToString("/", prefix = "/") }
    BackHandler(enabled = installed && path != "/" && preview == null && allowBack, onBack = up)
    var result by remember(path, revision, installed) { mutableStateOf<FileResult<DebianFiles.Listing>?>(null) }
    LaunchedEffect(path, revision, installed) {
        if (installed) result = fileResult { browser.list(parts) }
        else path = "/"
    }

    folders.SaveableStateProvider(path) {
        var query by rememberSaveable { mutableStateOf("") }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ScreenTitle(stringResource(R.string.page_files), stringResource(R.string.files_read_only))
            }
            if (!installed) {
                item { Panel { Text(stringResource(R.string.ui_install_debian_from_home)) } }
            } else {
                item {
                    Panel {
                        Text(path.visibleName(), fontFamily = FontFamily.Monospace)
                        ActionRow {
                            if (parts.isNotEmpty()) {
                                ActionButton(stringResource(R.string.files_up), Icons.AutoMirrored.Outlined.ArrowBack, onClick = up)
                            }
                            ActionButton(stringResource(R.string.ui_refresh), Icons.Outlined.Refresh) { revision++ }
                            ActionButton(stringResource(R.string.files_copy_path), Icons.Outlined.ContentCopy) {
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.let {
                                    it.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.files_path_label), path))
                                    Toast.makeText(context, R.string.files_path_copied, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                        if (path == "/") {
                            Text(stringResource(R.string.files_mount_limit), color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                val current = result
                val error = current?.error
                val listing = current?.value
                when {
                    current == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    error != null -> item { Panel { Text(stringResource(error)) } }
                    listing != null -> {
                        if (listing.entries.size > 8 || query.isNotEmpty()) {
                            item {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    label = { Text(stringResource(R.string.files_filter)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                )
                            }
                        }
                        if (listing.limited) {
                            item { Text(stringResource(R.string.files_listing_limited), color = TextSecondary) }
                        }
                        val visible = if (query.isBlank()) listing.entries else listing.entries.filter {
                            it.name.contains(query.trim(), ignoreCase = true)
                        }
                        if (visible.isEmpty()) item { Panel { Text(stringResource(R.string.files_empty)) } }
                        items(visible, key = { it.name }) { entry ->
                            FileEntryRow(entry) {
                                when (entry.kind) {
                                    DebianFiles.Kind.DIRECTORY -> path = parts.plus(entry.name).joinToString("/", prefix = "/")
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
    preview?.let { name -> FilePreview(browser, parts, name) { preview = null } }
}

@Composable
private fun FileEntryRow(entry: DebianFiles.Entry, onOpen: () -> Unit) {
    val enabled = entry.kind == DebianFiles.Kind.FILE || entry.kind == DebianFiles.Kind.DIRECTORY
    Panel(Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onOpen)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val icon = when (entry.kind) {
                DebianFiles.Kind.DIRECTORY -> Icons.Outlined.Folder
                DebianFiles.Kind.LINK -> Icons.Outlined.Link
                else -> Icons.Outlined.Description
            }
            Icon(icon, null, tint = if (enabled) Accent else TextSecondary)
            Column(Modifier.weight(1f)) {
                Text(entry.name.visibleName(), style = MaterialTheme.typography.titleSmall)
                Text(
                    when (entry.kind) {
                        DebianFiles.Kind.DIRECTORY -> stringResource(R.string.files_directory)
                        DebianFiles.Kind.FILE -> bytes(entry.size)
                        DebianFiles.Kind.LINK -> stringResource(R.string.files_link_skipped)
                        else -> stringResource(R.string.files_special_skipped)
                    },
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun FilePreview(browser: DebianFiles, parts: List<String>, name: String, onClose: () -> Unit) {
    var result by remember(name, parts) { mutableStateOf<FileResult<String>?>(null) }
    LaunchedEffect(name, parts) { result = fileResult { browser.readText(parts, name) } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(name.visibleName()) },
        text = {
            val failure = result?.error
            val content = result?.value
            when {
                failure != null -> Text(stringResource(failure))
                content == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                content.isEmpty() -> Text(stringResource(R.string.files_text_empty))
                else -> Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    SelectionContainer { Text(content, fontFamily = FontFamily.Monospace) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.ui_close)) } },
    )
}

private fun String.visibleName(): String = map {
    if (Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt()) '\uFFFD' else it
}.joinToString("")
