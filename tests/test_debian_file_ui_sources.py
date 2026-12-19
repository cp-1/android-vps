"""Source guards for the file browser UI; does not launch Compose or build an APK."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SCREEN = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/ui/screens/FilesScreen.kt"

class DebianFileUiSources(unittest.TestCase):
    def test_adaptive_layout_and_scroll_restoration(self):
        source = SCREEN.read_text()
        self.assertIn("layout ?: (maxWidth >= 600.dp * fontScale)", source)
        self.assertIn("GridCells.Adaptive(minimumTile)", source)
        self.assertIn("LocalDensity.current.fontScale", source)
        self.assertIn("folders.SaveableStateProvider(path)", source)
        self.assertIn("LazyVerticalGrid(", source)

    def test_breadcrumbs_and_preview_use_debian_relative_paths(self):
        source = SCREEN.read_text()
        self.assertIn("onNavigate(parts.take(i + 1).debianPath())", source)
        self.assertIn("guestPath(parts + previewName)", source)
        self.assertIn("browser.readText(parts, name)", source)
        self.assertIn("preview != null -> preview = null", source)
        self.assertIn("Modifier.size(48.dp)", source)
        self.assertNotIn("AlertDialog(", source)

    def test_filter_and_sort_keep_folders_above_regular_files(self):
        source = SCREEN.read_text()
        self.assertIn("it.kind != DebianFiles.Kind.DIRECTORY", source)
        self.assertIn("SortFiles.RECENT", source)
        self.assertIn("SortFiles.SIZE", source)
        self.assertIn("it.name.contains(query.trim(), ignoreCase = true)", source)


    def test_file_tools_and_rows_use_hierarchy_without_boxing_every_action(self):
        source = SCREEN.read_text()
        self.assertNotIn("BorderedIconButton", source)
        self.assertNotIn("BorderedButton", source)
        self.assertIn("IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp))", source)
        self.assertIn("BreadcrumbLink(onClick", source)
        self.assertIn("if (!first) HorizontalDivider", source)
        self.assertIn("if (filtered) R.string.files_empty else R.string.files_empty_folder", source)
        app = (SCREEN.parents[1] / "AppRoot.kt").read_text()
        self.assertIn("flatTools = page == AppPage.FILES || (page == AppPage.PROJECTS && projectFiles)", app)
