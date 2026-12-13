package com.karuhundeveloper.androidvps.core

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

data class DatabaseCredentials(
    val name: String,
    val user: String,
    val password: String,
    val host: String = "127.0.0.1",
    val port: Int = 3306,
) {
    val url: String get() = "mysql://$user:$password@$host:$port/$name"
}

data class DatabaseState(
    val installed: Boolean = false,
    val running: Boolean = false,
    val configured: Boolean = false,
    val databases: List<String> = emptyList(),
    val credentials: List<DatabaseCredentials> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val log: List<String> = emptyList(),
    val recoveryPoints: List<MariaDbPoint> = emptyList(),
)

/** UI-only event. Durable operation details stay in DatabaseState. */
data class DatabaseNotice(val id: Long, val text: String, val isError: Boolean)

/**
 * Creates and removes MariaDB databases and their app users through the guest client.
 * The server binds to 127.0.0.1; databases are never exposed by the tunnel automatically.
 */
class DatabaseManager(
    private val ctx: Context,
    private val paths: Paths,
    private val proot: Proot,
    private val port: () -> Int = { ServicePort.MARIADB.defaultPort },
) {
    private val _state = MutableStateFlow(DatabaseState(installed = installed(), configured = adminConfigured()))
    val state: StateFlow<DatabaseState> = _state.asStateFlow()

    private val operations = Mutex()
    private val recovery = MariaDbRecovery(paths, proot)

    private val _notice = MutableStateFlow<DatabaseNotice?>(null)
    val notice: StateFlow<DatabaseNotice?> = _notice.asStateFlow()
    // The controller owns this manager across pages. Expiry is not tied to a route's scope.
    private val noticeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var noticeExpiry: Job? = null
    private var nextNoticeId = 0L

    fun dismissNotice(id: Long) {
        _notice.update { previous -> if (previous?.id == id) null else previous }
    }

    /** Call only while operations is held; each operation publishes a fresh identity. */
    private fun publishNotice(text: String, isError: Boolean) {
        noticeExpiry?.cancel()
        val event = DatabaseNotice(++nextNoticeId, text, isError)
        _notice.value = event
        noticeExpiry = if (isError) null else noticeScope.launch {
            delay(4_500)
            dismissNotice(event.id)
        }
    }

    private val secrets by lazy {
        val key = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            ctx,
            "avps_databases",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    init {
        _state.value = _state.value.copy(credentials = loadCredentials())
    }

    fun syncPort() {
        _state.value = _state.value.copy(credentials = loadCredentials())
    }

    fun adminConfigured(): Boolean = File(paths.rootfs, "root/.avps/mariadb.cnf").isFile

    fun installed(): Boolean = File(paths.rootfs, "usr/sbin/mariadbd").exists()

    suspend fun refresh(reportErrors: Boolean = false): Unit = operations.withLock {
        withContext(Dispatchers.IO) {
            refreshLocked()
            if (reportErrors) _state.value.error?.let { publishNotice(it, isError = true) }
        }
    }

    private fun refreshLocked(keepBusy: Boolean = false) {
        val installed = installed()
        if (!installed) {
            _state.value = DatabaseState(
                installed = false, credentials = loadCredentials(), recoveryPoints = recovery.points(), busy = keepBusy,
            )
            return
        }
        if (!adminConfigured()) {
            _state.value = _state.value.copy(
                installed = true, configured = false, running = false, busy = keepBusy,
                error = "MariaDB app login is not configured. Stop MariaDB, then use Repair app login.",
            )
            return
        }
        _state.value = _state.value.copy(installed = true, configured = true, busy = true, error = null)
        var failure: String? = null
        val lines = mutableListOf<String>()
        val code = runSql(
            "SELECT schema_name FROM information_schema.schemata " +
                "WHERE schema_name NOT IN ('information_schema','performance_schema','mysql','sys') " +
                "ORDER BY schema_name;",
            lines = lines,
        ) { failure = it }
        val databases = lines
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.contains("ERROR") }
        _state.value = _state.value.copy(
            installed = true,
            running = code == 0,
            databases = if (code == 0) databases else _state.value.databases,
            credentials = loadCredentials(),
            recoveryPoints = recovery.points(),
            busy = keepBusy,
            error = if (code == 0) null else failure ?: "MariaDB is not running.",
        )
    }

    suspend fun create(name: String, user: String, password: String): String? =
        operations.withLock { createLocked(name, user, password) }

    private suspend fun createLocked(name: String, user: String, password: String): String? =
        withContext(Dispatchers.IO + NonCancellable) {
            val db = name.trim()
            val dbUser = user.trim()
            val invalid = when {
                !validName(db) || db.lowercase() in systemDatabases -> "Use letters, digits and _ (max 32), not a system database name."
                !validName(dbUser) -> "User must be letters, digits and _ (max 32)."
                password.length < 8 || password.any { it.isISOControl() } -> "Use at least 8 characters with no control characters."
                _state.value.databases.any { it == db } -> "Database $db already exists."
                else -> null
            }
            if (invalid != null) {
                _state.value = _state.value.copy(error = invalid, message = null)
                publishNotice(invalid, isError = true)
                return@withContext invalid
            }

            _state.value = _state.value.copy(busy = true, error = null, message = null)
            val escapedPassword = password.replace("\\", "\\\\").replace("'", "''")
            val sql = """
                CREATE DATABASE `$db` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
                CREATE USER '$dbUser'@'localhost' IDENTIFIED BY '$escapedPassword';
                GRANT ALL PRIVILEGES ON `$db`.* TO '$dbUser'@'localhost';
                FLUSH PRIVILEGES;
            """.trimIndent()
            var failure: String? = null
            val log = mutableListOf<String>()
            val code = runSql(sql, lines = log) { failure = it }
            if (code == 0) {
                val credentials = loadCredentials().filterNot { it.name == db } +
                    DatabaseCredentials(name = db, user = dbUser, password = password, port = port())
                saveCredentials(credentials)
                val completed = "Created $db."
                refreshLocked(keepBusy = true)
                _state.value = _state.value.copy(
                    busy = false,
                    message = completed,
                    log = log.takeLast(12),
                )
                publishNotice(completed, isError = false)
                null
            } else {
                val error = failure ?: "MariaDB rejected the statement."
                _state.value = _state.value.copy(busy = false, error = error, log = log.takeLast(12))
                publishNotice(error, isError = true)
                error
            }
        }

    suspend fun checkpoint(name: String) = protect {
        val point = recovery.create(name)
        "Recovery point saved for ${point.database}."
    }

    suspend fun drop(name: String) = protect {
        val point = recovery.drop(name)
        "Removed ${point.database}. Its recovery point and existing database user were kept."
    }

    suspend fun restore(id: String) = protect {
        val point = recovery.restore(id)
        "Restored ${point.database}."
    }

    private suspend fun protect(action: () -> String): Unit = operations.withLock {
        // A confirmed operation must finish reporting even if the user leaves the screen.
        withContext(Dispatchers.IO + NonCancellable) {
            _state.value = _state.value.copy(busy = true, error = null, message = null)
            val result = runCatching(action)
            refreshLocked(keepBusy = true)
            val completed = result.getOrNull()
            val operationError = result.exceptionOrNull()?.let { it.message ?: "Could not complete MariaDB operation." }
            _state.value = _state.value.copy(
                busy = false,
                message = completed,
                error = operationError ?: _state.value.error,
            )
            if (operationError != null) publishNotice(operationError, isError = true)
            else if (completed != null) publishNotice(completed, isError = false)
        }
    }

    suspend fun tables(name: String): List<String> = operations.withLock {
        withContext(Dispatchers.IO) { recovery.tables(name) }
    }

    suspend fun preview(name: String, table: String): MariaDbPreview = operations.withLock {
        withContext(Dispatchers.IO) { recovery.preview(name, table) }
    }

    fun generatePassword(): String {
        val alphabet = "abcdefghijkmnopqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            repeat(18) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    private fun runSql(
        sql: String,
        lines: MutableList<String>,
        onError: (String) -> Unit,
    ): Int = runCatching {
        proot.run(
            listOf(
                "/usr/bin/mariadb",
                "--defaults-extra-file=/root/.avps/mariadb.cnf",
                "--protocol=SOCKET", "--socket=/run/mysqld/mysqld.sock",
                "-N", "-B", "-e", sql,
            ),
            onLine = { line ->
                lines += line
                if (line.contains("ERROR", ignoreCase = true)) onError(line.trim())
            },
        )
    }.getOrElse { error ->
        onError(error.message ?: "Could not start the MariaDB client.")
        -1
    }

    private val systemDatabases = setOf("mysql", "sys", "information_schema", "performance_schema")

    private fun validName(value: String): Boolean = value.matches(Regex("[A-Za-z0-9_]{1,32}"))

    private fun loadCredentials(): List<DatabaseCredentials> = runCatching {
        val raw = secrets.getString("databases", "").orEmpty()
        if (raw.isBlank()) return@runCatching emptyList()
        val array = JSONArray(raw)
        buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    DatabaseCredentials(
                        name = item.optString("name"),
                        user = item.optString("user"),
                        password = item.optString("password"),
                        host = item.optString("host", "127.0.0.1"),
                        port = port(),
                    ),
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun saveCredentials(list: List<DatabaseCredentials>) {
        val array = JSONArray()
        for (item in list) {
            array.put(
                JSONObject()
                    .put("name", item.name)
                    .put("user", item.user)
                    .put("password", item.password)
                    .put("host", item.host)
                    .put("port", item.port),
            )
        }
        runCatching { secrets.edit().putString("databases", array.toString()).apply() }
    }
}
