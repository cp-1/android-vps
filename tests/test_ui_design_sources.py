"""Host checks for palette contrast and app-wide UI wiring."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/ui"


def brightness(hex_color):
    channels = [int(hex_color[i:i + 2], 16) / 255.0 for i in (0, 2, 4)]
    return sum(w * (c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4)
               for w, c in zip((0.2126, 0.7152, 0.0722), channels))


class UiDesignSources(unittest.TestCase):
    def test_palette_text_and_primary_actions_have_aa_contrast(self):
        source = (UI / "theme/Color.kt").read_text()
        for scheme in ("DarkVpsPalette", "LightVpsPalette", "AmoledVpsPalette"):
            block = source.split(f"val {scheme} = VpsPalette(", 1)[1].split("\n)", 1)[0]
            palette = dict(re.findall(r"(\w+) = Color\(0xFF([0-9A-F]{6})\)", block))
            pairs = [(f, b) for f in ("text", "muted", "action", "success", "danger")
                     for b in ("canvas", "panel", "raised")]
            pairs += [("action", "onAction"), ("danger", "onDanger")]
            for fg, bg in pairs:
                lo, hi = sorted((brightness(palette[fg]), brightness(palette[bg])))
                self.assertGreaterEqual((hi + 0.05) / (lo + 0.05), 4.5, (scheme, fg, bg))

    def test_system_theme_applies_without_constraining_terminal_viewport(self):
        theme = (UI / "theme/Theme.kt").read_text()
        activity = (UI.parent / "MainActivity.kt").read_text()
        shell = (UI / "AppRoot.kt").read_text()
        self.assertIn("appTheme.isDark(isSystemInDarkTheme())", activity)
        self.assertIn("isAppearanceLightStatusBars = !dark", activity)
        self.assertIn("LocalVpsPalette provides", theme)
        self.assertEqual(2, activity.count("SystemBarStyle.auto("))
        self.assertIn("page == AppPage.TERMINAL) Modifier else Modifier.widthIn(max = 1080.dp)", shell)

    def test_services_detail_pages_share_heading_and_spacing(self):
        files = ("ServicesScreen.kt", "SchedulesSection.kt", "ServicePortsDialog.kt", "PhpExtensionsScreen.kt", "DatabasesSection.kt")
        sources = [(UI / "screens" / file).read_text() for file in files]
        for source in sources:
            self.assertIn("contentPadding = PageSpacing.Content", source)
        for route in ("PROCESSES", "RUNTIMES", "DATABASES", "SCHEDULES", "PORTS", "PHP_EXTENSIONS"):
            self.assertEqual(1, sum(source.count(f"ServicePageHeading(ServicesPage.{route})") for source in sources))
        self.assertLess(sources[0].index("ServicePageHeading(ServicesPage.RUNTIMES)"),
                        sources[0].index("if (!controller.rootfs.installed)"))

    def test_every_app_dialog_uses_the_same_frame(self):
        sources = [*UI.glob("screens/*.kt"), UI / "PageGuide.kt"]
        self.assertTrue(any("AppDialog(" in file.read_text() for file in sources))
        for file in sources:
            self.assertNotIn("AlertDialog(", file.read_text(), file.name)
        shell = (UI / "Layout.kt").read_text()
        self.assertIn("MaterialTheme.shapes.extraLarge", shell)
        self.assertIn("verticalScroll(rememberScrollState())", shell)

    def test_theme_selection_is_saved_independently_of_terminal(self):
        preference = (UI / "theme/AppTheme.kt").read_text()
        self.assertEqual(["system", "light", "dark", "amoled"], re.findall(r'^    [A-Z]+\("([^"]+)"', preference, re.M))
        self.assertIn('KEY = "app_theme"', preference)
        self.assertIn("?: SYSTEM", preference)
        self.assertIn("putString(KEY, key).apply()", preference)
        settings = (UI / "screens/SettingsScreen.kt").read_text()
        self.assertIn("AppTheme.entries.forEachIndexed", settings)
        self.assertIn("onThemeChange(option)", settings)
        self.assertNotIn("app_theme", (UI / "screens/TerminalScreen.kt").read_text())

    def test_every_main_page_uses_shared_space_below_the_toolbar(self):
        spacing = (UI / "Layout.kt").read_text()
        self.assertIn("val Top = 24.dp", spacing)
        self.assertIn("top = Top", spacing)
        for name in ("Home", "Services", "Projects", "Tunnel", "Files", "Settings"):
            source = (UI / "screens" / f"{name}Screen.kt").read_text()
            self.assertIn("PageSpacing.Content", source, name)
        terminal = (UI / "screens/TerminalScreen.kt").read_text()
        self.assertIn("top = PageSpacing.Top", terminal)
        app = (UI / "AppRoot.kt").read_text()
        self.assertIn("Box(Modifier.fillMaxSize().padding(padding)", app)

    def test_responsive_indexes_and_loading_do_not_compose_a_placeholder_grid(self):
        services = (UI / "screens/ServicesScreen.kt").read_text()
        settings = (UI / "screens/SettingsScreen.kt").read_text()
        files = (UI / "screens/FilesScreen.kt").read_text()
        self.assertIn("GridCells.Adaptive(280.dp * LocalDensity.current.fontScale", services)
        self.assertIn("maxWidth >= 680.dp", settings)
        self.assertIn("if (listing != null) folders.SaveableStateProvider(path)", files)
