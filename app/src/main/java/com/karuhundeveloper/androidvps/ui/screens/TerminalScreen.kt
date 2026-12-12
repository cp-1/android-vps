package com.karuhundeveloper.androidvps.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.Rootfs
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.ui.TerminalText
import com.karuhundeveloper.androidvps.ui.theme.Accent
import com.karuhundeveloper.androidvps.ui.theme.AccentInk
import com.karuhundeveloper.androidvps.ui.theme.Danger
import com.karuhundeveloper.androidvps.ui.theme.Line
import com.karuhundeveloper.androidvps.ui.theme.Surface
import com.karuhundeveloper.androidvps.ui.theme.SurfaceRaised
import com.karuhundeveloper.androidvps.ui.theme.TextPrimary
import com.karuhundeveloper.androidvps.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TerminalBackground = Color(0xFF07080A)
private val KeyShape = RoundedCornerShape(8.dp)
private data class ShellKey(val label: String, val description: String, val sequence: String)
private val primaryKeys = listOf(
    ShellKey("Ctrl+C", "Control C", "\u0003"),
    ShellKey("Tab", "Tab", "\t"),
    ShellKey("↑", "Up arrow", "\u001b[A"),
    ShellKey("↓", "Down arrow", "\u001b[B"),
    ShellKey("←", "Left arrow", "\u001b[D"),
    ShellKey("→", "Right arrow", "\u001b[C"),
    ShellKey("Esc", "Escape", "\u001b"),
)
private val extraKeys = listOf(
    ShellKey("Ctrl+D", "Control D", "\u0004"),
    ShellKey("Ctrl+Z", "Control Z", "\u001a"),
    ShellKey("Ctrl+L", "Control L", "\u000c"),
    ShellKey("Home", "Home key", "\u001b[H"),
    ShellKey("End", "End key", "\u001b[F"),
    ShellKey("PgUp", "Page up", "\u001b[5~"),
    ShellKey("PgDn", "Page down", "\u001b[6~"),
)

@Composable
fun TerminalScreen(controller: ServerController) {
    val state by controller.state.collectAsStateWithLifecycle()
    val lines by controller.terminal.lines.collectAsStateWithLifecycle()
    val running by controller.terminal.running.collectAsStateWithLifecycle()
    val keepInBackground by controller.terminalInBackground.collectAsStateWithLifecycle()
    val ready = state.phase is Rootfs.Phase.Ready
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var fontSize by remember { mutableStateOf(controller.settings.terminalFontSize) }
    var followOutput by rememberSaveable { mutableStateOf(true) }
    var extraKeysVisible by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmRestart by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var starting by remember { mutableStateOf(ready && !running) }
    var sending by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val bringIntoView = remember { BringIntoViewRequester() }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(ready) {
        if (ready) {
            starting = true
            try {
                withContext(Dispatchers.IO) { controller.terminal.ensureStarted() }
            } finally {
                starting = false
            }
        }
    }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) followOutput = false
        }
    }
    // Observe replacements in the rolling buffer as well as growth; its size is capped.
    LaunchedEffect(lines, followOutput, fontSize) {
        if (followOutput) listState.scrollToItem(lines.size)
    }

    val canSend = ready && running && !starting && !sending

    fun editDraft(value: String) {
        if (value.any { it.isISOControl() }) {
            message = context.getString(R.string.ui_use_one_line_of_plain)
        } else {
            input = value
            message = null
        }
    }

    fun send() {
        if (!ready || !running || starting || sending) return
        if (input.any { it.isISOControl() }) {
            message = context.getString(R.string.ui_use_one_line_of_plain)
            return
        }
        val command = input
        sending = true
        message = null
        scope.launch {
            try {
                val accepted = withContext(Dispatchers.IO) { controller.terminal.sendLine(command) }
                if (accepted && input == command) input = ""
                if (!accepted) message = context.getString(R.string.ui_shell_input_failed_your_draft)
            } finally {
                sending = false
            }
        }
    }

    fun sendKey(key: ShellKey) {
        if (!ready || !running || starting || sending) return
        sending = true
        scope.launch {
            try {
                if (!withContext(Dispatchers.IO) { controller.terminal.sendRaw(key.sequence) }) {
                    message = context.getString(R.string.ui_shell_input_failed)
                }
            } finally {
                sending = false
            }
        }
    }

    fun startShell(restart: Boolean) {
        if (!ready || starting || sending) return
        starting = true
        message = null
        followOutput = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (restart) controller.terminal.restart() else controller.terminal.ensureStarted()
                }
            } finally {
                starting = false
            }
        }
    }

    fun changeFont(delta: Int) {
        fontSize = (fontSize + delta).coerceIn(9, 22)
        controller.settings.terminalFontSize = fontSize
    }

    fun copyTranscript() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("AndroidVPS terminal", controller.terminal.transcript())
        clip.description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, context.getString(R.string.ui_transcript_copied), Toast.LENGTH_SHORT).show()
    }

    fun pasteClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount == 0) return
        editDraft(input + clip.getItemAt(0).coerceToText(context).toString().trimEnd('\r', '\n'))
        focusRequester.requestFocus()
        keyboard?.show()
    }

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val active = ready && running && !starting
            Box(Modifier.size(7.dp).clip(CircleShape).background(if (active) Accent else TextSecondary))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.ui_debian_shell),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    when {
                        !ready -> stringResource(R.string.ui_install_debian_from_home)
                        starting -> "Starting…"
                        active -> stringResource(R.string.ui_running_bash_1_s_sp, (fontSize).toString())
                        else -> stringResource(R.string.ui_stopped)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) Accent else TextSecondary,
                )
            }
            if (ready && !running && !starting) {
                TextButton(onClick = { startShell(restart = false) }) { Text(stringResource(R.string.ui_start)) }
            }
            IconButton(onClick = { keyboard?.hide() }) {
                Icon(Icons.Outlined.KeyboardHide, contentDescription = stringResource(R.string.ui_hide_keyboard), tint = TextSecondary)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.ui_terminal_options), tint = TextPrimary)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (keepInBackground) stringResource(R.string.ui_stop_keeping_shell_in_background) else stringResource(R.string.ui_keep_shell_in_background)) },
                        onClick = {
                            menuOpen = false
                            message = controller.keepTerminalInBackground(!keepInBackground)
                        },
                        enabled = running || keepInBackground,
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_paste_into_command)) },
                        onClick = { menuOpen = false; pasteClipboard() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_copy_transcript)) },
                        onClick = { menuOpen = false; copyTranscript() },
                        enabled = lines.any { it.isNotBlank() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (followOutput) stringResource(R.string.ui_pause_auto_scroll) else stringResource(R.string.ui_follow_latest_output)) },
                        onClick = { menuOpen = false; followOutput = !followOutput },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_smaller_text_1_s_sp, (fontSize).toString())) },
                        onClick = { changeFont(-1) },
                        enabled = fontSize > 9,
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_larger_text_1_s_sp, (fontSize).toString())) },
                        onClick = { changeFont(1) },
                        enabled = fontSize < 22,
                    )
                    DropdownMenuItem(
                        text = { Text(if (extraKeysVisible) stringResource(R.string.ui_show_common_keys) else stringResource(R.string.ui_show_extra_keys)) },
                        onClick = { menuOpen = false; extraKeysVisible = !extraKeysVisible },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_clear_transcript)) },
                        onClick = { menuOpen = false; confirmClear = true },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_restart_shell)) },
                        onClick = { menuOpen = false; confirmRestart = true },
                        enabled = ready && running && !starting && !sending,
                    )
                }
            }
        }

        SelectionContainer(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(TerminalBackground)
                .border(1.dp, Line, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(lines) { line ->
                    TerminalText(line, fontSize = fontSize.sp)
                }
                // A target after the last line also works if the last item wraps past the viewport.
                item { Spacer(Modifier.height(1.dp)) }
            }
        }

        if (!followOutput) {
            TextButton(
                onClick = { followOutput = true },
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.ui_jump_to_latest), color = Accent) }
        }
        Row(
            modifier = Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            (if (extraKeysVisible) extraKeys else primaryKeys).forEach { key ->
                TextButton(
                    onClick = { sendKey(key) },
                    enabled = canSend,
                    modifier = Modifier.border(1.dp, Line, KeyShape)
                        .semantics { contentDescription = key.description },
                    shape = KeyShape,
                ) {
                    Text(key.label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        message?.let {
            Text(
                it,
                modifier = Modifier.padding(bottom = 4.dp),
                color = Danger,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { editDraft(it) },
                modifier = Modifier.weight(1f)
                    .focusRequester(focusRequester)
                    .bringIntoViewRequester(bringIntoView)
                    .onFocusChanged {
                        if (it.isFocused) scope.launch { bringIntoView.bringIntoView() }
                    },
                label = { Text(stringResource(R.string.ui_command)) },
                placeholder = { Text(if (ready) stringResource(R.string.ui_type_a_command) else stringResource(R.string.ui_debian_is_not_installed)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    color = TextPrimary,
                ),
                keyboardOptions = KeyboardOptions(
                    imeAction = if (canSend) ImeAction.Send else ImeAction.Done,
                    keyboardType = KeyboardType.Ascii,
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                ),
                keyboardActions = KeyboardActions(onSend = { send() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = Line,
                    focusedContainerColor = Surface,
                    unfocusedContainerColor = Surface,
                    cursorColor = Accent,
                ),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { send() },
                enabled = canSend,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Accent,
                    contentColor = AccentInk,
                    disabledContainerColor = SurfaceRaised,
                    disabledContentColor = TextSecondary,
                ),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = stringResource(R.string.ui_send_command), modifier = Modifier.size(20.dp))
            }
        }
    }

    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text(stringResource(R.string.ui_restart_the_shell)) },
            text = { Text(stringResource(R.string.ui_this_ends_the_current_shell)) },
            confirmButton = {
                TextButton(onClick = { confirmRestart = false; startShell(restart = true) }) { Text(stringResource(R.string.ui_restart)) }
            },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.ui_clear_the_transcript)) },
            text = { Text(stringResource(R.string.ui_this_removes_buffered_output_but)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    controller.terminal.clear()
                    followOutput = true
                }) { Text(stringResource(R.string.ui_clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}
