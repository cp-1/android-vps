"""Simulate PHP extension operations without touching APT or any installed PHP."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "app/src/main/assets/scripts/php-extensions.sh"


class PhpExtensionCommands(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        self.bin = self.root / "bin"
        self.bin.mkdir()
        self.script = self.root / "php-extensions.sh"
        source = SCRIPT.read_text()
        source = source.replace("/usr/bin/php$version", '$TEST_ROOT/bin/php"$version"')
        source = source.replace("/usr/sbin/php-fpm$version", '$TEST_ROOT/bin/php-fpm"$version"')
        source = source.replace("/etc/php/$version/mods-available", "$TEST_ROOT/$version/mods-available")
        self.script.write_text(source)
        self.ini = self.root / "8.2/mods-available"
        self.ini.mkdir(parents=True)
        self.env = dict(os.environ, PATH=f"{self.bin}:{os.environ['PATH']}", TEST_ROOT=str(self.root))
        php = """#!/bin/sh
printf '%s\\n' '[PHP Modules]' Core PDO
if [ -f "$TEST_ROOT/$0_SUFFIX" ]; then echo mbstring; fi
printf '%s\\n' '' '[Zend Modules]' 'Zend OPcache'
"""
        self.executable("php8.2", php.replace("$0_SUFFIX", "state-cli"))
        self.executable("php-fpm8.2", php.replace("$0_SUFFIX", "state-fpm"))
        self.executable("phpenmod", '#!/bin/sh\nprintf "%s\\n" "$*" >> "$TEST_ROOT/toggles"\ntouch "$TEST_ROOT/state-$4"\n')
        self.executable("phpdismod", '#!/bin/sh\nprintf "%s\\n" "$*" >> "$TEST_ROOT/toggles"\nrm -f "$TEST_ROOT/state-$4"\n')
        self.executable(
            "apt-get",
            """#!/bin/sh
printf '%s\\n' "$*" >> "$TEST_ROOT/apt"
case "$*" in
    *"install php8.2-mbstring") touch "$TEST_ROOT/8.2/mods-available/mbstring.ini" ;;
esac
""",
        )

    def executable(self, name, body):
        path = self.bin / name
        path.write_text(body)
        path.chmod(0o700)

    def invoke(self, *args):
        return subprocess.run(
            ["sh", str(self.script), *args], env=self.env, capture_output=True, text=True, timeout=10
        )

    def test_cli_and_fpm_have_separate_inventory(self):
        (self.root / "state-cli").touch()
        (self.ini / "mbstring.ini").touch()
        result = self.invoke("inspect", "8.2")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("CLI:mbstring", result.stdout.splitlines())
        self.assertIn("INI:mbstring", result.stdout.splitlines())
        self.assertNotIn("FPM:mbstring", result.stdout.splitlines())

    def test_toggle_only_the_requested_sapi(self):
        (self.ini / "mbstring.ini").touch()
        enable = self.invoke("enable", "8.2", "mbstring", "fpm")
        self.assertEqual(enable.returncode, 0, enable.stderr)
        self.assertTrue((self.root / "state-fpm").exists())
        self.assertFalse((self.root / "state-cli").exists())
        self.assertEqual((self.root / "toggles").read_text().strip(), "-v 8.2 -s fpm mbstring")
        disable = self.invoke("disable", "8.2", "mbstring", "fpm")
        self.assertEqual(disable.returncode, 0, disable.stderr)
        self.assertFalse((self.root / "state-fpm").exists())

    def test_install_targets_exact_version_and_disallows_package_removal(self):
        result = self.invoke("install", "8.2", "mbstring")
        self.assertEqual(result.returncode, 0, result.stderr)
        update, install = (self.root / "apt").read_text().splitlines()
        self.assertTrue(update.endswith("update"))
        self.assertEqual(install, "--no-remove --no-install-recommends -y install php8.2-mbstring")

    def test_invalid_input_and_missing_module_do_not_mutate(self):
        for args in [
            ("install", "8.2; id", "mbstring"),
            ("install", "8.2", "php-cli"),
            ("enable", "8.2", "mbstring", "apache2"),
            ("enable", "8.2", "mbstring", "cli"),
        ]:
            with self.subTest(args=args):
                self.assertNotEqual(self.invoke(*args).returncode, 0)
        self.assertFalse((self.root / "apt").exists())
        self.assertFalse((self.root / "toggles").exists())

    def test_reports_configuration_that_did_not_apply(self):
        (self.ini / "mbstring.ini").touch()
        self.executable("phpenmod", "#!/bin/sh\nexit 0\n")
        result = self.invoke("enable", "8.2", "mbstring", "cli")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("did not apply", result.stderr)


if __name__ == "__main__":
    unittest.main()
