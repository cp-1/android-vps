"""Source-level regressions for responsive MariaDB screens; no Android APK is built."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"
DB = PACKAGE / "ui/screens/DatabasesSection.kt"
MANAGER = PACKAGE / "core/DatabaseManager.kt"


class DatabaseResponsiveSources(unittest.TestCase):
    def setUp(self):
        self.source = DB.read_text()

    def test_narrow_or_large_font_samples_use_lazy_row_cards(self):
        self.assertIn("BoxWithConstraints(Modifier.fillMaxSize().imePadding())", self.source)
        self.assertIn("LocalDensity.current.fontScale >= 1.25f", self.source)
        self.assertIn("gridOverride ?: (maxWidth >= 640.dp && !largeText)", self.source)
        self.assertIn("itemsIndexed(sample.rows", self.source)
        self.assertIn("DatabaseSampleCard(index, sample.columns, row)", self.source)
        self.assertIn("gridOverride = !grid", self.source)

    def test_both_preview_modes_keep_full_bounded_values(self):
        previews = self.source.split("private fun DatabaseSampleCard", 1)[1].split("private fun DatabaseStatus", 1)[0]
        self.assertNotIn("maxLines =", previews)
        self.assertNotIn("TextOverflow.Ellipsis", previews)
        self.assertIn("sampleCell(value)", previews)
        self.assertIn("horizontalScroll(rememberScrollState())", previews)

    def test_large_text_form_and_destructive_confirmation_keep_clear_controls(self):
        self.assertIn("contentPadding = PageSpacing.Content", self.source)
        self.assertIn("Role.Checkbox", self.source)
        self.assertIn("checked = writersStopped, onCheckedChange = null", self.source)
        self.assertIn("PasswordVisualTransformation()", self.source)
        self.assertIn("db_show_password", self.source)
        self.assertIn("db_hide_password", self.source)

    def test_crud_notice_lifecycle_does_not_clear_diagnostics_or_busy_state(self):
        manager = MANAGER.read_text()
        self.assertIn("private val _notice = MutableStateFlow<DatabaseNotice?>(null)", manager)
        self.assertIn("DatabaseNotice(++nextNoticeId", manager)
        self.assertIn("if (isError) null else noticeScope.launch", manager)
        self.assertIn("delay(4_500)", manager)
        self.assertIn("dismissNotice(event.id)", manager)
        clear = manager.split("fun dismissNotice(", 1)[1].split("private fun publishNotice", 1)[0]
        self.assertIn("if (previous?.id == id) null else previous", clear)
        self.assertNotIn("_state", clear)
        self.assertIn('item(key = "operation-progress")', self.source)
        self.assertIn("controller.databases.dismissNotice(event.id)", self.source)
        self.assertNotIn("databases.message?.let", self.source)


if __name__ == "__main__":
    unittest.main()
