"""Recovery safety wiring checks; does not run MariaDB or compile Android."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"
CORE = PACKAGE / "core"


class MariaDbRecoverySources(unittest.TestCase):
    def setUp(self):
        self.recovery = (CORE / "MariaDbRecovery.kt").read_text()
        self.manager = (CORE / "DatabaseManager.kt").read_text()
        self.screen = (PACKAGE / "ui/screens/DatabasesSection.kt").read_text()

    def test_destructive_drop_first_publishes_a_checked_recovery_point(self):
        create = self.recovery.split("fun create(", 1)[1].split("fun restore(", 1)[0]
        drop = self.recovery.split("fun drop(", 1)[1].split("fun tables(", 1)[0]
        self.assertIn("dumpCode == 0 && sql.length() > 0", create)
        self.assertIn("stage.renameTo(File(root, id))", create)
        self.assertIn("syncDirectory(root)", create)
        self.assertLess(drop.index("create(database)"), drop.index("DROP DATABASE"))
        self.assertNotIn("DROP USER", self.recovery + self.manager)

    def test_restore_checks_checksum_reserves_name_then_imports(self):
        restore = self.recovery.split("fun restore(", 1)[1].split("fun drop(", 1)[0]
        self.assertLess(restore.index("sha256(record.sql)"), restore.index("CREATE DATABASE"))
        self.assertLess(restore.index("CREATE DATABASE"), restore.index("input = record.sql"))
        self.assertNotIn("CREATE DATABASE IF NOT EXISTS", restore)
        self.assertIn("recovery point was kept", restore.lower())

    def test_database_navigation_uses_pages_not_browsing_popups(self):
        app = (PACKAGE / "ui/AppRoot.kt").read_text()
        services = (PACKAGE / "ui/screens/ServicesScreen.kt").read_text()
        self.assertNotIn("DatabaseDialog(", self.screen)
        self.assertNotIn("DatabaseBrowser(", self.screen)
        self.assertNotIn("FilterChip(", self.screen)
        self.assertIn("DatabaseRoute(DatabasePage.TABLE, database, tableName)", self.screen)
        self.assertIn("DatabasePage.TABLE -> DatabaseRoute(DatabasePage.DETAIL, database)", self.screen)
        self.assertIn("databaseRoute = databaseParent", app)
        self.assertIn("SaveableStateProvider(databaseRoute.key)", services)
        self.assertEqual(2, self.screen.count("AppDialog("))
        self.assertIn("controller.databases.preview(database, table)", self.screen)
        self.assertIn("horizontalScroll(rememberScrollState())", self.screen)

    def test_preview_is_capped_and_confirmation_required_for_drop(self):
        preview = self.recovery.split("fun preview(", 1)[1].split("private fun requireDatabase", 1)[0]
        for item in ("BASE TABLE", "LIMIT 12", "LIMIT 25", "max_statement_time = 5"):
            self.assertIn(item, preview)
        self.assertIn("R.string.ui_save_point_and_drop", self.screen)
        self.assertIn("enabled = writersStopped && !databases.busy", self.screen)
        self.assertIn("withContext(Dispatchers.IO + NonCancellable)", self.manager)


if __name__ == "__main__":
    unittest.main()
