"""Check navigation and input wiring without Gradle or an Android build."""
from pathlib import Path
import re
import unittest
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"


class SettingsTerminalSources(unittest.TestCase):
    def test_all_settings_destinations_are_unique_reachable_and_documented(self):
        source = (PACKAGE / "ui/screens/SettingsScreen.kt").read_text()
        guide = (ROOT / "docs/pages/settings.md").read_text()
        app = (PACKAGE / "ui/AppRoot.kt").read_text()
        resources = ET.parse(ROOT / "app/src/main/res/values/strings.xml")
        labels = {e.attrib["name"]: (e.text or "").strip('"') for e in resources.findall("string")}
        enum = source.split("internal enum class SettingsPage", 1)[1].split("}", 1)[0]
        routes = dict(re.findall(r'^    ([A-Z]+)\(R.string.(settings_\w+),', enum, re.M))
        self.assertEqual(10, len(routes))
        index = source.split("private fun SettingsIndex", 1)[1].split("private fun SettingsGroup", 1)[0]
        screens = source.split("when (page) {", 1)[1]
        self.assertCountEqual(routes.keys(), re.findall(r'SettingsPage\.([A-Z]+)', index))
        self.assertCountEqual(routes.keys(), re.findall(r'SettingsPage\.([A-Z]+) -> \{', screens))
        for title in routes.values():
            self.assertIn(f"**{labels[title]}**", guide)
        self.assertIn("BackHandler(enabled = goUp != null && !drawer.isOpen)", app)
        self.assertIn("settingsKey = null; guideVisible = false", app)
        self.assertLess(app.index("if (onBack != null)"), app.index("else if (onMenu != null)"))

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
        self.assertRegex(source, r"title = \{ Text\(stringResource\(R.string.ui_remove_debian[\w]*\)\) \}")

    def test_android_terminal_uses_real_view_and_one_passthrough_session(self):
        source = (PACKAGE / "ui/screens/TerminalScreen.kt").read_text()
        pty = (PACKAGE / "core/TerminalSession.kt").read_text()
        self.assertIn("AndroidView(", source)
        self.assertIn("TerminalView(ctx, null)", source)
        self.assertIn("native.attachSession(session)", source)
        self.assertIn("proot.command(listOf(\"/bin/bash\", \"-l\"))", pty)
        self.assertNotIn("PrimaryButton", source)
        self.assertNotIn("TerminalBuffer(", pty)
        self.assertIn("terminal.releaseView(native)", source)
        detached = pty.split("fun releaseView", 1)[1].split("fun viewReady", 1)[0]
        self.assertNotIn("finishIfRunning", detached)

    def test_clipboard_multiline_is_confirmed_and_theme_is_persistent(self):
        source = (PACKAGE / "ui/screens/TerminalScreen.kt").read_text()
        settings = (PACKAGE / "core/Settings.kt").read_text()
        self.assertIn("pendingPaste = text else session?.emulator?.paste(text)", source)
        self.assertIn("if (running) session?.emulator?.paste(text)", source)
        self.assertIn("controller.settings.terminalTheme = choice.name", source)
        self.assertIn('putString("terminal_theme", value)', settings)
        self.assertIn("R.string.terminal_theme_light", source)
        self.assertIn("R.string.terminal_theme_dark", source)
        self.assertIn("R.string.terminal_theme_system", source)
        self.assertIn("view?.setTopRow(0)", source)


if __name__ == "__main__":
    unittest.main()
