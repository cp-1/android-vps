package com.karuhundeveloper.androidvps.core

import android.content.Context
import com.karuhundeveloper.androidvps.service.ServerService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

enum class RuntimeKind(val label: String, val key: String) {
    PHP("PHP", "php"),
    NODE("Node.js", "node"),
    GO("Go", "go"),
    PYTHON("Python", "python"),
    CADDY("Caddy", "caddy"),
    MARIADB("MariaDB", "mariadb"),
    POSTGRES("PostgreSQL", "postgres"),
    SSH("OpenSSH", "ssh"),
    SUPERVISOR("Supervisor", "supervisor"),
}

data class RuntimeUi(
    val id: String,
    val kind: RuntimeKind,
    val version: String,
    val label: String,
    val installed: Boolean,
    val isDefault: Boolean = false,
    val detail: String = "",
)

internal enum class PhpExtensionAction(val command: String, val label: String) {
    INSTALL("install", "Install"),
    ENABLE("enable", "Enable"),
    DISABLE("disable", "Disable"),
}

internal enum class PhpExtensionSapi(val argument: String, val label: String) {
    CLI("cli", "CLI"),
    FPM("fpm", "FPM"),
}

internal data class PhpExtensionInventory(
    val version: String,
    val cli: Set<String> = emptySet(),
    val fpm: Set<String> = emptySet(),
    val registered: Set<String> = emptySet(),
    val readable: Boolean = false,
    val notice: String? = null,
    val error: String? = null,
)

internal val phpExtensionCatalog = listOf(
    "bcmath", "curl", "gd", "gmp", "imagick", "intl", "ldap", "mbstring", "redis", "soap", "xsl", "zip",
)

/**
 * Installs and removes language runtimes and daemons inside the Debian rootfs.
 * Downloads happen through the guest's curl/apt so the app needs no extra permissions.
 */
class RuntimeManager(
    private val ctx: Context,
    private val paths: Paths,
    private val proot: Proot,
    private val rootfs: Rootfs,
    private val serviceEnv: () -> Map<String, String> = { emptyMap() },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = ctx.getSharedPreferences("avps_runtimes", Context.MODE_PRIVATE)

    private val _runtimes = MutableStateFlow<List<RuntimeUi>>(emptyList())
    private val _busy = MutableStateFlow<String?>(null)
    private val _log = MutableStateFlow<List<String>>(emptyList())
    private val _phpExtensions = MutableStateFlow<PhpExtensionInventory?>(null)

    val state: StateFlow<List<RuntimeUi>> = _runtimes.asStateFlow()
    val busy: StateFlow<String?> = _busy.asStateFlow()
    val log: StateFlow<List<String>> = _log.asStateFlow()
    internal val phpExtensions = _phpExtensions.asStateFlow()

    /** Called after a default version changes so running services can be restarted. */
    var onDefaultChanged: ((RuntimeKind) -> Unit)? = null

    /** Called after any successful install or removal so the service list can be rebuilt. */
    var onChanged: (() -> Unit)? = null

    init {
        refresh()
    }

    fun refresh() {
        _runtimes.value = detect()
        ensureDefaults()
    }

    fun catalog(): List<RuntimeUi> {
        val installed = _runtimes.value
        val result = installed.toMutableList()
        for (kind in RuntimeKind.entries) {
            for (version in available(kind)) {
                if (installed.none { it.kind == kind && it.version == version }) {
                    result += RuntimeUi(
                        id = idOf(kind, version),
                        kind = kind,
                        version = version,
                        label = labelOf(kind, version),
                        installed = false,
                        detail = "Not installed",
                    )
                }
            }
        }
        return result.sortedWith(compareBy({ it.kind.ordinal }, { it.version }))
    }

    fun availableVersions(kind: RuntimeKind): List<String> = available(kind)

    fun installed(kind: RuntimeKind): List<String> =
        _runtimes.value.filter { it.kind == kind }.map { it.version }

    fun isInstalled(kind: RuntimeKind): Boolean = _runtimes.value.any { it.kind == kind }

    fun defaultVersion(kind: RuntimeKind): String? = prefs.getString("default_${kind.key}", null)

    fun setDefault(kind: RuntimeKind, version: String) {
        if (!_busy.compareAndSet(null, idOf(kind, version))) return
        scope.launch {
            try {
                prefs.edit().putString("default_${kind.key}", version).apply()
                refresh()
                if (kind == RuntimeKind.PHP || kind == RuntimeKind.NODE || kind == RuntimeKind.GO) {
                    runAction(kind, "default", version)
                    onDefaultChanged?.invoke(kind)
                }
            } finally {
                _busy.value = null
            }
        }
    }

    fun install(kind: RuntimeKind, version: String) {
        if (!rootfs.installed || !_busy.compareAndSet(null, idOf(kind, version))) return
        _log.value = emptyList()
        val work = acquirePackageWork("Installing ${labelOf(kind, version)}…") ?: return
        scope.launch {
            try {
                work.awaitForeground()
                append("Installing ${labelOf(kind, version)}…")
                val ok = runAction(kind, "install", version)
                if (ok) refresh()
                if (ok && (kind == RuntimeKind.PHP || kind == RuntimeKind.NODE || kind == RuntimeKind.GO)) {
                    val detected = installed(kind).lastOrNull()
                    if (defaultVersion(kind) == null && detected != null) {
                        prefs.edit().putString("default_${kind.key}", detected).apply()
                        runAction(kind, "default", detected)
                        onDefaultChanged?.invoke(kind)
                    }
                }
                append(if (ok) "${labelOf(kind, version)} ready." else "Install failed. Check the log above.")
                if (ok) onChanged?.invoke()
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append("!! ${e.message ?: "Package operation failed."}")
            } finally {
                work.close()
                _busy.value = null
            }
        }
    }

    fun repairMariaDbLogin() {
        if (!rootfs.installed || !_busy.compareAndSet(null, "mariadb:repair")) return
        _log.value = emptyList()
        val work = acquirePackageWork("Repairing MariaDB app login…") ?: return
        scope.launch {
            try {
                work.awaitForeground()
                append("Checking MariaDB app login…")
                val ok = runAction(RuntimeKind.MARIADB, "repair", "")
                append(if (ok) "MariaDB app login ready. Start MariaDB in Processes." else "MariaDB repair failed. Check the runtime log.")
                onChanged?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append("!! ${e.message ?: "MariaDB repair failed."}")
            } finally {
                work.close()
                _busy.value = null
            }
        }
    }

    fun uninstall(kind: RuntimeKind, version: String) {
        if (!rootfs.installed || !_busy.compareAndSet(null, idOf(kind, version))) return
        _log.value = emptyList()
        val work = acquirePackageWork("Removing ${labelOf(kind, version)}…") ?: return
        scope.launch {
            try {
                work.awaitForeground()
                append("Removing ${labelOf(kind, version)}…")
                val ok = runAction(kind, "uninstall", version)
                if (ok && defaultVersion(kind) == version) {
                    prefs.edit().remove("default_${kind.key}").apply()
                }
                if (ok && kind == RuntimeKind.PHP) _phpExtensions.value = null
                append(if (ok) "Removed." else "Remove failed.")
                if (ok) onChanged?.invoke()
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append("!! ${e.message ?: "Package operation failed."}")
            } finally {
                work.close()
                _busy.value = null
            }
        }
    }

    // Called after claiming the runtime busy flag; on failure this releases it.
    private fun acquirePackageWork(label: String): ServerService.WorkLease? = try {
        ServerService.acquireWork(ctx, label, packageWork = true)
    } catch (e: Exception) {
        append("!! ${e.message ?: "Open AndroidVPS and retry the package operation."}")
        _busy.value = null
        null
    }

    internal fun refreshPhpExtensions(version: String) = runPhpExtensionTask(version) {
        _phpExtensions.value = inspectPhpExtensions(version)
    }

    internal fun changePhpExtension(
        version: String,
        name: String,
        action: PhpExtensionAction,
        sapi: PhpExtensionSapi?,
    ) {
        if (name !in phpExtensionCatalog || (action == PhpExtensionAction.INSTALL) != (sapi == null)) return
        val packageLabel = if (action == PhpExtensionAction.INSTALL) "Installing PHP $name…" else null
        runPhpExtensionTask(version, packageLabel) {
            append("${action.label} $name for PHP $version${sapi?.let { " (${it.label})" }.orEmpty()}…")
            val ok = runPhpExtensionScript(action.command, version, name, sapi?.argument.orEmpty(), onLine = ::append)
            val inventory = inspectPhpExtensions(version)
            _phpExtensions.value = if (ok) {
                inventory.copy(notice = if (action == PhpExtensionAction.INSTALL) {
                    "Package installed. Check CLI and FPM below."
                } else {
                    "${sapi?.label} configuration updated."
                })
            } else {
                inventory.copy(error = "Could not verify this change. Review the operation log and current status.")
            }
        }
    }

    private fun runPhpExtensionTask(version: String, packageLabel: String? = null, operation: () -> Unit) {
        if (!rootfs.installed || !PHP_VERSION.matches(version) || version !in installed(RuntimeKind.PHP)) return
        if (!_busy.compareAndSet(null, "php-extensions:$version")) return
        _log.value = emptyList()
        val work = if (packageLabel == null) null else acquirePackageWork(packageLabel)
        if (packageLabel != null && work == null) {
            reportPhpTaskError(version)
            return
        }
        scope.launch {
            try {
                work?.awaitForeground()
                operation()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append("!! ${e.message ?: "PHP extension operation failed."}")
                reportPhpTaskError(version)
            } finally {
                work?.close()
                _busy.value = null
            }
        }
    }

    private fun reportPhpTaskError(version: String) {
        val previous = _phpExtensions.value?.takeIf { it.version == version } ?: PhpExtensionInventory(version)
        _phpExtensions.value = previous.copy(notice = null, error = "Could not complete this PHP operation. Review the operation log.")
    }

    private fun inspectPhpExtensions(version: String): PhpExtensionInventory {
        val cli = mutableSetOf<String>()
        val fpm = mutableSetOf<String>()
        val registered = mutableSetOf<String>()
        val ok = runPhpExtensionScript("inspect", version) { line ->
            val value = line.substringAfter(':').trim().lowercase(Locale.ROOT)
            when {
                line.startsWith("CLI:") -> cli.add(value)
                line.startsWith("FPM:") -> fpm.add(value)
                line.startsWith("INI:") -> registered.add(value)
                else -> append(line)
            }
        }
        val readable = ok && cli.isNotEmpty() && fpm.isNotEmpty()
        return PhpExtensionInventory(
            version = version,
            cli = cli,
            fpm = fpm,
            registered = registered,
            readable = readable,
            error = if (readable) null else "Could not read both PHP module lists. Review the operation log and refresh.",
        )
    }

    private fun runPhpExtensionScript(
        action: String,
        version: String,
        name: String = "",
        sapi: String = "",
        onLine: (String) -> Unit,
    ): Boolean = try {
        val asset = "php-extensions.sh"
        copyScript(asset)
        proot.run(
            listOf("/bin/sh", "/mnt/shared/scripts/$asset", action, version, name, sapi),
            onLine = onLine,
        ) == 0
    } catch (e: Exception) {
        append("!! ${e.message}")
        false
    }

    fun phpSocket(version: String): String = "/run/php/php$version-fpm.sock"

    fun phpFpmBinary(version: String): String = "/usr/sbin/php-fpm$version"

    fun phpCli(version: String): String = "/usr/bin/php$version"

    fun nodeBin(version: String): String {
        val v = if (version.startsWith("v")) version else "v$version"
        return "/root/.nvm/versions/node/$v/bin/node"
    }

    fun nodeNpm(version: String): String {
        val v = if (version.startsWith("v")) version else "v$version"
        return "/root/.nvm/versions/node/$v/bin/npm"
    }

    fun goBin(version: String): String = "/root/.gvm/versions/go$version/bin/go"

    fun pythonBin(version: String): String {
        val base = File(paths.rootfs, "root/.local/share/uv/python")
        val dir = base.listFiles()?.firstOrNull { it.name.contains(version) }
        return if (dir != null) "/root/.local/share/uv/python/${dir.name}/bin/python3" else "/usr/bin/python3"
    }

    private fun runAction(kind: RuntimeKind, action: String, version: String): Boolean {
        if (!rootfs.installed) return false
        return try {
            copyScript("runtime.sh")
            val rc = proot.run(
                listOf("/bin/sh", "/mnt/shared/scripts/runtime.sh", kind.key, action, version),
                serviceEnv(),
            ) { line -> append(line) }
            rc == 0
        } catch (e: Exception) {
            append("!! ${e.message}")
            false
        }
    }

    private fun copyScript(asset: String) {
        val script = File(paths.scripts, asset)
        ctx.assets.open("scripts/$asset").use { input ->
            script.outputStream().use { input.copyTo(it) }
        }
        script.setExecutable(true)
    }

    private fun append(line: String) {
        val clean = line.trimEnd()
        if (clean.isEmpty()) return
        _log.update { (it + clean).takeLast(300) }
    }

    private fun ensureDefaults() {
        for (kind in listOf(RuntimeKind.PHP, RuntimeKind.NODE, RuntimeKind.GO)) {
            if (defaultVersion(kind) == null) {
                val versions = installed(kind)
                versions.maxOrNull()?.let { prefs.edit().putString("default_${kind.key}", it).apply() }
            }
        }
    }

    private fun detect(): List<RuntimeUi> {
        if (!rootfs.installed) return emptyList()
        val list = mutableListOf<RuntimeUi>()

        File(paths.rootfs, "etc/php").listFiles()
            ?.filter { it.isDirectory && File(it, "fpm/php-fpm.conf").exists() }
            ?.sortedBy { it.name }
            ?.forEach { dir ->
                list += RuntimeUi(
                    id = idOf(RuntimeKind.PHP, dir.name),
                    kind = RuntimeKind.PHP,
                    version = dir.name,
                    label = "PHP ${dir.name}",
                    installed = true,
                    isDefault = defaultVersion(RuntimeKind.PHP) == dir.name,
                    detail = "/usr/sbin/php-fpm${dir.name}",
                )
            }

        File(paths.rootfs, "root/.nvm/versions/node").listFiles()
            ?.map { it.name.removePrefix("v") }
            ?.sortedWith(compareBy { it.toDoubleOrNull() ?: 0.0 })
            ?.forEach { version ->
                list += RuntimeUi(
                    id = idOf(RuntimeKind.NODE, version),
                    kind = RuntimeKind.NODE,
                    version = version,
                    label = "Node $version",
                    installed = true,
                    isDefault = defaultVersion(RuntimeKind.NODE) == version,
                    detail = "/root/.nvm/versions/node/v$version/bin/node",
                )
            }

        File(paths.rootfs, "root/.gvm/versions").listFiles()
            ?.filter { it.name.startsWith("go") }
            ?.map { it.name.removePrefix("go") }
            ?.sortedWith(compareBy { it })
            ?.forEach { version ->
                list += RuntimeUi(
                    id = idOf(RuntimeKind.GO, version),
                    kind = RuntimeKind.GO,
                    version = version,
                    label = "Go $version",
                    installed = true,
                    isDefault = defaultVersion(RuntimeKind.GO) == version,
                    detail = "/root/.gvm/versions/go$version",
                )
            }

        File(paths.rootfs, "root/.local/share/uv/python").listFiles()
            ?.mapNotNull { dir ->
                Regex("(\\d+\\.\\d+\\.\\d+)").find(dir.name)?.value
            }
            ?.distinct()
            ?.sortedWith(compareBy { it })
            ?.forEach { version ->
                list += RuntimeUi(
                    id = idOf(RuntimeKind.PYTHON, version),
                    kind = RuntimeKind.PYTHON,
                    version = version,
                    label = "Python $version",
                    installed = true,
                    detail = "/root/.local/share/uv/python",
                )
            }

        if (File(paths.rootfs, "usr/local/bin/caddy").exists()) {
            list += RuntimeUi("caddy", RuntimeKind.CADDY, "2.10.0", "Caddy", true, detail = "/usr/local/bin/caddy")
        }
        if (File(paths.rootfs, "usr/sbin/mariadbd").exists() || File(paths.rootfs, "usr/sbin/mysqld").exists()) {
            list += RuntimeUi("mariadb", RuntimeKind.MARIADB, "system", "MariaDB", true, detail = "/usr/sbin/mariadbd")
        }
        File(paths.rootfs, "usr/lib/postgresql").listFiles()
            ?.filter { it.name.toIntOrNull() != null }
            ?.maxByOrNull { it.name.toInt() }
            ?.let { dir ->
                list += RuntimeUi(
                    "postgres", RuntimeKind.POSTGRES, dir.name, "PostgreSQL ${dir.name}", true,
                    detail = "/var/lib/postgresql/${dir.name}/main",
                )
            }
        if (File(paths.rootfs, "usr/sbin/sshd").exists()) {
            list += RuntimeUi("ssh", RuntimeKind.SSH, "system", "OpenSSH", true, detail = "/usr/sbin/sshd")
        }
        if (File(paths.rootfs, "usr/bin/supervisord").exists()) {
            list += RuntimeUi("supervisor", RuntimeKind.SUPERVISOR, "system", "Supervisor", true, detail = "/usr/bin/supervisord")
        }
        return list
    }

    private fun available(kind: RuntimeKind): List<String> = when (kind) {
        RuntimeKind.PHP -> listOf("8.1", "8.2", "8.3", "8.4", "8.5", "8.6")
        RuntimeKind.NODE -> listOf("18", "20", "22", "24")
        RuntimeKind.GO -> listOf("1.22.12", "1.23.6", "1.24.4")
        RuntimeKind.PYTHON -> listOf("3.10", "3.11", "3.12", "3.13")
        RuntimeKind.CADDY -> listOf("2.10.0")
        RuntimeKind.MARIADB, RuntimeKind.POSTGRES, RuntimeKind.SSH, RuntimeKind.SUPERVISOR -> listOf("")
    }

    private fun idOf(kind: RuntimeKind, version: String): String = "${kind.key}:$version"

    private fun labelOf(kind: RuntimeKind, version: String): String = when (kind) {
        RuntimeKind.PHP -> "PHP $version"
        RuntimeKind.NODE -> "Node $version"
        RuntimeKind.GO -> "Go $version"
        RuntimeKind.PYTHON -> "Python $version"
        RuntimeKind.CADDY -> "Caddy"
        RuntimeKind.MARIADB -> "MariaDB"
        RuntimeKind.POSTGRES -> "PostgreSQL"
        RuntimeKind.SSH -> "OpenSSH"
        RuntimeKind.SUPERVISOR -> "Supervisor"
    }
    private companion object {
        val PHP_VERSION = Regex("""[0-9]+\.[0-9]+""")
    }
}
