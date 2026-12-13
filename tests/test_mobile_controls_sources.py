"""Regression guards for mobile action wiring, not Android layout instrumentation."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/ui"


def read(name):
    return (UI / name).read_text()


class MobileControlSources(unittest.TestCase):
    def test_settings_has_distinct_saveable_scroll_and_shared_back_path(self):
        source = read("screens/SettingsScreen.kt")
        region = source.split("val settingsScroll = rememberSaveableStateHolder()", 1)[1]
        scope = region.split("when (page)", 1)[0]
        self.assertIn('settingsScroll.SaveableStateProvider(page?.name ?: "index")', scope)
        self.assertIn(".verticalScroll(rememberScrollState())", scope)
        self.assertNotIn("scrollTo(", region)
        app = read("AppRoot.kt")
        self.assertIn("settingsKey = null; guideVisible = false", app)
        self.assertIn("goUp?.invoke()", app)
        self.assertIn("IconButton(onClick = onBack)", app)

    def test_button_targets_can_grow_and_actions_wrap(self):
        common = read("Components.kt")
        self.assertIn("FlowRow(", common.split("internal fun ActionRow", 1)[1])
        self.assertIn("sizeIn(minWidth = 48.dp, minHeight = 48.dp)", common)
        self.assertIn("heightIn(min = 52.dp)", common)
        for name in ("DatabasesSection", "ProjectsScreen", "SchedulesSection", "ServicesScreen", "SettingsScreen", "TunnelScreen"):
            self.assertIn("ActionRow {", read(f"screens/{name}.kt"), name)
        self.assertIn("width(48.dp).heightIn(min = 48.dp)", read("screens/TerminalScreen.kt"))

    def test_actions_without_prerequisites_do_not_look_tappable(self):
        projects = read("screens/ProjectsScreen.kt")
        self.assertIn("val debianReady = controller.rootfs.installed", projects)
        self.assertRegex(projects, r"if \(debianReady\) \{[\s\S]*?ActionButton\(stringResource\(R.string.ui_new\)")
        settings = read("screens/SettingsScreen.kt")
        install = settings.split("onClick = { downloadAndInstall(latest) }", 1)[1].split("modifier =", 1)[0]
        for guard in ("updater.updatesEnabled", "!backupBusy", "!databaseState.busy", "!state.installing"):
            self.assertIn(guard, install)

    def test_database_actions_wrap_without_removing_scroll_from_data(self):
        source = read("screens/DatabasesSection.kt")
        actions = source.split("private fun DatabaseRow", 1)[1].split("private fun DbField", 1)[0]
        self.assertIn("ActionRow {", actions)
        self.assertNotIn("horizontalScroll", actions)
        self.assertIn("Column(Modifier.horizontalScroll(rememberScrollState()))", source)

    def test_service_cards_have_one_port_mapping_and_one_log_action(self):
        service = read("screens/ServicesScreen.kt").split("private fun ServicesList", 1)[1]
        self.assertEqual(1, service.count("val managedPort = when (service.id)"))
        self.assertEqual(1, service.count("R.string.ui_hide_logs"))
        self.assertNotIn("FilledIconButton(", service)

    def test_services_tabs_use_width_and_font_scale(self):
        services = read("screens/ServicesScreen.kt")
        tabs = services.split("private fun SegmentedRow", 1)[1].split("private fun ServicesList", 1)[0]
        self.assertIn("maxWidth / LocalDensity.current.fontScale", tabs)
        self.assertIn("labels.indices.chunked(columns)", tabs)
        self.assertNotIn("maxLines = 1", tabs)
