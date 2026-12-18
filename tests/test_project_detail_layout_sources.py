"""Check project-detail composition and app-bar back wiring without Android UI runtime."""
from pathlib import Path
import unittest

SCREENS = Path(__file__).resolve().parents[1] / "app/src/main/java/com/karuhundeveloper/androidvps/ui/screens"


class ProjectDetailLayoutSources(unittest.TestCase):
    def test_project_detail_has_its_own_focus_order_without_a_second_page_title(self):
        source = (SCREENS / "ProjectsScreen.kt").read_text()
        route = source.split("} else if (selected != null) {", 1)[1].split("project_not_found", 1)[0]
        sections = [route.index(f'item(key = "{name}")')
                    for name in ("overview", "files", "controls", "logs", "remove")]
        self.assertEqual(sorted(sections), sections)
        self.assertNotIn("ScreenTitle(", route)
        self.assertIn("rememberSaveable(projectId)", source)
        self.assertIn("contentPadding = PageSpacing.Content", source)

    def test_scoped_files_use_toolbar_back_and_one_breadcrumb(self):
        source = (SCREENS / "FilesScreen.kt").read_text()
        self.assertIn("reportNavigateUp?.invoke(if (canGoBack)", source)
        self.assertIn("showInlineBack = onNavigateUpChanged == null", source)
        self.assertIn("showParentAction = onNavigateUpChanged == null", source)
        folder = source.split("private fun FolderToolbar(", 1)[1].split("private fun BreadcrumbLabel(", 1)[0]
        self.assertEqual(1, folder.count("LazyRow("))
        self.assertEqual(2, folder.count("ToolIcon("))
        self.assertNotIn("ScreenTitle(", folder)
        self.assertIn("PageSpacing.Content", source)

    def test_dialog_choices_wrap_with_gaps_and_keep_a_full_touch_target(self):
        source = (SCREENS / "ProjectsScreen.kt").read_text()
        form = source.split("private fun ProjectDialog(", 1)[1].split("private fun FieldLabel(", 1)[0]
        self.assertEqual(4, form.count("ProjectChoices {"))
        choices = source.split("private fun ProjectChoices(", 1)[1].split("private fun ChoiceChip(", 1)[0]
        self.assertIn("horizontalArrangement = Arrangement.spacedBy(8.dp)", choices)
        self.assertIn("verticalArrangement = Arrangement.spacedBy(6.dp)", choices)
        self.assertIn("selectableGroup()", choices)
        chip = source.split("private fun ChoiceChip(", 1)[1].split("private fun projectStatus(", 1)[0]
        self.assertLess(chip.index(".sizeIn(minWidth = 48.dp, minHeight = 48.dp)"), chip.index(".selectable("))
        self.assertIn(".heightIn(min = 30.dp)", chip)
        self.assertIn(".padding(horizontal = 10.dp, vertical = 4.dp)", chip)
        self.assertIn("softWrap = true", chip)
        self.assertNotIn("maxLines =", chip)

    def test_file_content_remains_anchored_and_preview_is_not_editable(self):
        source = (SCREENS / "FilesScreen.kt").read_text()
        self.assertIn("browser.list(scopeParts + parts)", source)
        self.assertIn("FilePreview(browser, scopeParts + parts", source)
        self.assertIn("rememberSaveable(path, installed)", source)
        self.assertRegex(source, r"SelectionContainer\s*\{\s*Text\(content")
        self.assertIn("if (listing != null) folders.SaveableStateProvider(path)", source)


if __name__ == "__main__":
    unittest.main()
