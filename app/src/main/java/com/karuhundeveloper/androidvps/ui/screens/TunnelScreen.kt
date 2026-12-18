package com.karuhundeveloper.androidvps.ui.screens

import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Visibility
import com.karuhundeveloper.androidvps.ui.BorderedButton
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.AppDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.Project
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.core.SvcStatus
import com.karuhundeveloper.androidvps.core.TunnelRoute
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.ActionRow
import com.karuhundeveloper.androidvps.ui.LogText
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.PrimaryButton
import com.karuhundeveloper.androidvps.ui.ScreenTitle
import com.karuhundeveloper.androidvps.ui.SectionHeader
import com.karuhundeveloper.androidvps.ui.StatusDot
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.statusLabel
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Surface
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun TunnelScreen(state: ServerState, controller: ServerController) {
    // Keep secret drafts out of the saved instance state and reset visibility when returning.
    var token by remember { mutableStateOf(controller.token()) }
    var reveal by remember { mutableStateOf(false) }
    var apiToken by remember { mutableStateOf("") }
    var revealApi by remember { mutableStateOf(false) }
    var editConnector by rememberSaveable { mutableStateOf(false) }
    var showPermissions by rememberSaveable { mutableStateOf(false) }
    var showRouteLog by rememberSaveable { mutableStateOf(false) }
    var editingApi by rememberSaveable { mutableStateOf(false) }
    var showAddRoute by remember { mutableStateOf(false) }
    var confirmDisconnect by remember { mutableStateOf(false) }

    val tunnel by controller.tunnels.state.collectAsStateWithLifecycle()
    val projects by controller.projects.state.collectAsStateWithLifecycle()
    val service = state.services.firstOrNull { it.id == "tunnel" }
    val connectorActive = service?.status == SvcStatus.RUNNING || service?.status == SvcStatus.STARTING
    val context = LocalContext.current

    // Tunnel status is a snapshot from the last API call. Keep it fresh while this screen
    // is open so a connector that just registered flips from down to healthy on its own.
    LaunchedEffect(tunnel.apiTokenSet) {
        if (!tunnel.apiTokenSet) return@LaunchedEffect
        while (true) {
            delay(15_000)
            controller.tunnels.refreshStatus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(PageSpacing.Content),
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        ScreenTitle(
            stringResource(R.string.ui_cloudflare_tunnel),
            stringResource(R.string.ui_publish_this_phone_without_opening),
        )

        Panel(featured = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ui_connector),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(Modifier.width(8.dp))
                StatusPill(service?.status ?: SvcStatus.STOPPED)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    !state.tokenSet -> stringResource(R.string.ui_no_connector_token_saved)
                    service == null -> stringResource(R.string.ui_not_started)
                    else -> service.message ?: statusLabel(service.status)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            if (state.tokenSet) {
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = stringResource(if (connectorActive) R.string.ui_stop_tunnel else R.string.ui_start_tunnel),
                    icon = if (connectorActive) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    onClick = {
                        if (connectorActive) {
                            controller.stopService("tunnel")
                        } else if (state.running) {
                            controller.startService("tunnel")
                        } else {
                            controller.startAll()
                        }
                    },
                )
                if (!editConnector) {
                    ActionButton(stringResource(R.string.tunnel_manage_connector_token), Icons.Outlined.Edit) {
                        token = controller.token()
                        reveal = false
                        editConnector = true
                    }
                }
            }
        }

        if (!state.tokenSet || editConnector) {
            Panel {
                Text(stringResource(R.string.ui_connector_token), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.ui_cloudflare_zero_trust_networks_tunnels),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.ui_connector_token)) },
                    placeholder = { Text("eyJhIjoi…", color = TextSecondary) },
                    visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                ActionRow {
                    BorderedButton(icon = if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, onClick = { reveal = !reveal }) {
                        Text(if (reveal) stringResource(R.string.ui_hide) else stringResource(R.string.ui_show), color = TextSecondary)
                    }
                    BorderedButton(
                        icon = Icons.Outlined.Save,
                        onClick = {
                            controller.setToken(token)
                            reveal = false
                            editConnector = false
                        },
                        enabled = token.trim() != controller.token(),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
                    ) {
                        Text(stringResource(R.string.ui_save_token))
                    }
                }
                if (state.tokenSet) {
                    BorderedButton(icon = Icons.Outlined.Close, onClick = {
                        token = controller.token()
                        reveal = false
                        editConnector = false
                    }) { Text(stringResource(R.string.ui_cancel)) }
                }
            }
        }

        SectionHeader(stringResource(R.string.ui_public_routes))

        if (!tunnel.apiTokenSet || editingApi) {
            Panel {
                Text(stringResource(R.string.ui_cloudflare_api_token), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.ui_only_needed_to_edit_hostnames),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                Spacer(Modifier.height(8.dp))
                ActionButton(
                    stringResource(if (showPermissions) R.string.tunnel_hide_permissions else R.string.tunnel_show_permissions),
                    if (showPermissions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    onClick = { showPermissions = !showPermissions },
                )
                if (showPermissions) {
                    Text(
                        stringResource(R.string.ui_dashboard_my_profile_api_tokens),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Accent.copy(alpha = 0.06f))
                            .border(1.dp, Accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.ui_create_two_policies),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                        Text(
                            stringResource(R.string.ui_in_the_policies_section_choose),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(stringResource(R.string.ui_account_policy), style = MaterialTheme.typography.labelMedium, color = Accent)
                        PermissionRow("Cloudflare One / Zero Trust", stringResource(R.string.ui_cloudflare_tunnel), stringResource(R.string.ui_edit))
                        PermissionRow("Account & Billing", "Account Settings", "Read")
                        Spacer(Modifier.height(2.dp))
                        Text(stringResource(R.string.ui_zone_policy), style = MaterialTheme.typography.labelMedium, color = Accent)
                        PermissionRow("DNS & Zones", "DNS", stringResource(R.string.ui_edit))
                        PermissionRow("DNS & Zones", "Zone", "Read")
                        Text(
                            stringResource(R.string.ui_if_you_only_see_dns),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.ui_set_the_account_policy_to),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = apiToken,
                    onValueChange = { apiToken = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.ui_cloudflare_api_token)) },
                    visualTransformation = if (revealApi) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                ActionRow {
                    BorderedButton(icon = if (revealApi) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, onClick = { revealApi = !revealApi }) {
                        Text(if (revealApi) stringResource(R.string.ui_hide) else stringResource(R.string.ui_show), color = TextSecondary)
                    }
                    ActionButton(stringResource(R.string.ui_open_api_tokens), Icons.Outlined.OpenInNew, color = TextSecondary) {
                        openUrl(context, "https://dash.cloudflare.com/profile/api-tokens")
                    }
                    BorderedButton(
                        icon = Icons.Outlined.Save,
                        onClick = {
                            controller.tunnels.saveApiToken(apiToken)
                            apiToken = ""
                            revealApi = false
                            showPermissions = false
                            editingApi = false
                        },
                        enabled = apiToken.trim().isNotEmpty(),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = AccentInk),
                    ) {
                        Text(stringResource(R.string.ui_save_connect))
                    }
                }
                if (editingApi) {
                    BorderedButton(icon = Icons.Outlined.Close, onClick = {
                        apiToken = ""
                        revealApi = false
                        showPermissions = false
                        editingApi = false
                    }) {
                        Text(stringResource(R.string.ui_cancel), color = TextSecondary)
                    }
                }
                tunnel.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger)
                }
            }
        } else {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(if (tunnel.loaded) SvcStatus.RUNNING else SvcStatus.ERROR, 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (tunnel.loaded) tunnel.accountName.ifBlank { "Cloudflare" } else stringResource(R.string.ui_not_connected),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            if (tunnel.loaded) {
                                stringResource(R.string.ui_api_token_saved_tunnels_1, (tunnel.tunnels.size).toString(), (tunnel.zones.size).toString())
                            } else {
                                stringResource(R.string.ui_not_connected_882afe6)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (tunnel.loaded) TextSecondary else Danger,
                        )
                    }
                }
                if (tunnel.busy != null) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = Accent,
                        trackColor = TextSecondary.copy(alpha = 0.15f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(tunnel.busy ?: "", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                tunnel.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger)
                }
                Spacer(Modifier.height(8.dp))
                ActionRow {
                    ActionButton(stringResource(R.string.ui_replace), Icons.Outlined.Edit, enabled = tunnel.busy == null) {
                        editingApi = true
                    }
                    ActionButton(stringResource(R.string.ui_refresh), Icons.Outlined.Refresh, enabled = tunnel.busy == null) {
                        controller.tunnels.refresh()
                    }
                    ActionButton(stringResource(R.string.ui_disconnect), Icons.Outlined.LinkOff, enabled = tunnel.busy == null, color = TextSecondary) {
                        confirmDisconnect = true
                    }
                }
            }

            if (tunnel.loaded && tunnel.tunnels.size > 1) {
                Panel {
                    Text(stringResource(R.string.ui_choose_a_tunnel), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.ui_the_app_only_edits_the),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    for (item in tunnel.tunnels) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .selectable(
                                    selected = item.id == tunnel.tunnelId,
                                    enabled = tunnel.busy == null,
                                    role = Role.RadioButton,
                                    onClick = { controller.tunnels.selectTunnel(item.id) },
                                )
                                .heightIn(min = 48.dp)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = item.id == tunnel.tunnelId,
                                onClick = null,
                                enabled = tunnel.busy == null,
                                colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = TextSecondary),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    "${item.id.take(8)} · ${item.status}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            if (tunnel.tunnelId != null) {
                Panel {
                    Text(
                        tunnel.tunnelName.ifBlank { tunnel.tunnelId.orEmpty() },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        stringResource(R.string.ui_tunnel_1_s_cloudflare_pushes, tunnel.tunnelId.orEmpty().take(8)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    BorderedButton(
                        onClick = { controller.tunnels.useForConnector() },
                        icon = Icons.Outlined.Link,
                        enabled = tunnel.busy == null,
                    ) {
                        Text(stringResource(R.string.ui_use_this_tunnel_for_the), color = Accent)
                    }
                    Text(
                        stringResource(R.string.ui_switches_the_running_connector_to),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    Spacer(Modifier.height(12.dp))
                    BorderedButton(
                        onClick = { showAddRoute = true },
                        enabled = tunnel.busy == null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.ui_add_public_route))
                    }
                    if (tunnel.routes.isEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(R.string.ui_no_routes_yet_add_app, (state.webPort).toString()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    } else {
                        Spacer(Modifier.height(8.dp))
                        for (route in tunnel.routes) {
                            RouteRow(
                                route = route,
                                project = projects.firstOrNull { it.port == route.port },
                                test = tunnel.tests[route.hostname],
                                enabled = tunnel.busy == null,
                                onTest = { controller.tunnels.test(route) },
                                onRemove = { controller.tunnels.removeRoute(route.hostname) },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(
                        text = stringResource(R.string.ui_apply_routes),
                        icon = Icons.Outlined.Check,
                        enabled = tunnel.busy == null && tunnel.routes.isNotEmpty(),
                        onClick = { controller.tunnels.applyRoutes() },
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.ui_apply_rewrites_tunnel_ingress_and),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            } else if (tunnel.loaded && tunnel.tunnels.isEmpty()) {
                Panel {
                    Text(stringResource(R.string.ui_no_tunnels_in_this_account), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.ui_create_a_tunnel_in_zero),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        if (tunnel.log.isNotEmpty()) {
            Panel {
                LogCardHeader(
                    title = stringResource(R.string.ui_route_log),
                    lines = tunnel.log,
                    toggleLabel = stringResource(if (showRouteLog) R.string.ui_hide_logs else R.string.ui_show_logs),
                    expanded = showRouteLog,
                    showCopy = showRouteLog,
                    onToggle = { showRouteLog = !showRouteLog },
                )
                if (showRouteLog) LogText(tunnel.log, maxLines = 20, showCopy = false)
            }
        }
    }

    if (showAddRoute) {
        AddRouteDialog(
            controller = controller,
            defaultPort = projects.firstOrNull { it.enabled && it.urlPort != null }?.port
                ?: state.webPort,
            onDismiss = { showAddRoute = false },
        )
    }

    if (confirmDisconnect) {
        AppDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text(stringResource(R.string.ui_disconnect_cloudflare)) },
            text = {
                Text(
                    stringResource(R.string.ui_the_connector_token_stays_saved),
                )
            },
            confirmButton = {
                DialogButton(tone = DialogTone.DESTRUCTIVE, onClick = {
                    confirmDisconnect = false
                    controller.tunnels.disconnect()
                }) {
                    Text(stringResource(R.string.ui_disconnect))
                }
            },
            dismissButton = {
                DialogButton(tone = DialogTone.SECONDARY, onClick = { confirmDisconnect = false }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }
}

@Composable
private fun RouteRow(
    route: TunnelRoute,
    project: Project?,
    test: String?,
    enabled: Boolean,
    onTest: () -> Unit,
    onRemove: () -> Unit,
) {
    Column {
        Text(route.hostname, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(
            "→ 127.0.0.1:${route.port}" + (project?.let { " · ${it.name}" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        ActionRow {
            ActionButton(stringResource(R.string.ui_test), Icons.Outlined.NetworkCheck, enabled = enabled, color = TextSecondary, onClick = onTest)
            ActionButton(stringResource(R.string.ui_remove), Icons.Outlined.DeleteOutline, enabled = enabled, color = Danger, onClick = onRemove)
        }
        test?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (it.contains("HTTP 2") || it.contains("HTTP 3")) TextSecondary else Danger,
            )
        }
        Spacer(Modifier.height(6.dp))
        androidx.compose.material3.HorizontalDivider(color = Line.copy(alpha = 0.6f))
    }
}

@Composable
private fun AddRouteDialog(
    controller: ServerController,
    defaultPort: Int,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var hostname by rememberSaveable { mutableStateOf("") }
    var port by rememberSaveable { mutableStateOf(defaultPort.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_add_public_route)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.ui_the_hostname_must_be_in),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = hostname,
                    onValueChange = { hostname = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.ui_hostname)) },
                    placeholder = { Text("app.example.com") },
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it.filter(Char::isDigit) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.ui_local_port)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors(),
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger)
                }
            }
        },
        confirmButton = {
            DialogButton(onClick = {
                val number = port.toIntOrNull()
                if (number == null) {
                    error = context.getString(R.string.ui_port_must_be_a_number)
                    return@DialogButton
                }
                val message = controller.tunnels.addRoute(hostname, number)
                if (message == null) onDismiss() else error = message
            }) {
                Text(stringResource(R.string.ui_add))
            }
        },
        dismissButton = {
            DialogButton(tone = DialogTone.SECONDARY, onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) }
        },
    )
}

@Composable
private fun PermissionRow(category: String, group: String, level: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .padding(start = 4.dp),
        ) {
            Text(group, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text(category, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Text(level, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = Line,
    focusedContainerColor = Surface,
    unfocusedContainerColor = Surface,
    cursorColor = Accent,
)

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
