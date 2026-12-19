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
        self.assertIn("BorderedIconButton(onClick = onBack", app)

    def test_button_targets_can_grow_and_actions_wrap(self):
        common = read("Components.kt")
        self.assertIn("FlowRow(", common.split("internal fun ActionRow", 1)[1])
        self.assertIn("sizeIn(minWidth = 48.dp, minHeight = 48.dp)", common)
        self.assertIn("heightIn(min = 52.dp)", common)
        for name in ("DatabasesSection", "ProjectsScreen", "SchedulesSection", "ServicesScreen", "SettingsScreen", "TunnelScreen"):
            self.assertRegex(read(f"screens/{name}.kt"), r"ActionRow(?:\([^\n]*\))? \{", name)
        self.assertIn("width(keyWidth).heightIn(min = 48.dp)", read("screens/TerminalScreen.kt"))

    def test_actions_without_prerequisites_do_not_look_tappable(self):
        projects = read("screens/ProjectsScreen.kt")
        self.assertIn("val debianReady = controller.rootfs.installed", projects)
        self.assertRegex(projects, r"if \(debianReady\) \{[\s\S]*?PrimaryButton\(stringResource\(R.string.ui_new\)")
        settings = read("screens/SettingsScreen.kt")
        install = settings.split("onClick = { downloadAndInstall(latest) }", 1)[1].split("modifier =", 1)[0]
        for guard in ("updater.updatesEnabled", "!backupBusy", "!databaseState.busy", "!state.installing"):
            self.assertIn(guard, install)

    def test_database_actions_wrap_without_removing_scroll_from_data(self):
        source = read("screens/DatabasesSection.kt")
        actions = source.split('item(key = "actions")', 1)[1].split("if (ready) {", 1)[0]
        self.assertIn("ActionRow {", actions)
        self.assertNotIn("horizontalScroll", actions)
        self.assertIn("Modifier.horizontalScroll(rememberScrollState())", source)

    def test_service_cards_have_one_port_mapping_and_one_log_action(self):
        service = read("screens/ServicesScreen.kt").split("private fun ServicesList", 1)[1]
        self.assertEqual(1, service.count("val managedPort = when (service.id)"))
        self.assertEqual(1, service.count("R.string.ui_hide_logs"))
        self.assertNotIn("FilledIconButton(", service)

    def test_services_uses_subpages_and_shared_back(self):
        screen = read("screens/ServicesScreen.kt")
        for key in ("PROCESSES", "RUNTIMES", "DATABASES", "SCHEDULES", "PORTS", "PHP_EXTENSIONS"):
            self.assertIn(f"ServicesPage.{key} ->", screen)
        self.assertNotIn("SegmentedRow", screen)
        self.assertNotIn("Role.Tab", screen)
        self.assertIn('servicePageState.SaveableStateProvider(page?.name ?: "index")', screen)
        self.assertIn("if (this == PHP_EXTENSIONS) RUNTIMES else null", screen)
        app = read("AppRoot.kt")
        self.assertIn("servicesKey = servicesPage.parent?.name", app)
        self.assertIn("settingsPage?.title ?: servicesPage?.title ?: page.label", app)
        self.assertEqual(2, app.count("backLabel = backLabel"))

    def test_manage_ports_has_visible_and_wired_button_actions(self):
        screen = read("screens/ServicesScreen.kt")
        self.assertIn("PrimaryButton(stringResource(R.string.ui_manage_ports)", screen)
        self.assertIn("onOpen(ServicesPage.PORTS)", screen)
        ports = read("screens/ServicePortsDialog.kt")
        self.assertIn("PortEditButton(", ports)
        self.assertIn("onClick = { editingKey = service.name }", ports)
        self.assertIn("BorderedButton(", ports)
        self.assertIn("modifier.heightIn(min = 48.dp)", ports)
        self.assertIn("onSave = { controller.changePort(editing, it) }", ports)
        self.assertIn("candidate in 1024..65535", ports)
