package com.karuhundeveloper.androidvps.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class BackupResult(
    val file: File,
    val projects: Int,
    val databases: Int,
    val bytes: Long,
)

/**
 * Archives project files, the project manifest, and MariaDB/PostgreSQL dumps into one `.tar.gz`.
 *
 * Project dependency folders (`node_modules`, `vendor`, `.git`) are skipped because they are
 * large and reproducible. Restoring overwrites project folders with the archive contents and
 * imports the manifest, so the app regenerates nginx/Caddy/supervisor config afterwards.
 */
class BackupManager(
    private val paths: Paths,
    private val proot: Proot,
    private val projects: ProjectManager,
    private val rootfs: Rootfs,
    private val postgresPort: () -> Int = { ServicePort.POSTGRES.defaultPort },
) {
    private val operations = Mutex()
    val busy: Boolean get() = operations.isLocked
    private val backupDir = File(paths.rootfs, "root/.avps/backups")

    /** Creates a backup inside Debian and returns the host-side file. */
    suspend fun create(
        includeDatabases: Boolean = true,
        onLine: (String) -> Unit = {},
    ): Result<BackupResult> = operations.withLock { createLocked(includeDatabases, onLine) }

    private suspend fun createLocked(
        includeDatabases: Boolean,
        onLine: (String) -> Unit,
    ): Result<BackupResult> = withContext(Dispatchers.IO) {
        if (!rootfs.installed) return@withContext Result.failure(IllegalStateException("Install Debian first."))
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val scope = if (includeDatabases) "full" else "projects"
        val name = "avps-$scope-$stamp-${UUID.randomUUID()}.tar.gz"
        val manifestText = projects.manifestJson()
        val entries = runCatching { projects.backupManifestProjects(manifestText) }
            .getOrElse { return@withContext Result.failure(it) }
        val sharedSlugs = entries.filter { it.storage == ProjectStorage.SHARED }.joinToString(" ") { it.slug }
        val manifest = File(paths.shared, "backup-manifest.json")
        manifest.writeText(manifestText)

        val script = """
            set -eu
            umask 077
            B=/root/.avps/backups
            mkdir -p "${'$'}B"
            S=${'$'}(mktemp -d "${'$'}B/stage.XXXXXX")
            T="${'$'}B/${name}.part"
            trap 'rm -rf "${'$'}S"; rm -f "${'$'}T"' EXIT
            mkdir -p "${'$'}S/db" "${'$'}S/pg"
            cp /mnt/shared/backup-manifest.json "${'$'}S/manifest.json"
            fail() { echo "${'$'}1" >&2; exit 1; }
            valid_db() {
              case "${'$'}1" in ""|[!a-zA-Z_]*|*[!a-zA-Z0-9_]*) return 1 ;; esac
            }
            count=0
            if [ "$includeDatabases" = true ] && [ -f /root/.avps/mariadb.cnf ]; then
              command -v mariadb-dump >/dev/null || fail 'MariaDB is configured but mariadb-dump is missing.'
              mariadb --defaults-extra-file=/root/.avps/mariadb.cnf --batch --skip-column-names \
                -e "SELECT SCHEMA_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME NOT IN ('information_schema','performance_schema','mysql','sys')" \
                > "${'$'}S/maria.list" || fail 'Cannot list MariaDB databases. Start MariaDB and retry.'
              while IFS= read -r db; do
                valid_db "${'$'}db" || fail 'Cannot archive an unsupported MariaDB database name.'
                mariadb-dump --defaults-extra-file=/root/.avps/mariadb.cnf \
                  --single-transaction --skip-lock-tables -- "${'$'}db" \
                  > "${'$'}S/db/${'$'}db.sql" || fail "MariaDB dump failed: ${'$'}db"
                [ -s "${'$'}S/db/${'$'}db.sql" ] || fail "MariaDB dump is empty: ${'$'}db"
                count=${'$'}((count + 1))
              done < "${'$'}S/maria.list"
            fi
            if [ "$includeDatabases" = true ] && [ -f /root/.avps/postgres.cnf ]; then
              export PGHOST=127.0.0.1 PGPORT=${postgresPort()} PGUSER=avps PGPASSFILE=/root/.pgpass
              command -v pg_dump >/dev/null || fail 'PostgreSQL is configured but pg_dump is missing.'
              psql -X -w -At -v ON_ERROR_STOP=1 -d postgres \
                -c "SELECT CASE WHEN datname ~ '^[A-Za-z_][A-Za-z0-9_]*${'$'}' THEN datname ELSE '-' END FROM pg_database WHERE NOT datistemplate AND datallowconn ORDER BY datname" \
                > "${'$'}S/pg.list" || fail 'Cannot list PostgreSQL databases. Start PostgreSQL and retry.'
              while IFS= read -r db; do
                valid_db "${'$'}db" || fail 'Cannot archive an unsupported PostgreSQL database name.'
                pg_dump -w -Fc -f "${'$'}S/pg/${'$'}db.dump" -d "${'$'}db" || fail "PostgreSQL dump failed: ${'$'}db"
                [ -s "${'$'}S/pg/${'$'}db.dump" ] || fail "PostgreSQL dump is empty: ${'$'}db"
                count=${'$'}((count + 1))
              done < "${'$'}S/pg.list"
            fi
            printf '3\n' > "${'$'}S/format-version"
            set --
            if [ -n "$sharedSlugs" ]; then
              set -- -C /.
              for slug in $sharedSlugs; do
                [ -d "/mnt/projects/${'$'}slug" ] && [ ! -L "/mnt/projects/${'$'}slug" ] \
                  || fail "Shared project folder is unavailable: ${'$'}slug"
                set -- "${'$'}@" "mnt/projects/${'$'}slug"
              done
            fi
            tar -czf "${'$'}T" \
              --exclude='*/node_modules' --exclude='*/vendor' --exclude='*/.git' \
              -C /root/ projects "${'$'}@" -C "${'$'}S" manifest.json db pg format-version
            mv "${'$'}T" "${'$'}B/${name}"
            echo "DBS=${'$'}count"
            ls -1t "${'$'}B"/avps-*.tar.gz 2>/dev/null | tail -n +4 | xargs -r rm -f || :
        """.trimIndent()

        val output = StringBuilder()
        val code = try {
            proot.shell(script) { line ->
                if (line.isNotBlank()) {
                    output.appendLine(line)
                    onLine(line)
                }
            }
        } finally {
            manifest.delete()
        }
        val file = File(backupDir, name)
        if (code != 0 || !file.exists()) {
            val detail = output.toString().trim().takeLast(300)
            return@withContext Result.failure(
                IllegalStateException(if (detail.isBlank()) "Backup failed (exit $code)." else detail),
            )
        }

        val dbCount = output.lines()
            .firstOrNull { it.startsWith("DBS=") }
            ?.removePrefix("DBS=")
            ?.trim()
            ?.toIntOrNull() ?: 0
        Result.success(
            BackupResult(
                file = file,
                projects = projects.state.value.size,
                databases = dbCount,
                bytes = file.length(),
            ),
        )
    }

    /**
     * Restores a previously created archive. The archive is staged inside Debian, validated
     * for path traversal, then project folders are replaced and the manifest is imported.
     */
    suspend fun restore(archive: File, onLine: (String) -> Unit = {}): Result<Unit> =
        operations.withLock { restoreLocked(archive, onLine) }

    private suspend fun restoreLocked(archive: File, onLine: (String) -> Unit): Result<Unit> = withContext(Dispatchers.IO) {
        if (!rootfs.installed) return@withContext Result.failure(IllegalStateException("Install Debian first."))
        val staged = File(paths.shared, "restore.tar.gz")
        try {
            runCatching { archive.copyTo(staged, overwrite = true) }
                .getOrElse { return@withContext Result.failure(it) }

            val listing = StringBuilder()
            val listCode = proot.shell("tar -tzf /mnt/shared/restore.tar.gz") { line ->
                listing.appendLine(line)
            }
            if (listCode != 0) {
                return@withContext Result.failure(IllegalStateException("That file is not a readable .tar.gz archive."))
            }
            val entries = listing.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (entries.any { it.startsWith("/") || it.split('/').contains("..") }) {
                return@withContext Result.failure(IllegalStateException("The archive contains unsafe paths."))
            }
            if (entries.none { it == "./manifest.json" || it == "manifest.json" }) {
                return@withContext Result.failure(IllegalStateException("The archive has no project manifest."))
            }

            val stageScript = """
                set -eu
                umask 077
                R=/root/.avps/restore
                rm -rf -- "${'$'}R"
                mkdir -p "${'$'}R"
                tar -xzf /mnt/shared/restore.tar.gz -C "${'$'}R"
                [ -f "${'$'}R/manifest.json" ] && [ ! -L "${'$'}R/manifest.json" ]
            """.trimIndent()
            val stageCode = proot.shell(stageScript, onLine)
            if (stageCode != 0) {
                return@withContext Result.failure(IllegalStateException("Could not stage the archive or its manifest."))
            }
            val manifest = File(paths.rootfs, "root/.avps/restore/manifest.json")
            if (manifest.length() > 2L * 1024 * 1024) {
                return@withContext Result.failure(IllegalStateException("The project manifest is too large."))
            }
            val manifestText = manifest.readText()
            val imported = runCatching { projects.backupManifestProjects(manifestText) }
                .getOrElse { return@withContext Result.failure(it) }
            val sharedSlugs = imported.filter { it.storage == ProjectStorage.SHARED }.joinToString(" ") { it.slug }
            if (sharedSlugs.isNotEmpty() && !paths.sharedProjects.isDirectory && !paths.sharedProjects.mkdirs()) {
                return@withContext Result.failure(IllegalStateException("Could not open the shared project folder."))
            }

            val legacyPgDumps = entries.any { it == "pg/" || it.startsWith("pg/") }
            val script = """
                set -eu
                R=/root/.avps/restore
                P="${'$'}R"
                S="${'$'}R"
                PG="${'$'}R/.no-postgres-dumps"
                version=1
                fail() { echo "${'$'}1" >&2; exit 1; }
                if [ -e "${'$'}R/format-version" ]; then
                  [ -f "${'$'}R/format-version" ] && [ ! -L "${'$'}R/format-version" ] \
                    || fail 'Unsupported backup archive format.'
                  version=${'$'}(cat "${'$'}R/format-version")
                  case "${'$'}version" in
                    2) P="${'$'}R/projects"; S="${'$'}P" ;;
                    3) P="${'$'}R/projects"; S="${'$'}R/mnt/projects" ;;
                    *) fail 'Unsupported backup archive format.' ;;
                  esac
                  PG="${'$'}R/pg"
                elif [ "$legacyPgDumps" = true ]; then
                  PG="${'$'}R/pg"
                fi
                if [ -n "$sharedSlugs" ]; then
                  [ -d /mnt/projects ] && [ -w /mnt/projects ] || fail 'Shared project storage is not writable.'
                  for slug in $sharedSlugs; do
                    [ -d "${'$'}S/${'$'}slug" ] && [ ! -L "${'$'}S/${'$'}slug" ] \
                      || fail "Archive is missing the shared project folder: ${'$'}slug"
                  done
                fi
                valid_db() {
                  case "${'$'}1" in ""|[!a-zA-Z_]*|*[!a-zA-Z0-9_]*) return 1 ;; esac
                }
                [ -f "${'$'}R/manifest.json" ] && [ ! -L "${'$'}R/manifest.json" ] || fail 'Invalid project manifest.'
                for f in "${'$'}R"/db/*.sql; do
                  [ -e "${'$'}f" ] || continue
                  db=${'$'}(basename "${'$'}f" .sql)
                  [ -f "${'$'}f" ] && [ ! -L "${'$'}f" ] && valid_db "${'$'}db" || fail 'Invalid MariaDB dump entry.'
                  [ -f /root/.avps/mariadb.cnf ] && command -v mariadb >/dev/null \
                    || fail 'Install and start MariaDB before restoring its dumps.'
                  mariadb --defaults-extra-file=/root/.avps/mariadb.cnf \
                    -e 'SELECT 1' >/dev/null || fail 'Start MariaDB before restoring its dumps.'
                done
                for f in "${'$'}PG"/*.dump; do
                  [ -e "${'$'}f" ] || continue
                  db=${'$'}(basename "${'$'}f" .dump)
                  [ -f "${'$'}f" ] && [ ! -L "${'$'}f" ] && valid_db "${'$'}db" || fail 'Invalid PostgreSQL dump entry.'
                  [ -f /root/.avps/postgres.cnf ] && command -v pg_restore >/dev/null \
                    || fail 'Install and start PostgreSQL before restoring its dumps.'
                  export PGHOST=127.0.0.1 PGPORT=${postgresPort()} PGUSER=avps PGPASSFILE=/root/.pgpass
                  psql -X -w -At -v ON_ERROR_STOP=1 -d postgres -c 'SELECT 1' >/dev/null \
                    || fail 'Start PostgreSQL before restoring its dumps.'
                  pg_restore --list "${'$'}f" >/dev/null || fail "Unreadable PostgreSQL dump: ${'$'}db"
                done
                for f in "${'$'}R"/db/*.sql; do
                  [ -e "${'$'}f" ] || continue
                  db=${'$'}(basename "${'$'}f" .sql)
                  mariadb --defaults-extra-file=/root/.avps/mariadb.cnf \
                    -e "CREATE DATABASE IF NOT EXISTS \`${'$'}db\`" || fail "Cannot create MariaDB database: ${'$'}db"
                  mariadb --defaults-extra-file=/root/.avps/mariadb.cnf -- "${'$'}db" < "${'$'}f" \
                    || fail "MariaDB restore failed: ${'$'}db. Some changes may already have been applied."
                done
                for f in "${'$'}PG"/*.dump; do
                  [ -e "${'$'}f" ] || continue
                  db=${'$'}(basename "${'$'}f" .dump)
                  exists=${'$'}(psql -X -w -At -v ON_ERROR_STOP=1 -d postgres -c "SELECT 1 FROM pg_database WHERE datname = '${'$'}db'") \
                    || fail 'Cannot check whether the PostgreSQL database exists.'
                  if [ "${'$'}exists" != 1 ]; then
                    createdb -w -- "${'$'}db" || fail "Cannot create PostgreSQL database: ${'$'}db"
                  fi
                  pg_restore -w --single-transaction --exit-on-error --no-owner --no-privileges \
                    -d "${'$'}db" "${'$'}f" || fail "PostgreSQL restore failed: ${'$'}db. Use a destination without conflicting objects."
                done
                mkdir -p /root/projects
                for d in "${'$'}P"/*; do
                  [ -e "${'$'}d" ] || continue
                  name=${'$'}(basename "${'$'}d")
                  if [ "${'$'}version" = 1 ]; then
                    case "${'$'}name" in
                      manifest.json|db) continue ;;
                      pg) [ "$legacyPgDumps" != true ] || continue ;;
                    esac
                  fi
                  [ -d "${'$'}d" ] || continue
                  case " $sharedSlugs " in *" ${'$'}name "*) continue ;; esac
                  mkdir -p "/root/projects/${'$'}name"
                  cp -a "${'$'}d/." "/root/projects/${'$'}name/"
                done
                for slug in $sharedSlugs; do
                  mkdir -p "/mnt/projects/${'$'}slug"
                  cp -R --no-preserve=mode,ownership "${'$'}S/${'$'}slug/." "/mnt/projects/${'$'}slug/"
                done
            """.trimIndent()

            val output = StringBuilder()
            val code = proot.shell(script) { line ->
                if (line.isNotBlank()) {
                    output.appendLine(line)
                    onLine(line)
                }
            }
            if (code != 0) {
                val detail = output.toString().trim().takeLast(300)
                return@withContext Result.failure(
                    IllegalStateException(if (detail.isBlank()) "Restore failed (exit $code)." else detail),
                )
            }

            val error = projects.importBackupManifest(manifestText)
            if (error != null) return@withContext Result.failure(IllegalStateException(error))

            Result.success(Unit)
        } finally {
            runCatching { proot.shell("rm -rf -- /root/.avps/restore") {} }
            runCatching { staged.delete() }
        }
    }
}
