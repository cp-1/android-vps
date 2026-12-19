"""Regression guards and breakpoint arithmetic; not a device rendering test."""
from pathlib import Path
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/karuhundeveloper/androidvps/ui"


def source(path):
    return (UI / path).read_text()


class FullLayoutAuditSources(unittest.TestCase):
    def test_adaptive_pair_reflows_at_large_fonts(self):
        helpers = source("Components.kt").split("internal fun AdaptivePair", 1)[1]
        self.assertIn("inlineAt * LocalDensity.current.fontScale", helpers)
        self.assertIn("if (maxWidth >= scaledBreakpoint)", helpers)
        self.assertIn("Box(Modifier.fillMaxWidth()) { secondary() }", helpers)
        # Effective content width includes both 20dp page gutters and 16dp panel gutters.
        for width, font, inline in [(320, 1, False), (360, 1, False), (400, 1, True),
                                     (520, 1.5, False), (560, 1.5, True), (640, 2, False)]:
            with self.subTest(width=width, font=font):
                self.assertEqual(inline, width - 72 >= 300 * font)
        for file in ("MetricsView.kt", "screens/SettingsScreen.kt", "screens/TunnelScreen.kt", "screens/SchedulesSection.kt"):
            self.assertIn("AdaptivePair(", source(file))

    def test_navigation_and_inline_forms_respect_insets(self):
        self.assertIn("WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)", source("AppRoot.kt"))
        for file in ("SettingsScreen.kt", "TunnelScreen.kt", "ProjectImportScreen.kt"):
            self.assertIn(".imePadding()", source(f"screens/{file}"))
        settings = source("screens/SettingsScreen.kt")
        for variant in ("sshPortError", "mcpPortError"):
            self.assertIn(f"supportingText = if ({variant} != null)", settings)
        self.assertIn("48.dp + 10.dp * (LocalDensity.current.fontScale", source("screens/TerminalScreen.kt"))

    def test_file_preview_has_one_scroll_area_and_keeps_selection(self):
        preview = source("screens/FilesScreen.kt").split("private fun FilePreview(", 1)[1].split("private fun copyFilePath", 1)[0]
        self.assertEqual(preview.count(".verticalScroll("), 1)
        self.assertNotIn(".weight(1f).verticalScroll(", preview)
        self.assertIn("SelectionContainer", preview)

    def test_status_labels_do_not_announce_http_errors_as_healthy(self):
        summary = source("screens/ProjectsScreen.kt").split("health?.let", 1)[1].split("private fun ProjectDetailValue", 1)[0]
        self.assertIn("in 400..599 -> Danger", summary)
        self.assertIn("in 200..299 -> Success", summary)
        self.assertIn("R.string.project_local_http_response", summary)
        self.assertIn("LiveRegionMode.Polite", source("screens/DatabasesSection.kt"))
