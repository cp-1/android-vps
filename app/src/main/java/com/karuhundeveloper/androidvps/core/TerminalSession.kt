package com.karuhundeveloper.androidvps.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Interactive login shell inside Debian.
 *
 * The shell runs under `script`, which gives it a real PTY even though the app talks to it
 * through pipes. Bash gets normal line editing and colours. The UI renders scrollback,
not a full cursor-addressable screen for interactive programs such as curses.
 * ANSI sequences are kept in the buffer and rendered by the terminal view; only the current
 * line is rewritten on `\r` so progress bars do not flood the transcript.
 */
class TerminalSession(private val proot: Proot, private val paths: Paths) {
    private val _lines = MutableStateFlow(listOf("AndroidVPS terminal", ""))
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val lock = Any()
    private val writeLock = Any()
    @Volatile private var process: Process? = null
    private val output = TerminalBuffer(MAX_LINES)

    fun pid(): Int? = process?.let { Proc.pidOf(it) }

    fun ensureStarted() {
        synchronized(lock) {
            if (process?.isAlive == true) return
            start()
        }
    }

    fun restart() {
        synchronized(lock) {
            val previous = process
            process = null
            _running.value = false
            previous?.let { Proc.killTree(it) }
            start()
        }
    }

    private fun start() {
        output.reset()
        if (!File(paths.rootfs, "bin/bash").exists()) {
            appendLine("Debian is not installed yet.")
            return
        }
        val script = File(paths.rootfs, "usr/bin/script").exists()
        val argv = if (script) {
            listOf("/usr/bin/script", "-q", "-f", "-c", "bash -l", "/dev/null")
        } else {
            listOf("/bin/bash", "-l")
        }
        val p = try {
            proot.start(argv, mapOf("COLUMNS" to "100", "LINES" to "40"))
        } catch (e: Exception) {
            appendLine("Cannot start the shell: ${e.message}")
            return
        }
        process = p
        _running.value = true
        append("\n— new session —\n")
        Thread({ readLoop(p) }, "avps-terminal").apply {
            isDaemon = true
            start()
        }
    }

    private fun readLoop(p: Process) {
        val buf = CharArray(4096)
        try {
            // The reader keeps incomplete UTF-8 sequences between reads.
            p.inputStream.reader(Charsets.UTF_8).use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    synchronized(lock) {
                        if (process === p) append(String(buf, 0, n))
                    }
                }
            }
        } catch (_: Exception) {
        }
        val code = runCatching { p.waitFor() }.getOrDefault(-1)
        synchronized(lock) {
            // The reader for an old shell must not modify a replacement session.
            if (process === p) {
                append("\n[shell exited: $code]\n")
                process = null
                _running.value = false
            }
        }
    }

    // Call only while holding lock, which also serializes clear and session changes.
    private fun appendLine(text: String) = append("$text\n")

    private fun append(chunk: String) {
        _lines.value = output.append(_lines.value, chunk)
    }

    /** Sends one or more lines to the shell. Newlines are converted to carriage returns. */
    fun sendLine(line: String): Boolean {
        val text = line.replace("\r\n", "\n").replace('\r', '\n')
        return write(text.replace("\n", "\r") + "\r")
    }

    fun sendRaw(data: String): Boolean = write(data)

    fun clear() {
        synchronized(lock) {
            output.reset()
            _lines.value = listOf("")
        }
    }

    /** Whole transcript without escape sequences, for the copy action. */
    fun transcript(): String =
        _lines.value.joinToString("\n") { stripAnsi(it) }.trimEnd()

    private fun write(data: String): Boolean = synchronized(writeLock) {
        val p = process ?: return@synchronized false
        if (!p.isAlive) return@synchronized false
        try {
            p.outputStream.write(data.toByteArray(Charsets.UTF_8))
            p.outputStream.flush()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun close() {
        synchronized(lock) {
            process?.let { p -> Proc.killTree(p) }
            process = null
            _running.value = false
        }
    }

    companion object {
        private const val MAX_LINES = 2000

        private val ANSI = Regex(
            "\u001B\\][^\u0007]*(?:\u0007|\u001B\\\\)" +
                "|\u001B\\[[0-9;?]*[ -/]*[@-~]" +
                "|\u001B[()][A-Za-z0-9]" +
                "|\u001B[=>]"
        )

        fun stripAnsi(text: String): String = ANSI.replace(text, "")
    }
}
