"""Port and MariaDB setup wiring checks. No Android build or real MariaDB server."""
from pathlib import Path
import subprocess
import unittest

ROOT = Path(__file__).resolve().parents[1]
PKG = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"
ASSETS = ROOT / "app/src/main/assets/scripts"


class ServicePortSources(unittest.TestCase):
    def setUp(self):
        self.controller = (PKG / "core/ServerController.kt").read_text()
        self.ports = (PKG / "core/ServicePorts.kt").read_text()

    def test_listeners_reach_actual_commands_and_routes(self):
        for literal in ("--port=", "settings.mariaPort", "settings.postgresPort.toString()",
                        '"-h", "127.0.0.1"', '"PORT" to settings.nodePort.toString()',
                        "settings.sshPort.toString()", "mcp.start(settings.mcpPort"):
            with self.subTest(literal=literal):
                self.assertIn(literal, self.controller)
        self.assertIn("state.webPort", (PKG / "ui/screens/HomeScreen.kt").read_text())
        self.assertIn("state.webPort", (PKG / "ui/screens/TunnelScreen.kt").read_text())

    def test_collision_checks_and_backup_guard_precede_port_apply(self):
        edit = self.controller.split("suspend fun changePort", 1)[1].split("fun mcpToken", 1)[0]
        for phrase in ("1024..65535", "CADDY_ADMIN", "projects.state.value", "ServicePortFiles.available",
                       "backups.busy", "runners[it]?.active()"):
            self.assertLess(edit.index(phrase), edit.index("ServicePortFiles.apply"))
        self.assertIn("validate()", self.ports)
        self.assertIn("written.asReversed()", self.ports)
        self.assertIn("StandardCopyOption.ATOMIC_MOVE", self.ports)

    def test_recovery_and_admin_bootstrap_remain_local(self):
        runtime = (ASSETS / "runtime.sh").read_text()
        stack = (ASSETS / "install-stack.sh").read_text()
        self.assertIn("runtime.sh mariadb install", stack)
        bootstrap = runtime.split("mariadb_prepare() (", 1)[1].split('case "$KIND" in', 1)[0]
        self.assertIn("--skip-networking", bootstrap)
        self.assertIn("SELECT 1", bootstrap)
        self.assertLess(bootstrap.index("SELECT 1"), bootstrap.index('mv -f -- "$CONFIG"'))
        self.assertNotIn("DROP USER", bootstrap)
        self.assertNotIn("rm -rf", bootstrap)
        for script in ("runtime.sh", "install-stack.sh"):
            subprocess.run(["sh", "-n", ASSETS / script], check=True)

    def test_restart_attempts_are_bounded(self):
        runner = self.controller.split("private inner class Runner", 1)[1]
        self.assertNotIn("failures = 0\n                        backoff", runner)
        self.assertIn("failures >= MAX_FAILURES", runner)


if __name__ == "__main__":
    unittest.main()
