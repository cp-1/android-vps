"""Run the vendored Java screen engine against escape sequences and real GNU nano.
Uses a local Linux PTY and the JDK; it does not build Android or produce an APK.
"""
import errno
import os
from pathlib import Path
import re
import select
import shutil
import struct
import subprocess
import tempfile
import time
import unittest

try:
    import fcntl
    import pty
    import termios
except ImportError:
    pty = None  # Host PTY smoke runs only on POSIX.

ROOT = Path(__file__).resolve().parents[1]
MODULE = ROOT / "terminal-view/src/main"
ENGINE = MODULE / "java/com/termux/terminal"


@unittest.skipUnless(shutil.which("java"), "requires Java")
class TerminalEngineTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if "jdk.compiler@" not in subprocess.check_output(["java", "--list-modules"], text=True):
            raise unittest.SkipTest("requires a JDK")
        cls.temp = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.temp.cleanup)
        cls.work = Path(cls.temp.name)
        stub_sources = {
            "android/graphics/Color.java": """package android.graphics;
                public final class Color {
                    public static int red(int a) { return (a >> 16) & 255; }
                    public static int green(int a) { return (a >> 8) & 255; }
                    public static int blue(int a) { return a & 255; }
                }""",
            "android/util/Log.java": """package android.util;
                public final class Log {
                    public static int e(String t, String m) { return 0; }
                    public static int e(String t, String m, Throwable x) { return 0; }
                    public static int w(String t, String m) { return 0; }
                    public static int i(String t, String m) { return 0; }
                    public static int d(String t, String m) { return 0; }
                    public static int v(String t, String m) { return 0; }
                    public static String getStackTraceString(Throwable x) { return x.toString(); }
                }""",
            "com/termux/terminal/TerminalSession.java": "package com.termux.terminal; public class TerminalSession {}",
            "com/termux/terminal/FrameProbe.java": """package com.termux.terminal;
                import java.nio.charset.StandardCharsets;
                import java.nio.file.Files;
                import java.nio.file.Path;
                public final class FrameProbe {
                    static final class Output extends TerminalOutput {
                        public int clipboardWrites;
                        @Override public void write(byte[] b, int start, int size) {}
                        @Override public void titleChanged(String oldTitle, String newTitle) {}
                        @Override public void onBell() {}
                        @Override public void onColorsChanged() {}
                        @Override public void onPasteTextFromClipboard() {}
                        @Override public void onCopyTextToClipboard(String text) { clipboardWrites++; }
                    }
                    public static void main(String[] args) throws Exception {
                        Output output = new Output();
                        TerminalEmulator e = new TerminalEmulator(output, 80, 24, 8, 16, 100, null);
                        if (args[0].equals("palette")) {
                            int i = TextStyle.COLOR_INDEX_BACKGROUND;
                            int[] palette = TerminalColors.COLOR_SCHEME.mDefaultColors.clone();
                            palette[i] = 0xfff8fafc;
                            e.mColors.setDefaults(palette);
                            e.mColors.mCurrentColors[i] = 0xff000000;
                            e.reset();
                            if (e.mColors.mCurrentColors[i] != palette[i]) throw new AssertionError("lost theme");
                            return;
                        }
                        byte[] frame = Files.readAllBytes(Path.of(args[0]));
                        // Feed in small chunks, exercising split escape sequences and split UTF-8.
                        for (int start = 0; start < frame.length; start += 3) {
                            byte[] piece = java.util.Arrays.copyOfRange(frame, start, Math.min(start + 3, frame.length));
                            e.append(piece, piece.length);
                        }
                        System.out.println("alternate=" + e.isAlternateBufferActive());
                        System.out.println("clipboardWrites=" + output.clipboardWrites);
                        System.out.println("cursor=" + e.getCursorRow() + "," + e.getCursorCol());
                        System.out.println(e.getScreen().getTranscriptText());
                    }
                }""",
        }
        key_constants = sorted(set(re.findall(r"^import static android.view.KeyEvent.(KEYCODE_\w+);",
                                             (ENGINE / "KeyHandler.java").read_text(), re.M)))
        stub_sources["android/view/KeyEvent.java"] = (
            "package android.view; public final class KeyEvent {\n"
            + "\n".join(f"public static final int {key} = {n};" for n, key in enumerate(key_constants, 1)) + "\n}"
        )
        for name, source in stub_sources.items():
            path = cls.work / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(source)
        upstream = ("TerminalEmulator", "TerminalBuffer", "TerminalRow", "TerminalColorScheme",
                    "TerminalColors", "TextStyle", "WcWidth", "Logger", "TerminalOutput", "TerminalSessionClient", "KeyHandler")
        files = [ENGINE / (name + ".java") for name in upstream]
        files.extend(cls.work / name for name in stub_sources)
        result = subprocess.run(
            ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", str(cls.work), *map(str, files)],
            timeout=60, capture_output=True, text=True,
        )
        if result.returncode:
            raise AssertionError(result.stderr)

    def run_probe(self, data=None):
        command = ["java", "-cp", str(self.work), "com.termux.terminal.FrameProbe"]
        if data is None:
            return subprocess.check_output([*command, "palette"], text=True, timeout=10)
        frame = self.work / "frame.bin"
        frame.write_bytes(data)
        return subprocess.check_output([*command, str(frame)], text=True, timeout=10)

    def test_cursor_addressing_alternate_screen_and_utf8(self):
        header = b"shell prompt\r\n"
        alt = b"\x1b[?1049h\x1b[2J\x1b[3;4H" + "• Nano é".encode()
        frame = self.run_probe(header + alt)
        self.assertIn("alternate=true", frame)
        self.assertIn("• Nano é", frame)
        self.assertIn("cursor=2,11", frame)
        self.assertNotIn("shell prompt", frame)
        restored = self.run_probe(header + alt + b"\x1b[?1049l")
        self.assertIn("alternate=false", restored)
        self.assertIn("shell prompt", restored)
        self.assertNotIn("Nano", restored)

    def test_osc_output_cannot_write_clipboard(self):
        output = self.run_probe(b"before\x1b]52;c;c2VjcmV0\x07after")
        self.assertIn("clipboardWrites=0", output)
        self.assertIn("beforeafter", output)

    def test_palette_persists_through_terminal_reset(self):
        self.run_probe()

    @unittest.skipUnless(pty and shutil.which("nano"), "requires a POSIX PTY and GNU nano")
    def test_real_nano_draws_footer_and_accepts_ctrl_x(self):
        file = self.work / "note.txt"
        file.write_text("AndroidVPS terminal probe\n")
        master, slave = pty.openpty()
        fcntl.ioctl(slave, termios.TIOCSWINSZ, struct.pack("HHHH", 24, 80, 0, 0))
        try:
            process = subprocess.Popen(
                ["nano", "--ignorercfiles", str(file)], stdin=slave, stdout=slave, stderr=slave,
                env={**os.environ, "TERM": "xterm-256color", "LC_ALL": "C.UTF-8", "HOME": str(self.work)},
            )
        finally:
            os.close(slave)
        output = bytearray()
        try:
            stop = time.monotonic() + 5
            while time.monotonic() < stop and select.select([master], [], [], 0.2)[0]:
                try:
                    output.extend(os.read(master, 4096))
                except OSError as error:
                    if error.errno == errno.EIO:
                        break
                    raise
            rendered = self.run_probe(output)
            self.assertIn("GNU nano", rendered)
            self.assertIn("AndroidVPS terminal probe", rendered)
            self.assertRegex(rendered, r"(?m)\^X\s+Exit")
            os.write(master, b"\x18")
            self.assertEqual(0, process.wait(timeout=5))
        finally:
            if process.poll() is None:
                process.kill()
                process.wait()
            os.close(master)


if __name__ == "__main__":
    unittest.main()
