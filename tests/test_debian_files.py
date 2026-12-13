"""Host checks for descriptor-relative reads; no Android/Gradle/APK work."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/core/DebianFiles.java"

HARNESS = r'''
import com.karuhundeveloper.androidvps.core.DebianFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class DebianFilesProbe {
    public static void main(String[] args) throws Exception {
        Path app = Path.of(args[0]);
        Path root = app.resolve("debian");
        Path docs = Files.createDirectories(root.resolve("root"));
        Path exterior = Files.createDirectories(app.resolve("outside"));
        Files.writeString(exterior.resolve("secret"), "must not be read");
        Files.writeString(docs.resolve("café.txt"), "print UTF-8: café\n");
        Files.writeString(root.resolve(".hidden"), "kept");
        Files.setLastModifiedTime(root.resolve(".hidden"), java.nio.file.attribute.FileTime.fromMillis(1767225600000L));
        Files.write(root.resolve("binary"), new byte[] {0, 4, 65});
        Files.write(root.resolve("invalid-utf8"), new byte[] {(byte) 0xc3, 0x28});
        Files.write(root.resolve("huge"), new byte[65537]);
        Files.createSymbolicLink(root.resolve("dir-link"), exterior);
        Files.createSymbolicLink(root.resolve("file-link"), exterior.resolve("secret"));
        DebianFiles fs = new DebianFiles(root);
        var result = fs.list(List.of());
        if (!result.entries.get(0).name.equals("root")) throw new AssertionError("folders first");
        var hidden = result.entries.stream().filter(x -> x.name.equals(".hidden")).findFirst().orElseThrow();
        if (hidden.modifiedMillis != 1767225600000L || hidden.size != 4L) throw new AssertionError("file sort metadata");
        if (result.entries.stream().filter(x -> x.kind == DebianFiles.Kind.LINK).count() != 2)
            throw new AssertionError("links must be marked");
        if (!fs.readText(List.of("root"), "café.txt").equals("print UTF-8: café\n"))
            throw new AssertionError("UTF-8 preview failed");
        rejected(() -> fs.readText(List.of("dir-link"), "secret"));
        rejected(() -> fs.readText(List.of(), "file-link"));
        rejected(() -> fs.list(List.of("..")));
        rejected(() -> fs.list(List.of(exterior.toString())));
        rejected(() -> fs.readText(List.of(), "../outside/secret"));
        problem(() -> fs.readText(List.of(), "binary"), DebianFiles.Problem.NOT_TEXT);
        problem(() -> fs.readText(List.of(), "invalid-utf8"), DebianFiles.Problem.NOT_TEXT);
        problem(() -> fs.readText(List.of(), "huge"), DebianFiles.Problem.TOO_LARGE);
        Files.move(root, app.resolve("old-root"));
        Files.createSymbolicLink(root, exterior);
        rejected(() -> fs.list(List.of()));
    }

    interface Read { Object run() throws IOException; }
    static void rejected(Read read) throws IOException {
        try { read.run(); throw new AssertionError("expected refusal"); }
        catch (IOException expected) {}
    }
    static void problem(Read read, DebianFiles.Problem code) throws IOException {
        try { read.run(); throw new AssertionError("expected " + code); }
        catch (DebianFiles.FileProblem e) { if (e.problem != code) throw e; }
    }
}
'''


@unittest.skipUnless(shutil.which("java"), "requires a JDK")
class DebianFilesTests(unittest.TestCase):
    def test_browse_utf8_without_following_links_or_parent_paths(self):
        with tempfile.TemporaryDirectory() as raw:
            root = Path(raw)
            probe = root / "DebianFilesProbe.java"
            probe.write_text(HARNESS, encoding="utf-8")
            subprocess.run(
                ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-encoding", "UTF-8",
                 "-d", str(root), str(SOURCE), str(probe)],
                check=True, timeout=40,
            )
            subprocess.run(
                ["java", "-cp", str(root), "DebianFilesProbe", str(root)], check=True, timeout=10,
            )


if __name__ == "__main__":
    unittest.main()
