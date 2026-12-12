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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.core.PhpExtensionAction
import com.karuhundeveloper.androidvps.core.PhpExtensionInventory
import com.karuhundeveloper.androidvps.core.PhpExtensionSapi
import com.karuhundeveloper.androidvps.core.RuntimeKind
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.phpExtensionCatalog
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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Runtimes")
            }
            Text("Runtimes", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ScreenTitle("PHP Extensions", "Check and configure modules for each installed PHP version.")
            }
            if (version == null) {
                item { Panel { Text("Install PHP from Runtimes first.") } }
            } else {
                item {
                    Panel {
                        Text("PHP version", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            versions.forEach { value ->
                                FilterChip(
                                    selected = value == version,
                                    onClick = { selection = value },
                                    enabled = !busy,
                                    label = { Text(if (value == default) "$value (default)" else value) },
                                )
                            }
                        }
                        Text(
                            "CLI runs terminal commands. FPM serves websites. FPM below shows what a new worker would load; Stop then Start PHP-FPM under Processes after changing it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        TextButton(
                            onClick = { controller.runtimes.refreshPhpExtensions(version) },
                            enabled = !busy,
                        ) { Text("Refresh status", color = Accent) }
                        if (busy) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text("A runtime operation is in progress.", style = MaterialTheme.typography.bodySmall)
                        }
                        current?.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        current?.error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                if (current?.readable == true) {
                    item {
                        Panel {
                            TextButton(onClick = { showModules = !showModules }) {
                                Text(if (showModules) "Hide loaded modules" else "Show all loaded modules")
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
                                Text(if (showLog) "Hide runtime log" else "Show runtime log")
                            }
                            if (showLog) LogText(log.takeLast(24), maxLines = 24)
                        }
                    }
                }
            }
        }
    }

    pending?.let { request ->
        val effect = when (request.action) {
            PhpExtensionAction.INSTALL ->
                "Downloads the version-specific package and any needed dependencies from Debian's configured APT sources. Packages can enable it for CLI and FPM."
            PhpExtensionAction.ENABLE, PhpExtensionAction.DISABLE ->
                "Changes only ${request.sapi?.label} for PHP ${request.version}. Websites or scripts that depend on this extension may be affected."
        }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("${request.action.label} ${request.name}?") },
            text = { Text("PHP ${request.version}. $effect Restart PHP-FPM separately if its configuration changed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pending = null
                        controller.runtimes.changePhpExtension(request.version, request.name, request.action, request.sapi)
                    },
                    enabled = !busy && request.version == version,
                ) { Text(request.action.label) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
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
            "CLI: ${if (cli) "loaded" else "not loaded"}  ·  FPM: ${if (fpm) "loaded" else "not loaded"}",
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
                    ) { Text("${action.label} ${sapi.label}") }
                }
            } else if (!cli && !fpm) {
                TextButton(
                    onClick = { onChange(ExtensionChange(inventory.version, name, PhpExtensionAction.INSTALL)) },
                    enabled = !busy,
                ) { Text("Install package") }
            } else {
                Text("Loaded outside Debian module management.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
