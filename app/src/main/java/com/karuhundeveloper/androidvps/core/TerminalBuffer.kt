package com.karuhundeveloper.androidvps.core

/** Line-oriented scrollback for shell output, not a full cursor-addressable terminal. */
internal class TerminalBuffer(private val maxLines: Int) {
    private var pendingCarriageReturn = false

    fun reset() {
        pendingCarriageReturn = false
    }

    fun append(old: List<String>, chunk: String): List<String> {
        if (chunk.isEmpty()) return old
        val out = ArrayList<String>(old.size + 8)
        if (old.isEmpty()) out.add("") else out.addAll(old)
        val current = StringBuilder(out.last())
        for (ch in chunk) {
            // Defer CR until the next character: CRLF can straddle read boundaries.
            if (pendingCarriageReturn && ch != '\n') current.setLength(0)
            pendingCarriageReturn = ch == '\r'
            when (ch) {
                '\r' -> Unit
                '\n' -> {
                    out[out.lastIndex] = current.toString()
                    out.add("")
                    current.setLength(0)
                }
                '\b' -> if (current.isNotEmpty()) {
                    val last = current.codePointBefore(current.length)
                    current.setLength(current.length - Character.charCount(last))
                }
                else -> current.append(ch)
            }
        }
        out[out.lastIndex] = current.toString()
        if (out.size > maxLines) out.subList(0, out.size - maxLines).clear()
        return out
    }
}
