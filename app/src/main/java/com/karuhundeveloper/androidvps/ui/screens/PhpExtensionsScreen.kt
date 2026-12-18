package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.List
import com.karuhundeveloper.androidvps.ui.BorderedChoiceChip
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.AppDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary

private data class ExtensionChange(
    val version: String,
    val name: String,
    val action: PhpExtensionAction,
    val sapi: PhpExtensionSapi? = null,
)

@Composable
internal fun PhpExtensionsScreen(controller: ServerController) {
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
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PageSpacing.Content,
            verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
        ) {
            item {
                ServicePageHeading(ServicesPage.PHP_EXTENSIONS)
            }
            if (version == null) {
                item { Panel { Text(stringResource(R.string.ui_install_php_from_runtimes_first)) } }
            } else {
                item {
                    Panel(featured = true, verticalSpace = 8.dp) {
                        Text(stringResource(R.string.ui_php_version), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        ServiceActionRow {
                            versions.forEach { value ->
                                BorderedChoiceChip(
                                    modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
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
                            ActionButton(
                                stringResource(if (showModules) R.string.ui_hide_loaded_modules else R.string.ui_show_all_loaded_modules),
                                Icons.Outlined.List,
                            ) { showModules = !showModules }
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
                            LogCardHeader(
                                title = stringResource(R.string.ui_logs),
                                lines = log,
                                toggleLabel = stringResource(if (showLog) R.string.ui_hide_runtime_log else R.string.ui_show_runtime_log),
                                expanded = showLog,
                                showCopy = showLog,
                                onToggle = { showLog = !showLog },
                            )
                            if (showLog) LogText(log, maxLines = 24, showCopy = false)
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
        AppDialog(
            onDismissRequest = { pending = null },
            title = { Text("${request.action.localizedLabel()} ${request.name}?") },
            text = { Text(stringResource(R.string.php_extension_confirm, request.version, effect)) },
            confirmButton = {
                DialogButton(
                    onClick = {
                        pending = null
                        controller.runtimes.changePhpExtension(request.version, request.name, request.action, request.sapi)
                    },
                    enabled = !busy && request.version == version,
                ) { Text(request.action.localizedLabel()) }
            },
            dismissButton = { DialogButton(tone = DialogTone.SECONDARY, onClick = { pending = null }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}

@Composable
private fun PhpExtensionCard(
    name: String,
    inventory: PhpExtensionInventory,
    busy: Boolean,
    onChange: (ExtensionChange) -> Unit,
) {
    val configuredSapis = listOf(
        PhpExtensionSapi.CLI to (name in inventory.cli),
        PhpExtensionSapi.FPM to (name in inventory.fpm),
    )
    val registered = name in inventory.registered
    Panel(verticalSpace = 8.dp) {
        Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        // Status is separate from its action so neither is squeezed at larger font sizes.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            configuredSapis.forEach { (sapi, loaded) ->
                val status = stringResource(if (loaded) R.string.php_module_loaded else R.string.php_module_unloaded)
                Text("${sapi.label}: $status", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        if (registered) {
            ServiceActionRow {
                for ((sapi, loaded) in configuredSapis) {
                    val action = if (loaded) PhpExtensionAction.DISABLE else PhpExtensionAction.ENABLE
                    ActionButton("${action.localizedLabel()} ${sapi.label}", Icons.Outlined.Settings, enabled = !busy) {
                        onChange(ExtensionChange(inventory.version, name, action, sapi))
                    }
                }
            }
        } else if (configuredSapis.none { (_, loaded) -> loaded }) {
            ActionButton(stringResource(R.string.ui_install_package), Icons.Outlined.Download, enabled = !busy) {
                onChange(ExtensionChange(inventory.version, name, PhpExtensionAction.INSTALL))
            }
        } else {
            Text(stringResource(R.string.ui_loaded_outside_debian_module_management), style = MaterialTheme.typography.bodySmall)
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
