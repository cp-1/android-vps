"""Check navigation and input wiring without Gradle or an Android build."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"


class SettingsTerminalSources(unittest.TestCase):
    def test_all_settings_destinations_are_unique_reachable_and_documented(self):
        source = (PACKAGE / "ui/screens/SettingsScreen.kt").read_text()
        guide = (ROOT / "docs/pages/settings.md").read_text()
        enum = source.split("private enum class SettingsPage", 1)[1].split("}", 1)[0]
        routes = dict(re.findall(r'^    ([A-Z]+)\("([^"]+)"', enum, re.M))
        self.assertEqual(9, len(routes))
        index = source.split("private fun SettingsIndex", 1)[1].split("private fun SettingsGroup", 1)[0]
        screens = source.split("when (page) {", 1)[1]
        self.assertCountEqual(routes.keys(), re.findall(r'SettingsPage\.([A-Z]+)', index))
        self.assertCountEqual(routes.keys(), re.findall(r'SettingsPage\.([A-Z]+) -> \{', screens))
        for title in routes.values():
            self.assertIn(f"**{title}**", guide)
        self.assertIn("BackHandler(enabled = allowBack && page != null)", source)
        self.assertIn("allowBack = !drawer.isOpen", (PACKAGE / "ui/AppRoot.kt").read_text())

    def test_backup_and_debian_actions_stay_on_their_pages(self):
        source = (PACKAGE / "ui/screens/SettingsScreen.kt").read_text()
        data = source.split("SettingsPage.BACKUPS -> {", 1)[1].split("SettingsPage.SSH -> {", 1)[0]
        for action in ("exportManifest.launch", "importManifest.launch", "pickRestore.launch",
                       "createBackup(includeDatabases = true)", "createBackup(includeDatabases = false)"):
            self.assertIn(action, data)
        maintenance = source.split("SettingsPage.DEBIAN -> {", 1)[1].split("if (confirmReset)", 1)[0]
        self.assertIn("confirmReset = true", maintenance)
        self.assertIn("!backupBusy", maintenance)
        self.assertEqual(1, source.count("controller.reset()"))
        self.assertIn('title = { Text("Remove Debian?") }', source)

    def test_command_and_clipboard_paths_are_separate(self):
        source = (PACKAGE / "ui/screens/TerminalScreen.kt").read_text()
        paste = source.split("fun pasteClipboard()", 1)[1].split("Column(Modifier.fillMaxSize()", 1)[0]
        self.assertIn("editDraft", paste)
        self.assertNotIn("sendLine", paste)
        send = source.split("fun send()", 1)[1].split("fun sendKey", 1)[0]
        self.assertIn("it.isISOControl()", send)
        self.assertIn("controller.terminal.sendLine(command)", send)
        self.assertIn('if (accepted && input == command) input = ""', send)

    def test_scrollback_uses_content_changes_and_can_resume(self):
        source = (PACKAGE / "ui/screens/TerminalScreen.kt").read_text()
        self.assertIn("LaunchedEffect(lines, followOutput, fontSize)", source)
        self.assertIn("DragInteraction.Start) followOutput = false", source)
        self.assertIn('Text("Jump to latest"', source)
        self.assertIn("item { Spacer(Modifier.height(1.dp)) }", source)


if __name__ == "__main__":
    unittest.main()
