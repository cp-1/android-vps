package com.karuhundeveloper.androidvps.ui.screens

import com.karuhundeveloper.androidvps.ui.PageHeading
import com.karuhundeveloper.androidvps.ui.PageSpacing
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FolderOpen
import com.karuhundeveloper.androidvps.ui.ActionRow
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.Rootfs
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.ServicePort
import com.karuhundeveloper.androidvps.core.ServiceUi
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.Divider
import com.karuhundeveloper.androidvps.ui.EmptyHint
import com.karuhundeveloper.androidvps.ui.LogText
import com.karuhundeveloper.androidvps.ui.MetricsPanel
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.PrimaryButton
import com.karuhundeveloper.androidvps.ui.SectionHeader
import com.karuhundeveloper.androidvps.ui.StatusDot
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.statusColor
import com.karuhundeveloper.androidvps.ui.statusLabel
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    state: ServerState,
    controller: ServerController,
    onServices: () -> Unit,
    onTunnel: () -> Unit,
    onFiles: () -> Unit,
) {
    val context = LocalContext.current
    val metrics by controller.metrics.state.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(PageSpacing.Content),
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        PageHeading(R.string.page_home, R.string.page_home_subtitle)
        Panel(featured = true) {
            Header(state)
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = if (state.running) stringResource(R.string.ui_stop_server) else stringResource(R.string.ui_start_server),
                icon = if (state.running) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                enabled = state.phase is Rootfs.Phase.Ready && (state.stackInstalled || state.services.isNotEmpty()),
                onClick = { if (state.running) controller.stopAll() else controller.startAll() },
            )
            if (state.running && state.localIp != null) {
                val url = "http://${state.localIp}:${state.webPort}"
                ActionButton(url, Icons.Outlined.OpenInNew) { openUrl(context, url) }
            }
            ActionRow {
                ActionButton(stringResource(R.string.page_services), Icons.Outlined.Dns, onClick = onServices)
                if (state.phase is Rootfs.Phase.Ready) {
                    ActionButton(stringResource(R.string.page_files), Icons.Outlined.FolderOpen, onClick = onFiles)
                }
            }
        }

        when (val phase = state.phase) {
            is Rootfs.Phase.Ready -> if (!state.stackInstalled) StackCard(state, controller)
            else -> SetupCard(phase, state, controller)
        }

        MetricsPanel(metrics)

        SectionHeader(
            stringResource(R.string.ui_services),
            if (state.services.isNotEmpty()) stringResource(R.string.ui_manage) else null,
            onServices,
        )
        Panel {
            if (state.services.isEmpty()) {
                EmptyHint(
                    if (state.phase is Rootfs.Phase.Ready) {
                        stringResource(R.string.ui_install_the_stack_to_add)
                    } else {
                        stringResource(R.string.ui_install_debian_first)
                    }
                )
            } else {
                state.services.forEachIndexed { index, service ->
                    if (index > 0) Divider()
                    ServiceLine(service)
                }
            }
        }

        TunnelCard(state, onTunnel)

        Panel {
            LogCardHeader(stringResource(R.string.ui_activity), state.activity)
            LogText(state.activity, maxLines = 8, showCopy = false)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Header(state: ServerState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (state.running) stringResource(R.string.ui_server_running) else stringResource(R.string.ui_server_stopped),
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (state.running) {
                    stringResource(R.string.ui_debian_is_serving_on_this)
                } else {
                    stringResource(R.string.ui_a_debian_server_on_this)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        Spacer(Modifier.width(12.dp))
        StatusPill(if (state.running) SvcStatus.RUNNING else SvcStatus.STOPPED)
    }
}

@Composable
private fun SetupCard(phase: Rootfs.Phase, state: ServerState, controller: ServerController) {
    Panel {
        Text(stringResource(R.string.ui_set_up_debian), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.ui_debian_runs_in_the_app),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Spacer(Modifier.height(14.dp))
        when (phase) {
            is Rootfs.Phase.Downloading -> {
                Text(
                    stringResource(R.string.ui_downloading_1_s_of_2, (mb(phase.bytes)).toString(), (mb(phase.total)).toString()),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (phase.bytes.toFloat() / phase.total.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = Accent,
                    trackColor = TextSecondary.copy(alpha = 0.15f),
                )
                ActionButton(stringResource(R.string.ui_pause_download), Icons.Outlined.Pause, onClick = controller::pauseRootfs)
            }
            is Rootfs.Phase.Paused -> {
                Text(
                    stringResource(R.string.ui_download_paused_1_s_of, (mb(phase.bytes)).toString(), (mb(phase.total)).toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(stringResource(R.string.ui_resume_download), Icons.Outlined.PlayArrow, enabled = !state.installing) { controller.installRootfs() }
            }
            Rootfs.Phase.Verifying -> {
                Text(stringResource(R.string.ui_verifying_debian_archive), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Accent)
            }
            is Rootfs.Phase.Extracting -> {
                Text(
                    stringResource(R.string.ui_unpacking_debian_1_s_files, (phase.entries).toString()),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = Accent,
                    trackColor = TextSecondary.copy(alpha = 0.15f),
                )
            }
            is Rootfs.Phase.Failed -> {
                Text(phase.message, style = MaterialTheme.typography.bodyMedium, color = Danger)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(stringResource(R.string.ui_retry), Icons.Outlined.Refresh, enabled = !state.installing) { controller.installRootfs() }
            }
            else -> {
                PrimaryButton(
                    stringResource(R.string.ui_install_debian),
                    icon = Icons.Outlined.Download,
                    enabled = !state.installing,
                ) { controller.installRootfs() }
            }
        }
    }
}

@Composable
private fun StackCard(state: ServerState, controller: ServerController) {
    var maria by rememberSaveable { mutableStateOf(false) }
    val includeMariaDescription = stringResource(R.string.ui_include_mariadb_in_the_stack)
    Panel {
        Text(stringResource(R.string.ui_install_the_stack), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.ui_nginx_on_1_s_php, (state.webPort).toString(), (state.ports.getValue(ServicePort.NODE)).toString()),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = maria,
                onCheckedChange = { maria = it },
                modifier = Modifier.semantics { contentDescription = includeMariaDescription },
                colors = CheckboxDefaults.colors(checkedColor = Accent, checkmarkColor = MaterialTheme.colorScheme.background),
            )
            Text(stringResource(R.string.ui_include_mariadb), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
        Spacer(Modifier.height(10.dp))
        if (state.stackInstalling) {
            Text(
                stringResource(R.string.ui_installing_packages),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Accent,
                trackColor = TextSecondary.copy(alpha = 0.15f),
            )
        } else {
            PrimaryButton(stringResource(R.string.ui_install_stack), Icons.Outlined.Download) { controller.installStack(maria) }
        }
        if (state.installLog.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            LogCardHeader(stringResource(R.string.ui_logs), state.installLog)
            LogText(state.installLog, maxLines = 10, showCopy = false)
        }
    }
}

@Composable
private fun ServiceLine(service: ServiceUi) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(service.status)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(service.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(service.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Text(
            statusLabel(service.status),
            style = MaterialTheme.typography.labelSmall,
            color = statusColor(service.status),
        )
    }
}

@Composable
private fun TunnelCard(state: ServerState, onTunnel: () -> Unit) {
    val tunnel = state.services.firstOrNull { it.id == "tunnel" }
    Panel(modifier = Modifier.clickable(role = Role.Button, onClick = onTunnel)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Cloud, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.ui_cloudflare_tunnel), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.width(8.dp))
            StatusPill(
                when {
                    !state.tokenSet -> SvcStatus.STOPPED
                    tunnel == null -> SvcStatus.STOPPED
                    else -> tunnel.status
                },
                when {
                    !state.tokenSet -> stringResource(R.string.ui_no_token)
                    tunnel == null -> stringResource(R.string.ui_idle)
                    else -> statusLabel(tunnel.status)
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (state.tokenSet) {
                tunnel?.message ?: stringResource(R.string.ui_token_saved_start_the_server)
            } else {
                stringResource(R.string.ui_paste_a_tunnel_token_to)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
    }
}

private fun mb(bytes: Long): String = "${bytes / 1024 / 1024} MB"

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
