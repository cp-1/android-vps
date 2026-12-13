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
        for scheme in ("DarkVpsPalette", "LightVpsPalette"):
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
        self.assertIn("isSystemInDarkTheme()", theme)
        self.assertIn("LocalVpsPalette provides", theme)
        self.assertEqual(2, activity.count("SystemBarStyle.auto("))
        self.assertIn("page == AppPage.TERMINAL) Modifier else Modifier.widthIn(max = 1080.dp)", shell)

    def test_responsive_indexes_and_loading_do_not_compose_a_placeholder_grid(self):
        services = (UI / "screens/ServicesScreen.kt").read_text()
        settings = (UI / "screens/SettingsScreen.kt").read_text()
        files = (UI / "screens/FilesScreen.kt").read_text()
        self.assertIn("GridCells.Adaptive(280.dp)", services)
        self.assertIn("maxWidth >= 680.dp", settings)
        self.assertIn("if (listing != null) folders.SaveableStateProvider(path)", files)
