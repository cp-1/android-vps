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
SCRIPTS = re.findall(r'val script = """\n(.*?)""".trimIndent\(\)', SOURCE.read_text(), re.S)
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
        self.env = os.environ | {"PATH": f"{self.root}/bin:{os.environ['PATH']}"}

    def command(self, name, script):
        path = self.root / "bin" / name
        path.write_text("#!/bin/sh\nset -eu\n" + script)
        path.chmod(0o755)

    def run_script(self, index):
        script = (
            SCRIPTS[index].replace("${'$'}", "$").replace("${name}", ARCHIVE)
            .replace("/root/", f"{self.root}/").replace("/mnt/shared/", f"{self.root}/shared/")
        )
        return subprocess.run(["sh", "-eu", "-c", script], env=self.env, capture_output=True, text=True)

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
            self.assertIn("./demo/index.txt", stream.getnames())

    def test_backup_collects_both_engines(self):
        self.fake_maria()
        self.fake_pg()
        result = self.run_script(0)
        self.assert_ok(result)
        self.assertIn("DBS=3", result.stdout)
        with tarfile.open(self.archive) as stream:
            self.assertTrue({"db/shop.sql", "pg/postgres.dump", "pg/shop.dump"} <= set(stream.getnames()))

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
        self.assertIn("Install and start PostgreSQL", self.run_script(1).stderr)
        self.assertFalse(project.exists())
        self.fake_pg()
        self.command("pg_restore", 'for last do :; done; test -s "$last"')
        self.assert_ok(self.run_script(1))
        self.assertEqual(project.read_text(), "project")

    def test_pg_restore_failure_is_reported(self):
        self.fake_pg()
        self.assert_ok(self.run_script(0))
        (self.root / "shared/restore.tar.gz").write_bytes(self.archive.read_bytes())
        self.command("pg_restore", 'test "$1" = --list')
        result = self.run_script(1)
        self.assertNotEqual(0, result.returncode)
        self.assertIn("PostgreSQL restore failed: postgres", result.stderr)


if __name__ == "__main__":
    unittest.main()
