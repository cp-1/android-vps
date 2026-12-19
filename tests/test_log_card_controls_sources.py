"""Source checks for outlined log controls; no Android runtime is launched."""
from pathlib import Path
import re
import unittest
SCREENS = Path(__file__).resolve().parents[1] / "app/src/main/java/com/karuhundeveloper/androidvps/ui/screens"


class LogCardControlsSources(unittest.TestCase):
    def test_copy_appears_in_one_header_per_nonterminal_log_body(self):
        for name in ("HomeScreen", "ServicesScreen", "ProjectsScreen", "PhpExtensionsScreen",
                     "TunnelScreen", "SchedulesSection"):
            with self.subTest(screen=name):
                source = (SCREENS / f"{name}.kt").read_text()
                bodies = re.findall(r"\bLogText\([^\n]*\)", source)
                self.assertTrue(bodies)
                self.assertTrue(all("showCopy = false" in call for call in bodies))
                self.assertEqual(len(bodies), source.count("LogCardHeader("))

    def test_log_controls_wrap_and_keep_targets(self):
        source = (SCREENS / "LogCardControls.kt").read_text()
        self.assertIn("FlowRow(", source)
        self.assertIn("Alignment.End", source)
        head = source.split("internal fun LogCardHeader", 1)[1]
        self.assertIn("Modifier.weight(1f)", head)
        self.assertIn("compact = true", head)
        self.assertIn("contentDescription = toggleLabel", head)
        self.assertNotIn("BoxWithConstraints", head)
        self.assertIn("OutlinedButton(", source)
        self.assertIn("sizeIn(minWidth = 48.dp, minHeight = 48.dp)", source)
        self.assertIn("lines.joinToString", source)

    def test_server_diagnostics_retains_copy_and_export(self):
        source = (SCREENS / "SettingsScreen.kt").read_text()
        section = source.split("SettingsPage.SERVER ->", 1)[1].split("SettingsPage.BACKUPS ->", 1)[0]
        self.assertIn("LogCardActions(", section)
        self.assertIn("LogOutlineAction(stringResource(R.string.ui_export_logs)", section)
        self.assertIn("CopyLogsButton(hasContent = true)", section)
        self.assertIn("Intent.ACTION_SEND", section)


if __name__ == "__main__":
    unittest.main()
