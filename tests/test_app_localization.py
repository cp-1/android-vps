"""Resource and UI wiring checks; does not build or launch Android."""
from collections import Counter
from pathlib import Path
import re
import unittest
from xml.etree import ElementTree as ET

MAIN = Path(__file__).resolve().parents[1] / "app/src/main"
PACKAGE = MAIN / "java/com/karuhundeveloper/androidvps"


def resource_strings(folder: str) -> dict[str, str]:
    strings = ET.parse(MAIN / "res" / folder / "strings.xml").findall("string")
    result = {e.attrib["name"]: (e.text or "").strip('"') for e in strings}
    if len(strings) != len(result):
        raise ValueError(f"Duplicate string ID in {folder}")
    return result


class AppLocalization(unittest.TestCase):
    def test_locales_cover_same_strings_and_format_arguments(self):
        default = resource_strings("values")
        translated = resource_strings("values-in")
        self.assertEqual({"app_name"}, default.keys() - translated.keys())
        self.assertEqual(set(), translated.keys() - default.keys())
        for key, indonesian in translated.items():
            with self.subTest(resource=key):
                self.assertTrue(indonesian)
                formatter = r"%(\d+)\$([a-zA-Z])"
                self.assertEqual(Counter(re.findall(formatter, default[key])),
                                 Counter(re.findall(formatter, indonesian)))
        for key, en, id_text in (
            ("page_settings", "Settings", "Pengaturan"),
            ("settings_language", "Language", "Bahasa"),
            ("settings_back", "Back to Settings", "Kembali ke Pengaturan"),
            ("logs_copy", "Copy logs", "Salin log"),
        ):
            self.assertEqual(en, default[key])
            self.assertEqual(id_text, translated[key])

    def test_source_references_existing_resource_ids(self):
        default = resource_strings("values")
        for file in PACKAGE.rglob("*.kt"):
            source = file.read_text()
            ids = re.findall(r"(?<!android\.)\bR\.string\.(\w+)", source)
            self.assertFalse(set(ids) - default.keys(), file.relative_to(PACKAGE))

    def test_language_switch_keeps_controller_and_saves_preference(self):
        activity = (PACKAGE / "MainActivity.kt").read_text()
        language = (PACKAGE / "ui/AppLanguage.kt").read_text()
        self.assertIn("super.attachBaseContext(AppLanguage.wrap(newBase))", activity)
        self.assertIn("(application as AndroidVpsApp).controller", activity)
        self.assertIn("next.save(this)) recreate()", activity)
        self.assertIn('"en", "English"', language)
        self.assertIn('"id", "Bahasa Indonesia"', language)
        self.assertIn("createConfigurationContext", language)
        self.assertNotIn("Locale.setDefault", language)

    def test_settings_diagnostics_can_be_copied_without_share_sheet(self):
        source = (PACKAGE / "ui/screens/SettingsScreen.kt").read_text()
        route = source.split("SettingsPage.SERVER -> {", 1)[1].split("SettingsPage.BACKUPS", 1)[0]
        self.assertIn("CopyLogsButton(hasContent = true) { controller.exportLogs() }", route)
        self.assertIn("Intent.createChooser", route)


if __name__ == "__main__":
    unittest.main()
