package com.karuhundeveloper.androidvps.core

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import com.termux.terminal.TerminalSession as PtySession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Owns one persistent Debian session. TerminalView supplies the real dimensions to the PTY
 * and may detach without stopping the shell. The emulator is only accessed on the main thread.
 */
internal class TerminalSession(private val proot: Proot, private val paths: Paths) : TerminalSessionClient {
    private val _session = MutableStateFlow<PtySession?>(null)
    val session: StateFlow<PtySession?> = _session.asStateFlow()
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()
    private val _failed = MutableStateFlow(false)
    val failed: StateFlow<Boolean> = _failed.asStateFlow()
    private val handler = Handler(Looper.getMainLooper())
    private var terminalView: TerminalView? = null
    private var copySelection: ((String) -> Unit)? = null
    private var pasteSelection: (() -> Unit)? = null
    private var generation = 0

    fun pid(): Int? = _session.value?.pid?.takeIf { it > 0 }

    @MainThread
    suspend fun ensureStarted() {
        if (_session.value != null) return
        val token = ++generation
        _failed.value = false
        val launch = try {
            withContext(Dispatchers.IO) {
                if (!File(paths.rootfs, "bin/bash").exists()) return@withContext null
                val command = proot.command(listOf("/bin/bash", "-l"))
                val environment = (System.getenv() + proot.processEnv())
                    .map { (name, value) -> "$name=$value" }.toTypedArray()
                Launch(command.toTypedArray(), environment)
            }
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not prepare Debian", error)
            null
        }
        if (token != generation) return
        if (launch == null) {
            _failed.value = true
        } else {
            _session.value = PtySession(launch.args.first(), paths.files.path, launch.args,
                launch.environment, 2_000, this)
        }
    }

    @MainThread
    suspend fun restart() {
        closeNow()
        ensureStarted()
    }

    @MainThread
    fun bindView(view: TerminalView, onCopy: (String) -> Unit, onPaste: () -> Unit) {
        terminalView = view
        copySelection = onCopy
        pasteSelection = onPaste
    }

    @MainThread
    fun releaseView(view: TerminalView) {
        if (terminalView !== view) return
        terminalView = null
        copySelection = null
        pasteSelection = null
        view.attachSession(null)
    }

    @MainThread
    fun viewReady(session: PtySession?) {
        if (session != null && _session.value === session) _running.value = session.isRunning
    }

    @MainThread
    fun viewStartFailed(session: PtySession, error: Throwable) {
        if (_session.value !== session) return
        Log.w(TAG, "Could not open a Debian PTY", error)
        closeNow()
        _failed.value = true
    }

    @MainThread
    fun clearScrollback() {
        val current = _session.value ?: return
        val emulator = current.emulator ?: return
        if (emulator.isAlternateBufferActive) return
        emulator.screen.clearTranscript()
        terminalView?.setTopRow(0)
        onTextChanged(current)
    }

    @MainThread
    fun transcript(): String = _session.value?.emulator?.screen?.transcriptText.orEmpty()

    fun close() {
        if (Looper.myLooper() == Looper.getMainLooper()) closeNow() else handler.post { closeNow() }
    }

    @MainThread
    private fun closeNow() {
        generation++
        val previous = _session.value
        _session.value = null
        _running.value = false
        previous?.finishIfRunning()
    }

    override fun onTextChanged(changedSession: PtySession) {
        if (terminalView?.currentSession === changedSession) terminalView?.onScreenUpdated()
    }

    override fun onSessionFinished(finishedSession: PtySession) {
        if (_session.value === finishedSession) _running.value = false
    }

    override fun onCopyTextToClipboard(session: PtySession, text: String) {
        if (_session.value === session) copySelection?.invoke(text)
    }

    override fun onPasteTextFromClipboard(session: PtySession) {
        if (_session.value === session) pasteSelection?.invoke()
    }

    override fun onColorsChanged(session: PtySession) = onTextChanged(session)
    override fun onTitleChanged(changedSession: PtySession) = Unit
    override fun onBell(session: PtySession) = Unit
    override fun onTerminalCursorStateChange(state: Boolean) = Unit
    override fun getTerminalCursorStyle(): Int? = null
    override fun logError(tag: String, message: String) { Log.e(tag, message) }
    override fun logWarn(tag: String, message: String) { Log.w(tag, message) }
    override fun logInfo(tag: String, message: String) = Unit
    override fun logDebug(tag: String, message: String) = Unit
    override fun logVerbose(tag: String, message: String) = Unit
    override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) { Log.w(tag, message, e) }
    override fun logStackTrace(tag: String, e: Exception) { Log.w(tag, e) }

    private data class Launch(val args: Array<String>, val environment: Array<String>)

    companion object {
        private const val TAG = "AndroidVPS-Terminal"
    }
}
