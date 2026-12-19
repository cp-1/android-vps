"""Keep screenshot-driven layout decisions in source; not an Android visual test."""
from pathlib import Path
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/karuhundeveloper/androidvps/ui"


class ScreenshotAuditSources(unittest.TestCase):
    def test_navbar_title_is_only_suppressed_for_identical_content_title(self):
        self.assertIn("CompositionLocalProvider(LocalToolbarTitle provides title)", (UI / "AppRoot.kt").read_text())
        component = (UI / "Components.kt").read_text()
        self.assertIn("LocalToolbarTitle.current != title", component)
        self.assertIn("if (showTitle || subtitle != null)", component)

    def test_screen_specific_groups_do_not_spend_three_columns_on_two_actions(self):
        for name in ("ProjectsScreen", "ServicesScreen", "DatabasesSection", "HomeScreen", "TunnelScreen"):
            with self.subTest(name=name):
                source = (UI / "screens" / f"{name}.kt").read_text()
                self.assertNotIn("ActionRow(columns = 3)", source)
                self.assertRegex(source, r"ActionRow\(columns = (?:2|if )")
        settings = (UI / "screens/SettingsScreen.kt").read_text()
        self.assertEqual(1, settings.count("ActionRow(columns = 3)"))

    def test_log_actions_share_a_single_heading_row(self):
        header = (UI / "screens/LogCardControls.kt").read_text().split("internal fun LogCardHeader(", 1)[1]
        self.assertEqual(1, header.count("Row("))
        self.assertIn("compact = true", header)
        self.assertIn("contentDescription = toggleLabel", header)
