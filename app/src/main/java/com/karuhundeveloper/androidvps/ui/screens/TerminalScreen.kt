package com.karuhundeveloper.androidvps.ui.screens

import android.content.ClipboardManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.androidvps.R
import com.karuhundeveloper.androidvps.core.Rootfs
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.ui.AppDialog
import com.karuhundeveloper.androidvps.ui.DialogButton
import com.karuhundeveloper.androidvps.ui.DialogTone
import com.karuhundeveloper.androidvps.ui.PageSpacing
import com.karuhundeveloper.androidvps.ui.copyLogToClipboard
import com.termux.terminal.KeyHandler
import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalSession
import com.termux.terminal.TextStyle
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import kotlinx.coroutines.launch

@Composable
fun TerminalScreen(controller: ServerController) {
    val terminal = controller.terminal
    val state by controller.state.collectAsStateWithLifecycle()
    val ready = state.phase is Rootfs.Phase.Ready
    val session by terminal.session.collectAsStateWithLifecycle()
    val running by terminal.running.collectAsStateWithLifecycle()
    val failed by terminal.failed.collectAsStateWithLifecycle()
    val inBackground by controller.terminalInBackground.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val systemDark = isSystemInDarkTheme()
    var fontSize by remember { mutableIntStateOf(controller.settings.terminalFontSize) }
    var theme by remember {
        mutableStateOf(TerminalTheme.entries.find { it.name == controller.settings.terminalTheme } ?: TerminalTheme.SYSTEM)
    }
    val terminalDark = theme == TerminalTheme.DARK || (theme == TerminalTheme.SYSTEM && systemDark)
    val palette = remember(terminalDark) { TerminalPalette.create(terminalDark) }
    val terminalColors = remember(terminalDark) { if (terminalDark) darkColorScheme() else lightColorScheme() }
    val currentPalette by rememberUpdatedState(palette)
    var menu by remember { mutableStateOf(false) }
    var keyPage by rememberSaveable { mutableStateOf(0) }
    var confirmRestart by remember { mutableStateOf(false) }
    var pendingPaste by remember { mutableStateOf<String?>(null) }
    var ctrl by remember { mutableStateOf(false) }
    var alt by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<TerminalView?>(null) }
    var dimensions by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var starting by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val fontPixels = with(density) { fontSize.sp.roundToPx() }

    LaunchedEffect(ready) {
        if (ready) terminal.ensureStarted()
    }

    fun openKeyboard() {
        view?.showTerminalKeyboard()
    }

    fun sendKey(code: Int, modifiers: Int = 0) {
        view?.takeIf { it.currentSession?.isRunning == true && it.mEmulator != null }
            ?.handleKeyCode(code, modifiers)
    }

    fun resizeFont(delta: Int) {
        fontSize = (fontSize + delta).coerceIn(9, 22)
        controller.settings.terminalFontSize = fontSize
    }

    fun restart() {
        if (starting || !ready) return
        starting = true
        dimensions = null
        ctrl = false
        alt = false
        message = null
        scope.launch {
            try {
                terminal.restart()
            } finally {
                starting = false
            }
        }
    }

    fun requestPaste() {
        if (!running) return
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount == 0) return
        val raw = clip.getItemAt(0).text?.toString()?.takeIf { it.isNotEmpty() } ?: return
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        if (text.length > 16_384) {
            message = context.getString(R.string.terminal_paste_too_long)
            return
        }
        if ('\n' in text) pendingPaste = text else session?.emulator?.paste(text)
    }

    MaterialTheme(colorScheme = terminalColors) {
        val shellShape = MaterialTheme.shapes.large
        Column(
            Modifier.fillMaxSize().imePadding().padding(start = 6.dp, top = PageSpacing.Top, end = 6.dp)
                .clip(shellShape)
                .background(palette.background)
                .border(BorderStroke(1.dp, palette.line), shellShape),
        ) {
            val status = when {
                !ready -> stringResource(R.string.ui_install_debian_from_home)
                failed -> stringResource(R.string.terminal_start_failed)
                running -> {
                    val size = dimensions
                    if (size == null) stringResource(R.string.ui_running)
                    else stringResource(R.string.terminal_dimensions, size.first, size.second)
                }
                starting || session == null -> stringResource(R.string.ui_starting)
                else -> stringResource(R.string.ui_stopped)
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(palette.chrome)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.ui_debian_shell),
                    modifier = Modifier.weight(1f),
                    color = palette.foreground,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    status,
                    modifier = Modifier.weight(1f),
                    color = palette.muted,
                    textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().background(palette.chrome)
                    .padding(start = 8.dp, end = 8.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val showStart = ready && !running && !starting && (failed || session != null)
                if (showStart) {
                    TerminalToolbarButton(
                        label = stringResource(R.string.ui_start),
                        icon = Icons.Outlined.PlayArrow,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = ::restart,
                    )
                } else {
                    TerminalToolbarButton(
                        label = stringResource(R.string.terminal_toolbar_keyboard),
                        icon = Icons.Outlined.Keyboard,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        enabled = running,
                        onClick = ::openKeyboard,
                    )
                }
                Box(Modifier.weight(1f)) {
                    TerminalToolbarButton(
                        label = stringResource(R.string.terminal_toolbar_options),
                        icon = Icons.Outlined.MoreVert,
                        palette = palette,
                        modifier = Modifier.fillMaxWidth(),
                    ) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        TerminalTheme.entries.forEach { choice ->
                            DropdownMenuItem(
                                text = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(if (theme == choice) "●" else "○", color = MaterialTheme.colorScheme.primary)
                                        Text(stringResource(choice.label))
                                    }
                                },
                                onClick = {
                                    theme = choice
                                    controller.settings.terminalTheme = choice.name
                                    menu = false
                                },
                                modifier = Modifier.semantics {
                                    toggleableState = if (theme == choice) ToggleableState.On else ToggleableState.Off
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ui_smaller_text_1_s_sp, fontSize.toString())) },
                            onClick = { resizeFont(-1) }, enabled = fontSize > 9,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ui_larger_text_1_s_sp, fontSize.toString())) },
                            onClick = { resizeFont(1) }, enabled = fontSize < 22,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.terminal_paste)) },
                            onClick = { menu = false; requestPaste() }, enabled = running,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ui_copy_transcript)) },
                            onClick = { menu = false; copyLogToClipboard(context, terminal.transcript()) },
                            enabled = session != null,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.terminal_clear_scrollback)) },
                            onClick = { menu = false; terminal.clearScrollback() },
                            enabled = session != null,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ui_jump_to_latest)) },
                            onClick = { menu = false; view?.setTopRow(0); view?.invalidate() },
                            enabled = session != null,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (inBackground) R.string.ui_stop_keeping_shell_in_background else R.string.ui_keep_shell_in_background)) },
                            onClick = { menu = false; message = controller.keepTerminalInBackground(!inBackground) },
                            enabled = running || inBackground,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ui_restart_shell)) },
                            onClick = { menu = false; confirmRestart = true },
                            enabled = ready && running,
                        )
                    }
                }
            }
            HorizontalDivider(color = palette.line)

            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                if (ready) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp),
                        factory = { ctx ->
                            TerminalView(ctx, null).apply {
                                isFocusable = true
                                isFocusableInTouchMode = true
                                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                                view = this
                                setTerminalViewClient(PtyViewClient(
                                    view = this,
                                    palette = { currentPalette },
                                    modifiers = { ctrl to alt },
                                    unModifier = { ctrl = false; alt = false },
                                    scaleFont = ::resizeFont,
                                    onSized = { handle ->
                                        terminal.viewReady(handle)
                                        dimensions = handle?.emulator?.let { it.mColumns to it.mRows }
                                    },
                                    onStartFailed = terminal::viewStartFailed,
                                ))
                            }
                        },
                        update = { native ->
                            terminal.bindView(native, { copyLogToClipboard(context, it) }, ::requestPaste)
                            native.setBackgroundColor(palette.background.toArgb())
                            if (native.tag != fontPixels) {
                                native.setTextSize(fontPixels)
                                native.tag = fontPixels
                            }
                            native.attachSession(session)
                            (native.mClient as PtyViewClient).repaintPalette(palette)
                        },
                        onRelease = { native ->
                            terminal.releaseView(native)
                            if (view === native) view = null
                        },
                    )
                }
                if (!ready || failed) {
                    Text(
                        stringResource(if (failed) R.string.terminal_start_failed else R.string.ui_install_debian_from_home),
                        Modifier.padding(16.dp), color = palette.foreground,
                    )
                } else if (!running && (session == null || starting)) {
                    CircularProgressIndicator(color = palette.foreground)
                }
            }
            message?.let {
                Text(it, Modifier.padding(horizontal = 6.dp, vertical = 4.dp), color = palette.foreground,
                    style = MaterialTheme.typography.labelSmall)
            }
            HorizontalDivider(color = palette.line)
            BoxWithConstraints(Modifier.fillMaxWidth().background(palette.chrome).padding(horizontal = 4.dp)) {
                val keyWidth = terminalKeyWidth()
                val gap = 2.dp
                // ESC, CTRL, ALT and the next-page control remain available on every page.
                val slots = ((maxWidth.value + gap.value) / (keyWidth.value + gap.value)).toInt()
                val perPage = (slots - 4).coerceAtLeast(1)
                val pages = mainKeys.chunked(perPage) + otherKeys.chunked(perPage)
                val page = keyPage.coerceIn(0, pages.lastIndex)
                val scrollFallback = if (slots < 5) Modifier.horizontalScroll(rememberScrollState()) else Modifier
                Row(
                    modifier = scrollFallback.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TerminalKey("ESC", R.string.terminal_key_escape, palette, running) {
                        sendKey(KeyEvent.KEYCODE_ESCAPE)
                        ctrl = false
                        alt = false
                    }
                    TerminalKey("CTRL", R.string.terminal_key_ctrl, palette, running, ctrl) { ctrl = !ctrl; openKeyboard() }
                    TerminalKey("ALT", R.string.terminal_key_alt, palette, running, alt) { alt = !alt; openKeyboard() }
                    pages[page].forEach { key ->
                        TerminalKey(key.label, key.description, palette, running) {
                            val mod = (if (ctrl) KeyHandler.KEYMOD_CTRL else 0) or (if (alt) KeyHandler.KEYMOD_ALT else 0)
                            sendKey(key.code, mod)
                            ctrl = false
                            alt = false
                        }
                    }
                    TerminalKey(if (page == pages.lastIndex) "«" else "»",
                        if (page == pages.lastIndex) R.string.ui_show_common_keys else R.string.ui_show_extra_keys,
                        palette, true) { keyPage = (page + 1) % pages.size }
                }
            }
        }

        pendingPaste?.let { text ->
            AppDialog(
                onDismissRequest = { pendingPaste = null },
                title = { Text(stringResource(R.string.terminal_paste_title)) },
                text = { Text(stringResource(R.string.terminal_paste_warning)) },
                confirmButton = {
                    DialogButton(onClick = {
                        pendingPaste = null
                        if (running) session?.emulator?.paste(text)
                    }) { Text(stringResource(R.string.terminal_paste)) }
                },
                dismissButton = { DialogButton(tone = DialogTone.SECONDARY, onClick = { pendingPaste = null }) { Text(stringResource(R.string.ui_cancel)) } },
            )
        }

        if (confirmRestart) {
            AppDialog(
                onDismissRequest = { confirmRestart = false },
                title = { Text(stringResource(R.string.ui_restart_the_shell)) },
                text = { Text(stringResource(R.string.terminal_restart_warning)) },
                confirmButton = {
                    DialogButton(onClick = { confirmRestart = false; restart() }) { Text(stringResource(R.string.ui_restart)) }
                },
                dismissButton = { DialogButton(tone = DialogTone.SECONDARY, onClick = { confirmRestart = false }) { Text(stringResource(R.string.ui_cancel)) } },
            )
        }
    }
}

private val TerminalPalette.chrome: Color
    get() = line.copy(alpha = 0.22f)

@Composable
private fun TerminalToolbarButton(
    label: String,
    icon: ImageVector,
    palette: TerminalPalette,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).onFocusChanged { focused = it.isFocused },
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(
            if (focused) 2.dp else 1.dp,
            when {
                focused -> palette.foreground
                enabled -> palette.muted
                else -> palette.muted.copy(alpha = 0.45f)
            },
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = palette.foreground,
            disabledContentColor = palette.muted,
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun terminalKeyWidth() = 48.dp + 10.dp * (LocalDensity.current.fontScale.coerceIn(1f, 2f) - 1f)

@Composable
private fun TerminalKey(
    label: String, description: Int, palette: TerminalPalette, enabled: Boolean,
    selected: Boolean = false, onClick: () -> Unit,
) {
    val a11y = stringResource(description)
    val keyWidth = terminalKeyWidth()
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        contentPadding = PaddingValues(horizontal = 2.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, palette.muted.copy(alpha = if (enabled) 0.74f else 0.42f)),
        modifier = Modifier.width(keyWidth).heightIn(min = 48.dp)
            .semantics { contentDescription = a11y },
        colors = if (selected) androidx.compose.material3.ButtonDefaults.textButtonColors(
            containerColor = palette.foreground, contentColor = palette.background,
        ) else palette.buttonColors(),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

private data class TerminalSpecialKey(val label: String, val description: Int, val code: Int)
private val mainKeys = listOf(
    TerminalSpecialKey("TAB", R.string.terminal_key_tab, KeyEvent.KEYCODE_TAB),
    TerminalSpecialKey("←", R.string.terminal_key_left, KeyEvent.KEYCODE_DPAD_LEFT),
    TerminalSpecialKey("↓", R.string.terminal_key_down, KeyEvent.KEYCODE_DPAD_DOWN),
    TerminalSpecialKey("↑", R.string.terminal_key_up, KeyEvent.KEYCODE_DPAD_UP),
    TerminalSpecialKey("→", R.string.terminal_key_right, KeyEvent.KEYCODE_DPAD_RIGHT),
)
private val otherKeys = listOf(
    TerminalSpecialKey("HOME", R.string.terminal_key_home, KeyEvent.KEYCODE_MOVE_HOME),
    TerminalSpecialKey("END", R.string.terminal_key_end, KeyEvent.KEYCODE_MOVE_END),
    TerminalSpecialKey("PGUP", R.string.terminal_key_page_up, KeyEvent.KEYCODE_PAGE_UP),
    TerminalSpecialKey("PGDN", R.string.terminal_key_page_down, KeyEvent.KEYCODE_PAGE_DOWN),
    TerminalSpecialKey("DEL", R.string.terminal_key_delete, KeyEvent.KEYCODE_FORWARD_DEL),
)

private fun TerminalView.showTerminalKeyboard() {
    requestFocus()
    post { context.getSystemService(InputMethodManager::class.java)?.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT) }
}

private class PtyViewClient(
    private val view: TerminalView,
    private val palette: () -> TerminalPalette,
    private val modifiers: () -> Pair<Boolean, Boolean>,
    private val unModifier: () -> Unit,
    private val scaleFont: (Int) -> Unit,
    private val onSized: (TerminalSession?) -> Unit,
    private val onStartFailed: (TerminalSession, Throwable) -> Unit,
) : TerminalViewClient {
    override fun onScale(scale: Float): Float = when {
        scale > 1.12f -> { scaleFont(1); 1f }
        scale < 0.89f -> { scaleFont(-1); 1f }
        else -> scale
    }
    override fun onSingleTapUp(e: MotionEvent) { view.showTerminalKeyboard() }
    override fun shouldBackButtonBeMappedToEscape() = false
    override fun shouldEnforceCharBasedInput() = true
    override fun shouldUseCtrlSpaceWorkaround() = false
    override fun isTerminalViewSelected() = true
    override fun copyModeChanged(copyMode: Boolean) = Unit
    override fun onKeyDown(keyCode: Int, e: KeyEvent, session: TerminalSession) = false
    override fun onKeyUp(keyCode: Int, e: KeyEvent): Boolean {
        if (!e.isSystem && !KeyEvent.isModifierKey(keyCode)) unModifier()
        return false
    }
    override fun onLongPress(event: MotionEvent) = false
    override fun readControlKey() = modifiers().first
    override fun readAltKey() = modifiers().second
    override fun readShiftKey() = false
    override fun readFnKey() = false
    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean {
        unModifier()
        return false
    }
    private var lastPaintedEmulator: com.termux.terminal.TerminalEmulator? = null
    private var lastPaintedPalette: TerminalPalette? = null

    fun repaintPalette(next: TerminalPalette) {
        val emulator = view.mEmulator ?: return
        if (lastPaintedEmulator === emulator && lastPaintedPalette === next) return
        emulator.mColors.setDefaults(next.ansi)
        lastPaintedEmulator = emulator
        lastPaintedPalette = next
        view.invalidate()
    }

    override fun onEmulatorSet() {
        repaintPalette(palette())
        onSized(view.currentSession)
    }
    override fun onSessionStartFailed(session: TerminalSession, error: Throwable) = onStartFailed(session, error)
    override fun logError(tag: String, message: String) { android.util.Log.e(tag, message) }
    override fun logWarn(tag: String, message: String) { android.util.Log.w(tag, message) }
    override fun logInfo(tag: String, message: String) = Unit
    override fun logDebug(tag: String, message: String) = Unit
    override fun logVerbose(tag: String, message: String) = Unit
    override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) { android.util.Log.w(tag, message, e) }
    override fun logStackTrace(tag: String, e: Exception) { android.util.Log.w(tag, e) }
}

private enum class TerminalTheme(val label: Int) {
    SYSTEM(R.string.terminal_theme_system), DARK(R.string.terminal_theme_dark), LIGHT(R.string.terminal_theme_light)
}

private data class TerminalPalette(val background: Color, val foreground: Color, val muted: Color, val line: Color, val ansi: IntArray) {
    @Composable
    fun buttonColors() = androidx.compose.material3.ButtonDefaults.textButtonColors(
        contentColor = foreground, disabledContentColor = muted,
    )

    companion object {
        fun create(dark: Boolean): TerminalPalette {
            val background = if (dark) Color(0xFF101419) else Color(0xFFF8FAFC)
            val foreground = if (dark) Color(0xFFE7ECF2) else Color(0xFF172432)
            val muted = if (dark) Color(0xFF9DAFC3) else Color(0xFF536579)
            val line = if (dark) Color(0xFF2E3540) else Color(0xFFD2DCE6)
            val ansi = TerminalColors.COLOR_SCHEME.mDefaultColors.copyOf()
            val base = if (dark) intArrayOf(
                0x1D232A, 0xF77678, 0x9BCD69, 0xE4B96E, 0x7CA8F7, 0xC99BF1, 0x67C4CA, 0xC4D0DE,
                0x697B8D, 0xFF9092, 0xC2EB91, 0xFFDB91, 0xA8C8FF, 0xE0B7FF, 0x8CE5E9, 0xFFFFFF,
            ) else intArrayOf(
                0x202831, 0x9C1B35, 0x226338, 0x765012, 0x194E9A, 0x763980, 0x12606D, 0x536476,
                0x566478, 0xB52A46, 0x2F7442, 0x875900, 0x265BA6, 0x8C498F, 0x1F7080, 0x151D25,
            )
            base.forEachIndexed { index, rgb -> ansi[index] = rgb or 0xFF000000.toInt() }
            ansi[TextStyle.COLOR_INDEX_BACKGROUND] = background.toArgb()
            ansi[TextStyle.COLOR_INDEX_FOREGROUND] = foreground.toArgb()
            ansi[TextStyle.COLOR_INDEX_CURSOR] = foreground.toArgb()
            return TerminalPalette(background, foreground, muted, line, ansi)
        }
    }
}
