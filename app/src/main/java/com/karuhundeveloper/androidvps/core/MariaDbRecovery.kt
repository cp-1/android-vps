package com.karuhundeveloper.androidvps.core

import android.system.Os
import android.system.OsConstants
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

data class MariaDbPoint(
    val id: String,
    val database: String,
    val createdAt: Long,
    val bytes: Long,
)

data class MariaDbPreview(val columns: List<String>, val rows: List<List<String?>>)

/** Only called by DatabaseManager on its serialized IO path. */
internal class MariaDbRecovery(paths: Paths, private val proot: Proot) {
    // Outside the guest filesystem and its /mnt/shared bind. The SQL is not encrypted.
    private val root = File(paths.files, "mariadb-recovery")
    private val commandRoot = paths.files
    private val defaults = "--defaults-extra-file=/root/.avps/mariadb.cnf"

    fun points(): List<MariaDbPoint> = root.listFiles().orEmpty()
        .filter { it.isDirectory && pointId.matches(it.name) }
        .mapNotNull { dir -> runCatching { readPoint(dir.name).point }.getOrNull() }
        .sortedByDescending { it.createdAt }

    fun create(database: String): MariaDbPoint {
        requireDatabase(database)
        val schema = query(
            "SELECT DEFAULT_CHARACTER_SET_NAME, DEFAULT_COLLATION_NAME FROM information_schema.SCHEMATA " +
                "WHERE BINARY SCHEMA_NAME = ${literal(database)};",
        ).singleOrNull()?.split('\t')
        check(schema?.size == 2) { "Database not found." }
        val (charset, collation) = requireNotNull(schema)
        check(optionName.matches(charset) && optionName.matches(collation)) { "Invalid database settings." }
        check(root.isDirectory || root.mkdirs()) { "Could not open recovery storage." }

        val id = UUID.randomUUID().toString()
        val stage = File(root, ".stage-$id")
        check(stage.mkdir()) { "Could not create recovery staging directory." }
        try {
            val sql = File(stage, "payload.sql")
            val dumpCode = runFile(
                listOf(
                    "/usr/bin/mariadb-dump", defaults, "--lock-all-tables", "--routines",
                    "--events", "--triggers", "--hex-blob", "--no-create-db",
                    "--databases", database,
                ),
                output = sql,
            )
            check(dumpCode == 0 && sql.length() > 0) {
                "Could not save recovery point. Check that MariaDB is running and space is available."
            }
            FileOutputStream(sql, true).use { it.fd.sync() }
            val time = System.currentTimeMillis()
            val point = MariaDbPoint(id, database, time, sql.length())
            val metadata = JSONObject()
                .put("database", database).put("createdAt", time).put("bytes", point.bytes)
                .put("charset", charset).put("collation", collation).put("sha256", sha256(sql))
            FileOutputStream(File(stage, "meta.json")).use {
                it.write(metadata.toString().toByteArray(Charsets.UTF_8))
                it.fd.sync()
            }
            syncDirectory(stage)
            check(stage.renameTo(File(root, id))) { "Could not publish recovery point." }
            syncDirectory(root)
            syncDirectory(commandRoot)
            return point
        } finally {
            if (stage.exists()) stage.deleteRecursively()
        }
    }

    fun restore(id: String): MariaDbPoint {
        val record = readPoint(id)
        val db = record.point.database
        check(record.sql.length() == record.point.bytes && sha256(record.sql) == record.sha256) {
            "Recovery point is damaged. Nothing was restored."
        }
        // No IF NOT EXISTS: this reserves the original name and rejects an existing schema
        // even if it was created between the UI confirmation and execution.
        check(client("CREATE DATABASE ${identifier(db)} CHARACTER SET ${record.charset} COLLATE ${record.collation};") == 0) {
            "Cannot create $db. Restore does not overwrite existing databases."
        }
        val code = runFile(listOf("/usr/bin/mariadb", defaults, "--binary-mode", "--database=$db"), input = record.sql)
        check(code == 0) {
            "Restore stopped; $db may contain partial data. The recovery point was kept."
        }
        return record.point
    }

    fun drop(database: String): MariaDbPoint {
        val point = create(database)
        // Never drop users: those users may also own other schemas, and grants can be used after restore.
        check(client("DROP DATABASE ${identifier(database)};") == 0) {
            "MariaDB did not confirm the deletion. The recovery point was kept."
        }
        return point
    }

    fun tables(database: String): List<String> {
        requireDatabase(database)
        return query(
            "SELECT HEX(TABLE_NAME) FROM information_schema.TABLES WHERE BINARY TABLE_SCHEMA = ${literal(database)} " +
                "AND TABLE_TYPE = 'BASE TABLE' ORDER BY TABLE_NAME LIMIT 200;",
        ).map(::decodeHex)
    }

    fun preview(database: String, table: String): MariaDbPreview {
        requireDatabase(database)
        val validTable = query(
            "SELECT 1 FROM information_schema.TABLES WHERE BINARY TABLE_SCHEMA = ${literal(database)} " +
                "AND BINARY TABLE_NAME = ${literal(table)} AND TABLE_TYPE = 'BASE TABLE' LIMIT 1;",
        ).singleOrNull() == "1"
        check(validTable) { "Table no longer exists or is not a base table." }
        val columns = query(
            "SELECT HEX(COLUMN_NAME), DATA_TYPE FROM information_schema.COLUMNS WHERE " +
                "BINARY TABLE_SCHEMA = ${literal(database)} AND BINARY TABLE_NAME = ${literal(table)} " +
                "ORDER BY ORDINAL_POSITION LIMIT 12;",
        ).map { line ->
            val fields = line.split('\t', limit = 2)
            decodeHex(fields[0]) to fields[1]
        }
        check(columns.isNotEmpty()) { "No columns found." }
        val fields = columns.joinToString(", ") { (name, type) ->
            val column = identifier(name)
            if (type in binaryTypes) "CONCAT('0x', HEX(LEFT($column, 24)))"
            else "LEFT(CONVERT($column USING utf8mb4), 160)"
        }
        val data = query(
            "SET SESSION max_statement_time = 5; SELECT JSON_ARRAY($fields) " +
                "FROM ${identifier(database)}.${identifier(table)} LIMIT 25;",
        ).map { row ->
            val json = org.json.JSONArray(row)
            List(columns.size) { index -> if (json.isNull(index)) null else json.getString(index) }
        }
        return MariaDbPreview(columns.map { it.first }, data)
    }

    private fun requireDatabase(database: String) {
        require(dbName.matches(database) && database.lowercase() !in reserved) {
            "Only application databases with letters, digits and underscores are supported."
        }
    }

    private data class Record(
        val point: MariaDbPoint, val sql: File, val sha256: String, val charset: String, val collation: String,
    )

    private fun readPoint(id: String): Record {
        require(pointId.matches(id)) { "Invalid recovery point." }
        val dir = File(root, id)
        val sql = File(dir, "payload.sql")
        val meta = File(dir, "meta.json")
        check(sql.isFile && meta.isFile && meta.length() in 1L..4096L) { "Recovery point is missing." }
        val json = JSONObject(meta.readText())
        val db = json.getString("database")
        requireDatabase(db)
        val charset = json.getString("charset")
        val collation = json.getString("collation")
        val digest = json.getString("sha256")
        val bytes = json.getLong("bytes")
        check(optionName.matches(charset) && optionName.matches(collation) && digestPattern.matches(digest) && bytes > 0) {
            "Recovery point metadata is invalid."
        }
        return Record(MariaDbPoint(id, db, json.getLong("createdAt"), bytes), sql, digest, charset, collation)
    }

    private fun query(sql: String): List<String> {
        val out = mutableListOf<String>()
        val code = proot.run(
            listOf("/usr/bin/mariadb", defaults, "--batch", "--skip-column-names", "--raw", "-e", sql),
        ) { line -> if (out.size < 201) out.add(line) }
        check(code == 0) { "MariaDB could not read the requested data." }
        return out
    }

    private fun client(sql: String): Int = runFile(listOf("/usr/bin/mariadb", defaults, "-e", sql))

    private fun runFile(argv: List<String>, input: File? = null, output: File? = null): Int {
        val builder = ProcessBuilder(proot.command(argv)).directory(commandRoot)
            .redirectError(ProcessBuilder.Redirect.to(File("/dev/null")))
            .redirectOutput(output?.let { ProcessBuilder.Redirect.to(it) } ?: ProcessBuilder.Redirect.to(File("/dev/null")))
        if (input != null) builder.redirectInput(input)
        builder.environment().putAll(proot.processEnv())
        val process = builder.start()
        return try {
            if (input == null) process.outputStream.close()
            check(process.waitFor(5, TimeUnit.MINUTES)) { "MariaDB operation timed out." }
            process.exitValue()
        } finally {
            if (process.isAlive) Proc.killTree(process)
        }
    }

    private fun syncDirectory(dir: File) {
        val fd = Os.open(dir.path, OsConstants.O_RDONLY or OsConstants.O_DIRECTORY, 0)
        try {
            Os.fsync(fd)
        } finally {
            Os.close(fd)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().toHex()
    }

    private fun literal(text: String): String {
        require(text.isNotEmpty() && text.length <= 64 && !text.any { it.isISOControl() })
        return "0x" + text.toByteArray(Charsets.UTF_8).toHex()
    }
    private fun identifier(text: String): String = "`" + text.replace("`", "``") + "`"
    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it.toInt() and 0xff) }
    private fun decodeHex(hex: String): String =
        ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }.toString(Charsets.UTF_8)

    companion object {
        private val dbName = Regex("[A-Za-z0-9_]{1,64}")
        private val optionName = Regex("[A-Za-z0-9_]{1,64}")
        private val pointId = Regex("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")
        private val digestPattern = Regex("[a-f0-9]{64}")
        private val reserved = setOf("mysql", "sys", "information_schema", "performance_schema")
        private val binaryTypes = setOf(
            "binary", "varbinary", "tinyblob", "blob", "mediumblob", "longblob", "geometry", "point",
            "linestring", "polygon", "multipoint", "multilinestring", "multipolygon", "geometrycollection",
        )
    }
}
