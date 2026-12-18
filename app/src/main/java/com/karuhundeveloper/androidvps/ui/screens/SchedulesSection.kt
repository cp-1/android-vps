package com.karuhundeveloper.androidvps.ui.screens

import com.karuhundeveloper.androidvps.ui.AdaptivePair
import androidx.compose.material.icons.outlined.DeleteOutline
import com.karuhundeveloper.androidvps.ui.BorderedChoiceChip
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.AppDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.ScheduledJob
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.core.ServerState
import com.karuhundeveloper.androidvps.ui.ActionButton
import com.karuhundeveloper.androidvps.ui.Divider
import com.karuhundeveloper.androidvps.ui.LogText
import com.karuhundeveloper.androidvps.ui.Panel
import com.karuhundeveloper.androidvps.ui.StatusPill
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Cron jobs, shown on a Services subpage because they are part of the running stack.
 */
@Composable
fun SchedulesSection(state: ServerState, controller: ServerController) {
    val jobs by controller.schedules.jobs.collectAsStateWithLifecycle()
    val busy by controller.schedules.busy.collectAsStateWithLifecycle()
    val message by controller.schedules.message.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showJobDialog by remember { mutableStateOf(false) }
    var logJob by remember { mutableStateOf<ScheduledJob?>(null) }
    var logLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var deleteJob by remember { mutableStateOf<ScheduledJob?>(null) }

    LaunchedEffect(logJob) {
        logLines = emptyList()
        logLines = logJob?.let { job ->
            withContext(Dispatchers.IO) { controller.schedules.readLog(job.id) }
        } ?: emptyList()
    }

    val cron = state.services.firstOrNull { it.id == "cron" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PageSpacing.Content,
        verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
    ) {
        item { ServicePageHeading(ServicesPage.SCHEDULES) }
        item {
            Panel(featured = true, verticalSpace = 8.dp) {
                Text(stringResource(R.string.ui_scheduled_jobs), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                if (cron != null) StatusPill(cron.status, label = statusText(cron.status))
                Text(
                    stringResource(R.string.ui_cron_runs_shell_commands_inside),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                if (jobs.isEmpty()) {
                    Text(
                        stringResource(R.string.ui_no_jobs_yet_add_one),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                ActionButton(
                    stringResource(if (busy == "cron") R.string.ui_installing_cron else R.string.ui_add_job),
                    Icons.Outlined.Add,
                    enabled = busy == null,
                ) { showJobDialog = true }
            }
        }
        items(jobs, key = { it.id }) { job ->
            ScheduleJobCard(
                job = job,
                busy = busy,
                onToggle = { controller.schedules.setEnabled(job.id, it) },
                onRun = { scope.launch { controller.schedules.runNow(job.id) } },
                onLog = { logJob = job },
                onDelete = { deleteJob = job },
            )
        }
    }

    if (showJobDialog) {
        JobDialog(controller = controller, onDismiss = { showJobDialog = false })
    }

    logJob?.let { job ->
        AppDialog(
            onDismissRequest = { logJob = null },
            title = { Text(job.name) },
            text = {
                Column {
                    Text(
                        job.schedule,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    JobLabel(stringResource(R.string.ui_working_directory))
                    JobValue(job.workdir)
                    Spacer(Modifier.height(10.dp))
                    JobLabel(stringResource(R.string.ui_command))
                    JobValue(job.command)
                    Spacer(Modifier.height(10.dp))
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    LogCardHeader(stringResource(R.string.ui_logs), logLines)
                    LogText(logLines, maxLines = 60, showCopy = false)
                }
            },
            confirmButton = {
                DialogButton(onClick = { logJob = null }) {
                    Text(stringResource(R.string.ui_close))
                }
            },
        )
    }

    deleteJob?.let { job ->
        AppDialog(
            onDismissRequest = { deleteJob = null },
            title = { Text(stringResource(R.string.ui_delete_1_s, (job.name).toString())) },
            text = { Text(stringResource(R.string.ui_the_schedule_and_its_log)) },
            confirmButton = {
                DialogButton(tone = DialogTone.DESTRUCTIVE, onClick = {
                    controller.schedules.remove(job.id)
                    deleteJob = null
                }) {
                    Text(stringResource(R.string.ui_delete))
                }
            },
            dismissButton = {
                DialogButton(tone = DialogTone.SECONDARY, onClick = { deleteJob = null }) {
                    Text(stringResource(R.string.ui_cancel))
                }
            },
        )
    }
}

@Composable

private fun ScheduleJobCard(
    job: ScheduledJob,
    busy: String?,
    onToggle: (Boolean) -> Unit,
    onRun: () -> Unit,
    onLog: () -> Unit,
    onDelete: () -> Unit,
) {
    Panel(verticalSpace = 8.dp) {
        Text(job.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        AdaptivePair(
            inlineAt = 280.dp, balanced = true,
            primary = {
                Column {
                    JobLabel(stringResource(R.string.ui_schedule))
                    JobValue(job.schedule)
                }
            },
            secondary = {
                Column {
                    JobLabel(stringResource(R.string.ui_working_directory))
                    JobValue(job.workdir)
                }
            },
        )
        Column {
            JobLabel(stringResource(R.string.ui_command))
            JobValue(job.command, maxLines = 3)
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .toggleable(value = job.enabled, role = Role.Switch, onValueChange = onToggle),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.ui_enable_1_s, job.name),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Switch(
                checked = job.enabled,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AccentInk,
                    checkedTrackColor = Accent,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceRaised,
                ),
            )
        }
        ServiceActionRow {
            ActionButton(
                stringResource(if (busy == job.id) R.string.ui_running_7ef25a7 else R.string.ui_run_now),
                Icons.Outlined.PlayArrow,
                enabled = busy == null,
                onClick = onRun,
            )
            ActionButton(stringResource(R.string.ui_log), Icons.Outlined.Description, color = TextSecondary, onClick = onLog)
            ActionButton(stringResource(R.string.ui_delete), Icons.Outlined.DeleteOutline, enabled = busy == null, color = Danger, onClick = onDelete)
        }
    }
}

@Composable
private fun JobValue(text: String, maxLines: Int = Int.MAX_VALUE) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        color = TextSecondary,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun JobDialog(controller: ServerController, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("0 3 * * *") }
    var command by remember { mutableStateOf("") }
    var workdir by remember { mutableStateOf("/root") }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val presets = listOf(
        "* * * * *" to stringResource(R.string.ui_every_minute),
        "*/5 * * * *" to stringResource(R.string.ui_every_5_min),
        "0 * * * *" to stringResource(R.string.ui_hourly),
        "0 3 * * *" to stringResource(R.string.ui_daily_03_00),
        "0 3 * * 1" to stringResource(R.string.ui_weekly),
        "0 3 1 * *" to stringResource(R.string.ui_monthly),
    )

    AppDialog(
        bodyScrolls = true,
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(stringResource(R.string.ui_new_scheduled_job)) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PageSpacing.Gap),
            ) {
                JobField(
                    label = stringResource(R.string.ui_name),
                    value = name,
                    onValueChange = { name = it.take(48) },
                    placeholder = "nightly-backup",
                )

                ServiceActionRow {
                    presets.forEach { (expression, label) ->
                        BorderedChoiceChip(
                            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                            selected = schedule == expression,
                            onClick = { schedule = expression; error = null },
                            label = { Text(label) },
                        )
                    }
                }
                JobField(
                    label = stringResource(R.string.ui_schedule),
                    value = schedule,
                    onValueChange = { schedule = it.take(64); error = null },
                    placeholder = "0 3 * * *",
                    monospace = true,
                )
                Text(
                    stringResource(R.string.ui_five_fields_minute_hour_day),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )

                JobField(
                    label = stringResource(R.string.ui_command),
                    value = command,
                    onValueChange = { command = it.take(1000); error = null },
                    placeholder = "tar -czf /root/backup.tgz /root/projects",
                    monospace = true,
                    minLines = 2,
                )

                JobField(
                    label = stringResource(R.string.ui_working_directory),
                    value = workdir,
                    onValueChange = { workdir = it.take(200); error = null },
                    placeholder = "/root",
                    monospace = true,
                )

                error?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Danger)
                }
            }
        },
        confirmButton = {
            DialogButton(
                enabled = !saving && name.isNotBlank() && schedule.isNotBlank() && command.isNotBlank(),
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        val failure = controller.schedules.add(name, schedule, command, workdir)
                        saving = false
                        if (failure == null) onDismiss() else error = failure
                    }
                },
            ) {
                Text(if (saving) stringResource(R.string.ui_saving) else stringResource(R.string.ui_create))
            }
        },
        dismissButton = {
            DialogButton(tone = DialogTone.SECONDARY, onClick = onDismiss, enabled = !saving) {
                Text(stringResource(R.string.ui_cancel))
            }
        },
    )
}

@Composable
private fun JobLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
}

@Composable
private fun JobField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    monospace: Boolean = false,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = minLines == 1,
        minLines = minLines,
        maxLines = if (minLines == 1) 1 else 5,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = TextSecondary) },
        textStyle = MaterialTheme.typography.bodyMedium.let {
            if (monospace) it.copy(fontFamily = FontFamily.Monospace) else it
        },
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
