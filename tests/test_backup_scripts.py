"""Exercise the actual POSIX backup/restore scripts with local database command doubles."""
import os
import re
import subprocess
import tarfile
import tempfile
import unittest
from pathlib import Path

SOURCE = Path(__file__).resolve().parents[1] / (
    "app/src/main/java/com/karuhundeveloper/androidvps/core/BackupManager.kt"
)
SCRIPTS = re.findall(r'val (?:stageScript|script) = """\n(.*?)""".trimIndent\(\)', SOURCE.read_text(), re.S)
ARCHIVE = "avps-test.tar.gz"


class BackupScripts(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        for directory in (".avps", "projects/demo", "shared", "bin"):
            (self.root / directory).mkdir(parents=True)
        (self.root / "projects/demo/index.txt").write_text("project")
        (self.root / "shared/backup-manifest.json").write_text("[]")
        self.postgres_port = 5432
        self.env = os.environ | {"PATH": f"{self.root}/bin:{os.environ['PATH']}"}

    def command(self, name, script):
        path = self.root / "bin" / name
        path.write_text("#!/bin/sh\nset -eu\n" + script)
        path.chmod(0o755)

    def run_script(self, index, include_databases=True, shared_slugs="", legacy_pg=False):
        script = (
            SCRIPTS[index].replace("${'$'}", "$").replace("${name}", ARCHIVE)
            .replace("$includeDatabases", str(include_databases).lower())
            .replace("$legacyPgDumps", str(legacy_pg).lower())
            .replace("$sharedSlugs", shared_slugs)
            .replace(chr(36) + "{postgresPort()}", str(self.postgres_port))
            .replace("-C /.", f"-C {self.root}")
            .replace('"/mnt/projects', f'"{self.root}/mnt/projects')
            .replace(" /mnt/projects", f" {self.root}/mnt/projects")
            .replace("/root/", f"{self.root}/").replace("/mnt/shared/", f"{self.root}/shared/")
        )
        return subprocess.run(["sh", "-eu", "-c", script], env=self.env, capture_output=True, text=True)

    def restore_scripts(self, shared_slugs="", legacy_pg=False):
        staged = self.run_script(1)
        return self.run_script(2, shared_slugs=shared_slugs, legacy_pg=legacy_pg) if staged.returncode == 0 else staged

    @property
    def archive(self):
        return self.root / ".avps/backups" / ARCHIVE

    def fake_maria(self):
        (self.root / ".avps/mariadb.cnf").touch()
        self.command("mariadb", """case "$*" in *SCHEMATA*) printf 'shop\\n' ;; *) cat >/dev/null </dev/null ;; esac""")
        self.command("mariadb-dump", "printf 'select 1;\\n'")

    def fake_pg(self):
        (self.root / ".avps/postgres.cnf").touch()
        self.command("psql", """case "$*" in *datallowconn*) printf 'postgres\\nshop\\n' ;; *) printf '1\\n' ;; esac""")
        self.command("pg_dump", """while [ "$1" != -f ]; do shift; done; printf 'mock archive' > "$2" """)
        self.command("pg_restore", 'for last do :; done; test -s "$last"')

    def assert_ok(self, result):
        self.assertEqual(0, result.returncode, result.stderr)

    def test_projects_only(self):
        result = self.run_script(0)
        self.assert_ok(result)
        self.assertIn("DBS=0", result.stdout)
        with tarfile.open(self.archive) as stream:
            self.assertIn("projects/demo/index.txt", stream.getnames())

    def test_backup_collects_both_engines(self):
        self.fake_maria()
        self.fake_pg()
        result = self.run_script(0)
        self.assert_ok(result)
        self.assertIn("DBS=3", result.stdout)
        with tarfile.open(self.archive) as stream:
            self.assertTrue({"db/shop.sql", "pg/postgres.dump", "pg/shop.dump"} <= set(stream.getnames()))

    def test_postgres_backup_and_restore_use_custom_port(self):
        self.postgres_port = 15432
        self.fake_pg()
        self.command("psql", 'test "$PGPORT" = 15432\ncase "$*" in *datallowconn*) echo postgres ;; *) echo 1 ;; esac')
        self.command("pg_dump", 'test "$PGPORT" = 15432\nwhile [ "$1" != -f ]; do shift; done; echo archive > "$2"')
        self.command("pg_restore", 'test "$PGPORT" = 15432\nfor last do :; done; test -s "$last"')
        self.assert_ok(self.run_script(0))
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        self.assert_ok(self.restore_scripts(legacy_pg=True))

    def test_maria_failure_does_not_publish(self):
        self.fake_maria()
        self.command("mariadb-dump", "printf incomplete; exit 9")
        result = self.run_script(0)
        self.assertNotEqual(0, result.returncode)
        self.assertIn("MariaDB dump failed: shop", result.stderr)
        self.assertFalse(self.archive.exists())
        self.assertFalse(list(self.archive.parent.glob("*.part")))

    def test_pg_failure_does_not_publish(self):
        self.fake_pg()
        self.command("pg_dump", "exit 3")
        result = self.run_script(0)
        self.assertNotEqual(0, result.returncode)
        self.assertIn("PostgreSQL dump failed: postgres", result.stderr)
        self.assertFalse(self.archive.exists())

    def test_restore_preflight_then_round_trip(self):
        self.fake_maria()
        self.fake_pg()
        self.assert_ok(self.run_script(0))
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        project = self.root / "projects/demo/index.txt"
        project.unlink()
        (self.root / ".avps/postgres.cnf").unlink()
        self.assertIn("Install and start PostgreSQL", self.restore_scripts().stderr)
        self.assertFalse(project.exists())
        self.fake_pg()
        self.command("pg_restore", 'for last do :; done; test -s "$last"')
        self.assert_ok(self.restore_scripts())
        self.assertEqual(project.read_text(), "project")

    def test_pg_restore_failure_is_reported(self):
        self.fake_pg()
        self.assert_ok(self.run_script(0))
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        self.command("pg_restore", 'test "$1" = --list')
        result = self.restore_scripts()
        self.assertNotEqual(0, result.returncode)
        self.assertIn("PostgreSQL restore failed: postgres", result.stderr)

    def test_projects_only_never_calls_configured_databases(self):
        self.fake_maria()
        self.fake_pg()
        self.command("mariadb", "exit 63")
        self.command("psql", "exit 64")
        result = self.run_script(0, include_databases=False)
        self.assert_ok(result)
        self.assertIn("DBS=0", result.stdout)
        with tarfile.open(self.archive) as stream:
            self.assertFalse(any(name.endswith((".sql", ".dump")) for name in stream.getnames()))

    def test_legacy_mariadb_archive_without_pg_folder(self):
        self.fake_maria()
        stage = self.root / "old"
        (stage / "db").mkdir(parents=True)
        (stage / "manifest.json").write_text("[]")
        (stage / "db/shop.sql").write_text("SELECT 1;")
        with tarfile.open(self.root / "shared/restore.tar.gz", "w:gz") as stream:
            stream.add(stage / "manifest.json", arcname="manifest.json")
            stream.add(stage / "db", arcname="db")
        self.assert_ok(self.restore_scripts())

    def test_corrupt_archive_does_not_reach_restore(self):
        (self.root / "shared/restore.tar.gz").write_bytes(b"invalid gzip")
        result = self.restore_scripts()
        self.assertNotEqual(0, result.returncode)
        self.assertEqual((self.root / "projects/demo/index.txt").read_text(), "project")

    def test_staging_rejects_archive_without_manifest(self):
        with tarfile.open(self.root / "shared/restore.tar.gz", "w:gz") as stream:
            stream.add(self.root / "projects/demo", arcname="demo")
        self.assertNotEqual(0, self.run_script(1).returncode)

    def test_staging_is_read_only_for_live_data(self):
        self.fake_maria()
        self.assert_ok(self.run_script(0))
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        self.command("mariadb", "exit 7")
        self.assert_ok(self.run_script(1))
        self.assertTrue((self.root / ".avps/restore/manifest.json").exists())
        self.assertEqual((self.root / "projects/demo/index.txt").read_text(), "project")

    def test_failed_full_backup_cleans_stage(self):
        self.fake_maria()
        self.command("mariadb", "exit 1")
        result = self.run_script(0)
        self.assertIn("Cannot list MariaDB databases", result.stderr)
        self.assertFalse(list(self.archive.parent.iterdir()))

    def test_projects_named_db_or_pg_are_not_confused_with_dump_folders(self):
        for name in ("db", "pg"):
            path = self.root / "projects" / name
            path.mkdir()
            (path / "index.html").write_text(name)
        self.assert_ok(self.run_script(0))
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        for name in ("db", "pg"):
            (self.root / "projects" / name / "index.html").unlink()
        self.assert_ok(self.restore_scripts())
        for name in ("db", "pg"):
            self.assertEqual(name, (self.root / "projects" / name / "index.html").read_text())

    def test_v3_round_trip_keeps_shared_and_internal_locations(self):
        shared = self.root / "mnt/projects/shared-demo"
        shared.mkdir(parents=True)
        (shared / "example.txt").write_text("shared")
        (shared / "node_modules").mkdir()
        (shared / "node_modules/skip.txt").write_text("skip")
        self.fake_pg()
        self.assert_ok(self.run_script(0, shared_slugs="shared-demo"))
        with tarfile.open(self.archive) as stream:
            names = stream.getnames()
            self.assertIn("mnt/projects/shared-demo/example.txt", names)
            self.assertIn("projects/demo/index.txt", names)
            self.assertIn("pg/shop.dump", names)
            self.assertNotIn("mnt/projects/shared-demo/node_modules/skip.txt", names)
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        (shared / "example.txt").unlink()
        self.assert_ok(self.restore_scripts(shared_slugs="shared-demo"))
        self.assertEqual("shared", (shared / "example.txt").read_text())
        self.assertFalse((self.root / "projects/shared-demo").exists())

    def test_legacy_flat_archive_uses_shared_manifest_destination(self):
        (self.root / "mnt/projects").mkdir(parents=True)
        with tarfile.open(self.root / "shared/restore.tar.gz", "w:gz") as stream:
            stream.add(self.root / "shared/backup-manifest.json", arcname="manifest.json")
            stream.add(self.root / "projects/demo", arcname="shared-demo")
        self.assert_ok(self.restore_scripts(shared_slugs="shared-demo"))
        self.assertEqual("project", (self.root / "mnt/projects/shared-demo/index.txt").read_text())
        self.assertFalse((self.root / "projects/shared-demo").exists())

    def test_missing_shared_folder_is_not_silently_skipped(self):
        result = self.run_script(0, include_databases=False, shared_slugs="missing")
        self.assertNotEqual(0, result.returncode)
        self.assertIn("Shared project folder is unavailable", result.stderr)
        self.assertFalse(self.archive.exists())

    def test_v2_backup_restores_private_projects(self):
        stage = self.root / "old"
        stage.mkdir()
        (stage / "format-version").write_text("2\n")
        with tarfile.open(self.root / "shared/restore.tar.gz", "w:gz") as stream:
            stream.add(self.root / "shared/backup-manifest.json", arcname="manifest.json")
            stream.add(stage / "format-version", arcname="format-version")
            stream.add(self.root / "projects/demo", arcname="projects/another")
        self.assert_ok(self.restore_scripts())
        self.assertEqual("project", (self.root / "projects/another/index.txt").read_text())

    def test_restore_requires_shared_location_before_database_commands(self):
        self.fake_maria()
        self.assert_ok(self.run_script(0))
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        self.command("mariadb", "printf 'database must not be touched' >&2; exit 3")
        result = self.restore_scripts(shared_slugs="unavailable")
        self.assertIn("Shared project storage is not writable", result.stderr)
        self.assertNotIn("database must not be touched", result.stderr)


if __name__ == "__main__":
    unittest.main()
