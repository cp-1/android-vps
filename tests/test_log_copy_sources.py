"""Verify log clipboard controls remain wired without an Android build."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/ui"


class LogCopySources(unittest.TestCase):
    def test_visual_tail_does_not_limit_buffered_text_copied(self):
        source = (UI / "Components.kt").read_text()
        log_text = source.split("fun LogText(", 1)[1].split("fun KeyCap(", 1)[0]
        self.assertIn("lines.takeLast(maxLines)", log_text)
        self.assertIn("hasContent = lines.any { it.isNotBlank() }", log_text)
        self.assertIn(r'lines.joinToString("\n")', log_text)
        self.assertIn(r'shown.joinToString("\n")', log_text)

    def test_log_views_send_buffered_lines_to_shared_copy_control(self):
        calls = {
            "HomeScreen": ("state.activity", "state.installLog"),
            "ProjectsScreen": ("operationLog", "logs"),
            "ServicesScreen": ("service.logs", "log"),
            "SchedulesSection": ("logLines",),
            "PhpExtensionsScreen": ("log",),
            "TunnelScreen": ("tunnel.log",),
        }
        for file, buffers in calls.items():
            source = (UI / "screens" / f"{file}.kt").read_text()
            for buffer in buffers:
                with self.subTest(file=file, buffer=buffer):
                    self.assertIn(f"LogText({buffer}, maxLines =", source)

    def test_copy_marks_payload_sensitive_and_handles_platform_limits(self):
        source = (UI / "Components.kt").read_text()
        copy = source.split("fun CopyLogsButton(", 1)[1].split("fun LogText(", 1)[0]
        self.assertIn('putBoolean("android.content.extra.IS_SENSITIVE", true)', copy)
        self.assertIn("setPrimaryClip(clip)", copy)
        self.assertIn("R.string.logs_copy_truncated", copy)
        self.assertIn("R.string.logs_copy_failed", copy)
        self.assertIn("raw.takeLast(MAX_COPY_LOG_CHARS)", copy)
        self.assertIn("enabled = hasContent", copy)


if __name__ == "__main__":
    unittest.main()
