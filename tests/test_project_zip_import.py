"""Host-side integrity and confinement tests for the AndroidVPS project ZIP importer."""
from pathlib import Path
import shutil
import stat
import struct
import subprocess
import tempfile
import unittest
import warnings
import zipfile

ROOT = Path(__file__).resolve().parents[1]
CLASS = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/core/ProjectZipImporter.java"
PROBE = """
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.karuhundeveloper.androidvps.core.ProjectZipImporter;
public class ZipImportProbe {
    public static void main(String[] args) throws Exception {
        try (var archive = Files.newInputStream(Path.of(args[0]))) {
            int count = ProjectZipImporter.unpack(archive, Path.of(args[1]));
            System.out.println(count);
        } catch (IOException ignored) {
            System.exit(2);
        }
    }
}
"""


@unittest.skipUnless(shutil.which("java"), "OpenJDK is required for importer tests")
class ProjectZipImportTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        classes = tempfile.TemporaryDirectory()
        cls.addClassCleanup(classes.cleanup)
        cls.classes = Path(classes.name)
        probe = cls.classes / "ZipImportProbe.java"
        probe.write_text(PROBE, encoding="utf-8")
        subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d",
                        str(cls.classes), str(CLASS), str(probe)], check=True)

    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        self.stage = self.root / "stage"
        self.stage.mkdir()
        self.archive = self.root / "project.zip"

    def write(self, entries, compression=zipfile.ZIP_DEFLATED):
        with warnings.catch_warnings(), zipfile.ZipFile(self.archive, "w", compression) as archive:
            warnings.filterwarnings("ignore", "Duplicate name")
            for path, content in entries:
                archive.writestr(path, content)

    def unpack(self):
        return subprocess.run(["java", "-cp", str(self.classes), "ZipImportProbe",
                               str(self.archive), str(self.stage)], capture_output=True,
                              text=True, timeout=15)

    def assert_rejected(self):
        result = self.unpack()
        self.assertEqual(2, result.returncode, result.stderr)
        self.assertFalse(list(self.stage.glob(".androidvps-zip-*.tmp")))

    def test_extracts_utf8_nested_files_and_preserves_existing_project(self):
        existing = self.root / "existing"
        existing.mkdir()
        (existing / "index.html").write_text("untouched", encoding="utf-8")
        self.write([("website/", b""), ("website/catatan-é.txt", "halo".encode()),
                    ("website/assets/style.css", b"body {}"), ("README.md", b"read me")])
        result = self.unpack()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual("3", result.stdout.strip())
        self.assertEqual("halo", (self.stage / "website/catatan-é.txt").read_text(encoding="utf-8"))
        self.assertEqual(b"body {}", (self.stage / "website/assets/style.css").read_bytes())
        self.assertEqual("untouched", (existing / "index.html").read_text(encoding="utf-8"))
        self.assertFalse(list(self.stage.glob(".androidvps-zip-*.tmp")))

    def test_rejects_unsafe_paths_without_writing_any_files(self):
        for name in ("../outside", "/absolute", "drive:\\windows.txt", "nested//file",
                     "nested/./file", "nested/../../outside", "nested\\file"):
            with self.subTest(name=name):
                self.write([("valid.txt", b"valid"), (name, b"unsafe")])
                self.assert_rejected()
                self.assertEqual([], list(self.stage.iterdir()))
                self.assertFalse((self.root / "outside").exists())

    def test_rejects_duplicates_and_parent_conflicts(self):
        for names in (("dup", "dup"), ("file", "file/child"), ("file/child", "file")):
            with self.subTest(names=names):
                self.write([(name, b"data") for name in names])
                self.assert_rejected()
                self.assertEqual([], list(self.stage.iterdir()))

    def test_rejects_symlinks_and_other_special_entries(self):
        for mode in (stat.S_IFLNK, stat.S_IFIFO, stat.S_IFCHR):
            with self.subTest(mode=mode):
                special = zipfile.ZipInfo("special")
                special.create_system = 3
                special.external_attr = (mode | 0o777) << 16
                self.write([(special, b"not a regular file"), ("valid.txt", b"valid")])
                self.assert_rejected()
                self.assertEqual([], list(self.stage.iterdir()))

    def test_rejects_non_empty_or_symlink_staging(self):
        self.write([("test.txt", b"test")])
        existing = self.stage / "test.txt"
        existing.write_text("keep me", encoding="utf-8")
        self.assert_rejected()
        self.assertEqual("keep me", existing.read_text(encoding="utf-8"))
        existing.unlink()
        self.stage.rmdir()
        target = self.root / "outside-stage"
        target.mkdir()
        self.stage.symlink_to(target, target_is_directory=True)
        self.assert_rejected()
        self.assertEqual([], list(target.iterdir()))

    def test_rejects_corrupted_truncated_empty_and_oversize_zip(self):
        self.write([("index.txt", b"content")], zipfile.ZIP_STORED)
        good = self.archive.read_bytes()
        central = good.index(b"PK\x01\x02")
        # A forged central-directory file size larger than the per-file limit.
        huge = bytearray(good)
        struct.pack_into("<I", huge, central + 24, 64 * 1024 * 1024 + 1)
        self.archive.write_bytes(huge)
        self.assert_rejected()
        self.assertEqual([], list(self.stage.iterdir()))
        self.archive.write_bytes(good[:-5])
        self.assert_rejected()
        self.assertEqual([], list(self.stage.iterdir()))
        self.write([("directory/", b"")])
        self.assert_rejected()
        self.assertEqual([], list(self.stage.iterdir()))
        tampered = bytearray(good)
        tampered[30 + len("index.txt")] ^= 1
        self.archive.write_bytes(tampered)
        self.assert_rejected()
        # The caller discards staging after any extraction error; partial bytes are not published.


if __name__ == "__main__":
    unittest.main()
