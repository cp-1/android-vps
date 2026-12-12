package com.karuhundeveloper.androidvps.core

import android.system.Os
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption

enum class ServicePort(val key: String, val title: String, val defaultPort: Int) {
    WEB("web_port", "Web (nginx / Caddy)", 8080),
    NODE("node_port", "Node.js demo", 3000),
    MARIADB("mariadb_port", "MariaDB", 3306),
    POSTGRES("postgres_port", "PostgreSQL", 5432),
    SSH("ssh_port", "OpenSSH", 2222),
    MCP("mcp_port", "MCP", 8790);

    companion object {
        // Caddy's local admin API is not a public or project listener.
        const val CADDY_ADMIN = 2019
    }
}

internal object ServicePortFiles {
    private data class Edit(val file: File, val old: String, val new: String, val sensitive: Boolean = false)

    fun available(port: Int): Boolean = runCatching {
        ServerSocket().use { socket ->
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(port))
        }
    }.isSuccess

    /**
     * Update just the app-owned default listener / connection entries. Unknown custom web
     * configs fail closed. A failure rolls back files already written before settings change.
     */
    fun apply(root: File, service: ServicePort, oldPort: Int, newPort: Int, validate: () -> Unit) {
        val edits = when (service) {
            ServicePort.WEB -> listOfNotNull(
                edit(root, "etc/nginx/sites-available/default") { text ->
                    replaceRequired(text, Regex("(?m)^(\\s*listen\\s+(?:\\[::\\]:)?)$oldPort(\\s+default_server\\s*;)")) { match ->
                        match.groupValues[1] + newPort + match.groupValues[2]
                    }
                },
                edit(root, "etc/caddy/Caddyfile") { text ->
                    replaceRequired(text, Regex("(?m)^:$oldPort(\\s+\\{\\s*)$")) { match ->
                        ":$newPort" + match.groupValues[1]
                    }
                },
            )
            ServicePort.POSTGRES -> listOfNotNull(
                edit(root, "root/.avps/postgres.cnf", sensitive = true) { text ->
                    // This file is AndroidVPS-owned; do not edit PostgreSQL's data or server config.
                    Regex("(?m)^port=[0-9]+\\s*$").replace(text, "port=$newPort")
                },
                edit(root, "root/.pgpass", sensitive = true) { text ->
                    Regex("(?m)^(127[.]0[.]0[.]1:)$oldPort(:\\*:avps:)").replace(text) {
                        it.groupValues[1] + newPort + it.groupValues[2]
                    }
                },
            )
            else -> emptyList()
        }
        val written = mutableListOf<Edit>()
        try {
            for (change in edits) {
                if (change.old == change.new) continue
                write(change, change.new)
                written += change
            }
            validate()
        } catch (e: Exception) {
            val failed = written.asReversed().anyRollbackFailure()
            if (failed) throw IllegalStateException("Could not restore a port configuration file. Check the service log.", e)
            throw e
        }
    }

    private fun List<Edit>.anyRollbackFailure(): Boolean {
        var failed = false
        for (change in this) {
            if (runCatching { write(change, change.old) }.isFailure) failed = true
        }
        return failed
    }

    private fun replaceRequired(text: String, regex: Regex, replacement: (MatchResult) -> String): String {
        check(regex.containsMatchIn(text)) {
            "The web listener config is customized. Restore its managed default listener or edit its port manually."
        }
        return regex.replace(text, replacement)
    }

    private fun edit(root: File, path: String, sensitive: Boolean = false, transform: (String) -> String): Edit? {
        val file = File(root, path)
        if (!Files.exists(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return null
        check(Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) { "Unsupported service config: $path." }
        val old = file.readText()
        return Edit(file, old, transform(old), sensitive)
    }

    private fun write(edit: Edit, text: String) {
        val temp = File.createTempFile(".avps-port-", ".tmp", edit.file.parentFile)
        try {
            // Credentials stay private even while staging the file.
            Os.chmod(temp.path, if (edit.sensitive) 384 else 420)
            temp.writeText(text)
            Files.move(temp.toPath(), edit.file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }
}
