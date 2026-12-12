package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.PhpExtensionAction
import com.karuhundeveloper.androidvps.core.PhpExtensionInventory
import com.karuhundeveloper.androidvps.core.PhpExtensionSapi
import com.karuhundeveloper.androidvps.core.RuntimeKind
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.phpExtensionCatalog
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.LogText
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary

private data class ExtensionChange(
    val version: String,
    val name: String,
    val action: PhpExtensionAction,
    val sapi: PhpExtensionSapi? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PhpExtensionsScreen(controller: ServerController, onBack: () -> Unit) {
    val runtimes by controller.runtimes.state.collectAsStateWithLifecycle()
    val activeTask by controller.runtimes.busy.collectAsStateWithLifecycle()
    val inventory by controller.runtimes.phpExtensions.collectAsStateWithLifecycle()
    val log by controller.runtimes.log.collectAsStateWithLifecycle()
    val versions = runtimes.filter { it.kind == RuntimeKind.PHP && it.installed }.map { it.version }
    val default = controller.runtimes.defaultVersion(RuntimeKind.PHP)
    var selection by rememberSaveable { mutableStateOf<String?>(null) }
    val version = selection?.takeIf { it in versions } ?: default?.takeIf { it in versions } ?: versions.lastOrNull()
    val current = inventory?.takeIf { it.version == version }
    var pending by remember { mutableStateOf<ExtensionChange?>(null) }
    var showModules by rememberSaveable { mutableStateOf(false) }
    var showLog by rememberSaveable { mutableStateOf(false) }
    val busy = activeTask != null

    LaunchedEffect(version) {
        if (version != null) controller.runtimes.refreshPhpExtensions(version)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.ui_back_to_runtimes))
            }
            Text(stringResource(R.string.ui_runtimes), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ScreenTitle(stringResource(R.string.ui_php_extensions), stringResource(R.string.ui_check_and_configure_modules_for))
            }
            if (version == null) {
                item { Panel { Text(stringResource(R.string.ui_install_php_from_runtimes_first)) } }
            } else {
                item {
                    Panel {
                        Text(stringResource(R.string.ui_php_version), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            versions.forEach { value ->
                                FilterChip(
                                    selected = value == version,
                                    onClick = { selection = value },
                                    enabled = !busy,
                                    label = { Text(if (value == default) stringResource(R.string.ui_1_s_default, (value).toString()) else value) },
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.ui_cli_runs_terminal_commands_fpm),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        ActionButton(stringResource(R.string.ui_refresh_status), Icons.Outlined.Refresh, enabled = !busy) {
                            controller.runtimes.refreshPhpExtensions(version)
                        }
                        if (busy) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.ui_a_runtime_operation_is_in), style = MaterialTheme.typography.bodySmall)
                        }
                        current?.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        current?.error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                if (current?.readable == true) {
                    item {
                        Panel {
                            TextButton(onClick = { showModules = !showModules }) {
                                Text(if (showModules) stringResource(R.string.ui_hide_loaded_modules) else stringResource(R.string.ui_show_all_loaded_modules))
                            }
                            if (showModules) {
                                Text("CLI: ${current.cli.sorted().joinToString()}", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(6.dp))
                                Text("FPM: ${current.fpm.sorted().joinToString()}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    items(phpExtensionCatalog, key = { it }) { name ->
                        PhpExtensionCard(name, current, busy) { pending = it }
                    }
                }
                if (log.isNotEmpty() && (activeTask?.startsWith("php-extensions:") == true || current != null)) {
                    item {
                        Panel {
                            TextButton(onClick = { showLog = !showLog }) {
                                Text(if (showLog) stringResource(R.string.ui_hide_runtime_log) else stringResource(R.string.ui_show_runtime_log))
                            }
                            if (showLog) LogText(log, maxLines = 24)
                        }
                    }
                }
            }
        }
    }

    pending?.let { request ->
        val effect = when (request.action) {
            PhpExtensionAction.INSTALL ->
                stringResource(R.string.ui_downloads_the_version_specific_package)
            PhpExtensionAction.ENABLE, PhpExtensionAction.DISABLE ->
                stringResource(R.string.php_sapi_config, request.sapi?.label.orEmpty(), request.version)
        }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("${request.action.localizedLabel()} ${request.name}?") },
            text = { Text(stringResource(R.string.php_extension_confirm, request.version, effect)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pending = null
                        controller.runtimes.changePhpExtension(request.version, request.name, request.action, request.sapi)
                    },
                    enabled = !busy && request.version == version,
                ) { Text(request.action.localizedLabel()) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhpExtensionCard(
    name: String,
    inventory: PhpExtensionInventory,
    busy: Boolean,
    onChange: (ExtensionChange) -> Unit,
) {
    val cli = name in inventory.cli
    val fpm = name in inventory.fpm
    val registered = name in inventory.registered
    Panel {
        Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(
            stringResource(
                R.string.php_extension_sapis,
                stringResource(if (cli) R.string.php_module_loaded else R.string.php_module_unloaded),
                stringResource(if (fpm) R.string.php_module_loaded else R.string.php_module_unloaded),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (registered) {
                for ((sapi, loaded) in listOf(PhpExtensionSapi.CLI to cli, PhpExtensionSapi.FPM to fpm)) {
                    val action = if (loaded) PhpExtensionAction.DISABLE else PhpExtensionAction.ENABLE
                    TextButton(
                        onClick = { onChange(ExtensionChange(inventory.version, name, action, sapi)) },
                        enabled = !busy,
                    ) { Text("${action.localizedLabel()} ${sapi.label}") }
                }
            } else if (!cli && !fpm) {
                TextButton(
                    onClick = { onChange(ExtensionChange(inventory.version, name, PhpExtensionAction.INSTALL)) },
                    enabled = !busy,
                ) { Text(stringResource(R.string.ui_install_package)) }
            } else {
                Text(stringResource(R.string.ui_loaded_outside_debian_module_management), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PhpExtensionAction.localizedLabel(): String = stringResource(
    when (this) {
        PhpExtensionAction.INSTALL -> R.string.ui_install
        PhpExtensionAction.ENABLE -> R.string.php_extension_enable
        PhpExtensionAction.DISABLE -> R.string.php_extension_disable
    }
)
