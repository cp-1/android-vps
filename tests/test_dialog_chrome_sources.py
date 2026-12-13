"""Host source checks for visible dialog actions, not device geometry."""
from pathlib import Path
import re
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/karuhundeveloper/androidvps/ui"


class DialogChromeSources(unittest.TestCase):
    def test_dialog_footer_controls_have_visible_shared_borders(self):
        total = 0
        for path in [UI / "PageGuide.kt", *(UI / "screens").glob("*.kt")]:
            source = path.read_text()
            for match in re.finditer(r'(confirmButton|dismissButton)\s*=\s*\{\s*(\w+)\(', source):
                total += 1
                self.assertEqual("DialogButton", match[2], (path.name, match[1]))
        self.assertGreaterEqual(total, 14)
        shell = (UI / "Layout.kt").read_text()
        self.assertIn("OutlinedButton(", shell)
        self.assertIn("BorderStroke(if (focused) 2.dp else 1.dp, edge)", shell)
        self.assertIn("minHeight = 48.dp", shell)
        self.assertIn("collectIsFocusedAsState()", shell)
        self.assertIn("DialogTone.DESTRUCTIVE -> colors.error", shell)
        self.assertIn("verticalScroll(rememberScrollState())", shell)

    def test_folder_back_and_short_screen_navigation_use_shared_toolbar(self):
        app = (UI / "AppRoot.kt").read_text()
        self.assertIn("if (nestedBack != null) nestedBack() else projectFiles = false", app)
        self.assertIn("onNavigateUpChanged = setProjectFolderBack", app)
        self.assertIn("showBottomNav = !imeVisible && maxHeight >= 420.dp", app)
        self.assertIn("R.string.project_files_title", app)


if __name__ == "__main__":
    unittest.main()
