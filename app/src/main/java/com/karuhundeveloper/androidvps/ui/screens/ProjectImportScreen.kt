package com.karuhundeveloper.androidvps.ui.screens

import com.karuhundeveloper.androidvps.ui.BorderedChoiceChip
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.GitHubProjectSource
import com.karuhundeveloper.androidvps.core.ProjectInput
import com.karuhundeveloper.androidvps.core.ProjectRuntime
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.PageHeading
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.PrimaryButton
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class ProjectImportSource(val title: Int, val description: Int) {
    ZIP(R.string.project_import_zip, R.string.project_import_zip_description),
    GITHUB(R.string.project_import_github, R.string.project_import_github_description),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProjectImportScreen(
    controller: ServerController,
    source: ProjectImportSource,
    onImported: (String) -> Unit,
) {
    val context = LocalContext.current
    val busy by controller.projects.busy.collectAsStateWithLifecycle()
    val outcome by controller.projects.importOutcome.collectAsStateWithLifecycle()
    var requestKey by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var zipUri by rememberSaveable { mutableStateOf<String?>(null) }
    var zipLabel by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    val parsed = if (source == ProjectImportSource.GITHUB) GitHubProjectSource.parse(url) else null
    var runtimeKey by rememberSaveable { mutableStateOf(ProjectRuntime.STATIC.name) }
    val runtime = ProjectRuntime.entries.firstOrNull { it.name == runtimeKey } ?: ProjectRuntime.STATIC
    val versions = controller.projects.runtimeVersions(runtime)
    var versionChoice by rememberSaveable(runtimeKey) { mutableStateOf<String?>(null) }
    val version = versionChoice?.takeIf { it in versions }
        ?: controller.projects.defaultVersion(runtime).takeIf { it in versions }
        ?: versions.firstOrNull().orEmpty()
    var webRoot by rememberSaveable(runtimeKey) { mutableStateOf(if (runtime == ProjectRuntime.PHP) "public" else ".") }
    var command by rememberSaveable(runtimeKey) { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val result = outcome?.takeIf { it.key == requestKey }
    val repositoryName = parsed?.repository.orEmpty().take(48)
    val needsVersion = runtime != ProjectRuntime.STATIC && runtime != ProjectRuntime.WORKER
    val canImport = controller.rootfs.installed && busy == null && name.trim().ifBlank { repositoryName }.isNotBlank() &&
        (!needsVersion || version.isNotBlank()) && (runtime != ProjectRuntime.WORKER || command.isNotBlank()) &&
        (if (source == ProjectImportSource.GITHUB) parsed != null else zipUri != null)
    val chooseZip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selected ->
        selected?.takeIf { it.scheme == "content" }?.let {
            zipUri = it.toString()
            zipLabel = ""
            localError = null
        }
    }
    LaunchedEffect(zipUri) {
        val uri = zipUri?.let(Uri::parse) ?: return@LaunchedEffect
        val label = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
        }
        zipLabel = label.orEmpty()
        if (name.isBlank()) name = zipLabel.substringBeforeLast('.').take(48)
    }
    LaunchedEffect(result?.projectId) {
        result?.projectId?.let {
            requestKey = null
            onImported(it)
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(PageSpacing.Content),
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        PageHeading(source.title, source.description)
        Panel(verticalSpace = PageSpacing.Gap) {
            if (source == ProjectImportSource.ZIP) {
                ActionButton(stringResource(R.string.project_choose_zip), Icons.Outlined.UploadFile, enabled = busy == null) {
                    chooseZip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }
                Text(if (zipUri == null) stringResource(R.string.project_no_zip)
                    else zipLabel.ifBlank { stringResource(R.string.project_choose_zip) }, color = TextSecondary)
            } else {
                OutlinedTextField(
                    value = url, onValueChange = { url = it.take(300); localError = null },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = busy == null,
                    label = { Text(stringResource(R.string.project_github_url)) },
                    placeholder = { Text("https://github.com/owner/repo") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    isError = url.isNotBlank() && parsed == null,
                )
            }
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(48) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = busy == null,
                label = { Text(stringResource(R.string.ui_name)) },
                placeholder = { if (repositoryName.isNotBlank()) Text(repositoryName) },
            )
        }

        Panel(verticalSpace = PageSpacing.Gap) {
            Text(stringResource(R.string.ui_runtime), style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ProjectRuntime.entries.forEach { option ->
                    BorderedChoiceChip(
                        selected = runtime == option, onClick = { runtimeKey = option.name },
                        enabled = busy == null, label = { Text(option.localizedLabel()) },
                    )
                }
            }
            if (needsVersion) {
                if (versions.isEmpty()) Text(stringResource(R.string.project_import_missing_runtime), color = Danger)
                else FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    versions.forEach { installed ->
                        BorderedChoiceChip(
                            selected = version == installed, onClick = { versionChoice = installed },
                            enabled = busy == null, label = { Text(installed) },
                        )
                    }
                }
            }
            if (runtime == ProjectRuntime.PHP || runtime == ProjectRuntime.STATIC) {
                OutlinedTextField(
                    value = webRoot, onValueChange = { webRoot = it.take(120) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = busy == null,
                    label = { Text(stringResource(R.string.project_import_web_root)) },
                )
            } else {
                OutlinedTextField(
                    value = command, onValueChange = { command = it.take(512) },
                    modifier = Modifier.fillMaxWidth(), enabled = busy == null, maxLines = 3,
                    label = { Text(stringResource(R.string.project_import_start_command)) },
                )
            }
            Text(stringResource(R.string.project_import_no_autorun), color = TextSecondary)
        }
        (localError ?: result?.error)?.let { Panel { Text(it, color = Danger) } }
        if (busy != null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(stringResource(R.string.project_import_work), color = TextSecondary)
        }
        PrimaryButton(
            stringResource(R.string.project_import_submit),
            if (source == ProjectImportSource.ZIP) Icons.Outlined.UploadFile else Icons.Outlined.CloudDownload,
            enabled = canImport,
        ) {
            localError = null
            requestKey = runCatching {
                val input = if (source == ProjectImportSource.GITHUB) ProjectInput.GitHub(url)
                else ProjectInput.Zip(Uri.parse(checkNotNull(zipUri)))
                controller.projects.importFiles(name.trim().ifBlank { repositoryName }, runtime, version, webRoot, command, input)
            }.getOrElse {
                localError = it.message ?: context.getString(R.string.project_import_failed)
                null
            }
        }
    }
}
