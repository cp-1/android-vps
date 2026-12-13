"""Source-level regressions for on-device import and project navigation."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/karuhundeveloper/androidvps"


class ProjectImportWiring(unittest.TestCase):
    def test_import_is_staged_and_never_starts_imported_code(self):
        source = (ROOT / "core/ProjectManager.kt").read_text()
        importer = source.split("internal fun importFiles(", 1)[1].split("fun update(", 1)[0]
        self.assertLess(importer.index("ProjectZipImporter.unpack"), importer.index("val project = publishImport"))
        self.assertIn("Files.createDirectory(target)", importer)
        self.assertIn("enabled = false", importer)
        self.assertIn("ServerService.acquireWork", importer)
        self.assertIn("lease.close()", importer)
        self.assertLess(importer.index("writeManifest(next)"), importer.index("_projects.value = next"))
        self.assertNotIn("proot.run", importer)
        self.assertNotIn("fun clone(", source)

    def test_project_folder_is_anchored_for_list_and_preview(self):
        app = (ROOT / "ui/AppRoot.kt").read_text()
        files = (ROOT / "ui/screens/FilesScreen.kt").read_text()
        self.assertIn("project = activeProject", app)
        self.assertIn('listOf("root", "projects", it.slug)', files)
        self.assertIn("browser.list(scopeParts + parts)", files)
        self.assertIn("FilePreview(browser, scopeParts + parts", files)
        self.assertIn("guestPath(parts + previewName)", files)

    def test_import_pages_use_file_picker_and_shared_layout(self):
        ui = (ROOT / "ui/screens/ProjectImportScreen.kt").read_text()
        self.assertIn("ActivityResultContracts.OpenDocument()", ui)
        self.assertIn("PageSpacing.Content", ui)
        self.assertIn("GitHubProjectSource.parse", ui)
        self.assertIn("project_import_no_autorun", ui)


if __name__ == "__main__":
    unittest.main()
