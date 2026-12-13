"""Source-level checks only: no Gradle, Kotlin, Android SDK, or APK build."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/ui"
PAGES = ("HOME", "SERVICES", "PROJECTS", "TERMINAL", "TUNNEL", "FILES", "SETTINGS")


class NavigationGuideSources(unittest.TestCase):
    def test_each_sidebar_destination_has_a_real_screen_and_help(self):
        app = (UI / "AppRoot.kt").read_text()
        guides = (UI / "PageGuide.kt").read_text()
        enum = app.split("internal enum class AppPage", 1)[1].split("}", 1)[0]
        self.assertEqual(PAGES, tuple(re.findall(r"^    ([A-Z]+)\(", enum, re.M)))
        for page in PAGES:
            with self.subTest(page=page):
                if page == "PROJECTS":
                    self.assertIn("AppPage.PROJECTS -> when", app)
                    self.assertIn("ProjectsScreen(", app)
                else:
                    self.assertIn(f"AppPage.{page} -> {page.title()}Screen(", app)
                self.assertEqual(1, guides.count(f"AppPage.{page} -> Guide("))
        self.assertIn("PageGuideDialog(page)", app)

    def test_phone_nav_uses_the_same_routes_and_hides_with_keyboard(self):
        app = (UI / "AppRoot.kt").read_text()
        nav = app.split("private val bottomNavPages = listOf(", 1)[1].split(")", 1)[0]
        self.assertEqual(
            ["HOME", "SERVICES", "PROJECTS", "TERMINAL"],
            re.findall(r"AppPage\.([A-Z]+)", nav),
        )
        self.assertEqual(1, app.count("showBottomNav = !imeVisible"))
        self.assertIn("onSelectPage = choosePage", app)
        self.assertIn("selected = active == page", app)

    def test_each_page_has_linked_usage_instructions(self):
        folder = ROOT / "docs/pages"
        index = (folder / "README.md").read_text()
        for page in PAGES:
            name = page.lower() + ".md"
            with self.subTest(page=page):
                self.assertIn(f"]({name})", index)
                content = (folder / name).read_text()
                self.assertIn("**Fungsi:**", content)
                self.assertGreater(len(content.splitlines()), 9)
                for link in re.findall(r"\]\(([^)]+)\)", content):
                    self.assertTrue((folder / link.split("#")[0]).is_file(), link)

    def test_apk_workflow_has_no_automatic_event(self):
        yaml = (ROOT / ".github/workflows/verify-androidvps.yml").read_text()
        events = yaml.split("on:\n", 1)[1].split("permissions:", 1)[0].strip()
        self.assertEqual("workflow_dispatch:", events)


if __name__ == "__main__":
    unittest.main()
