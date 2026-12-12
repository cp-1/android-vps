"""Fork release policy and updater/rootfs wiring checks; no Gradle or APK needed."""
import importlib.util
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
PKG = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"
spec = importlib.util.spec_from_file_location("verify_fork_release", ROOT / "scripts/verify-fork-release.py")
policy = importlib.util.module_from_spec(spec)
spec.loader.exec_module(policy)
PIN = "ab" * 32
BADGING = "package: name='com.karuhundeveloper.androidvps' versionCode='12' versionName='0.8.1' compileSdkVersion='36'"
CERT = f"Signer #1 certificate SHA-256 digest: {PIN}\n"


class ForkReleasePolicy(unittest.TestCase):
    def test_permanent_certificate_and_stable_apk_metadata(self):
        self.assertEqual((12, "v0.8.1"), policy.apk_metadata(BADGING, CERT, ":".join(["AB"] * 32)))

    def test_new_key_or_missing_pin_must_fail_closed(self):
        for pin in ("ff" * 32, "", "not a digest"):
            with self.subTest(pin=pin), self.assertRaises(ValueError):
                policy.apk_metadata(BADGING, CERT, pin)
        with self.assertRaises(ValueError):
            policy.apk_metadata(BADGING, CERT + CERT.replace("#1", "#2"), PIN)

    def test_preview_does_not_publish_as_stable(self):
        with self.assertRaises(ValueError):
            policy.apk_metadata(BADGING.replace("androidvps'", "androidvps.preview'"), CERT, PIN)
        with self.assertRaises(ValueError):
            policy.apk_metadata(BADGING.replace("0.8.1'", "0.8.1-preview'"), CERT, PIN)

    def test_reject_duplicate_tag_and_nonincreasing_code(self):
        previous = [{"tag_name": "v0.8.1", "assets": [{"name": "androidvps-update-12.apk"}]}]
        for code, tag in ((12, "v0.8.2"), (11, "v0.8.2"), (13, "v0.8.1")):
            with self.subTest(code=code, tag=tag), self.assertRaises(ValueError):
                policy.check_history(code, tag, previous)
        self.assertEqual("v0.8.1", policy.check_history(13, "v0.8.2", previous))

    def test_upstream_style_and_prerelease_assets_do_not_define_stable_channel(self):
        releases = [
            {"tag_name": "v0.8.0", "assets": [{"name": "androidvps-v0.8.0-debug.apk"}]},
            {"tag_name": "v0.8.5", "prerelease": True, "assets": [{"name": "androidvps-update-100.apk"}]},
        ]
        self.assertEqual((0, ""), policy.previous_stable(releases))

    def test_workflows_manual_and_stable_release_never_builds_debug(self):
        directory = ROOT / ".github/workflows"
        for name in ("release.yml", "ci.yml", "verify-androidvps.yml"):
            source = (directory / name).read_text()
            events = source.split("\non:\n", 1)[1].split("\npermissions:", 1)[0].strip()
            self.assertEqual("workflow_dispatch:", events, name)
        release = (directory / "release.yml").read_text()
        self.assertNotIn("assembleDebug", release)
        self.assertIn("ANDROIDVPS_SIGNER_SHA256", release)
        self.assertIn("androidvps-signer.sha256", release)

    def test_installer_preflight_and_rootfs_are_non_destructive(self):
        update = (PKG / "core/Updater.kt").read_text()
        self.assertIn("https://api.github.com/repos/cp-1/android-vps", update)
        self.assertNotIn("bayurifkialghifari", update)
        self.assertIn("updateSigners == currentSigners", update)
        self.assertIn("candidate.packageName == installed.packageName", update)
        self.assertIn("candidate.longVersionCode > installed.longVersionCode", update)
        self.assertLess(update.index("verifyUpdate(temp, release)"), update.index("temp.renameTo(target)"))
        self.assertIn('applicationIdSuffix = ".preview"', (ROOT / "app/build.gradle.kts").read_text())
        rootfs = (PKG / "core/Rootfs.kt").read_text()
        self.assertIn('if (installed) {\n            report(Phase.Ready)', rootfs)
        self.assertIn("requireEmptyDestination()\n            // Never replace", rootfs)
        self.assertNotIn("removeTree(paths.rootfs)", rootfs)
        refresh = rootfs.split("fun refresh()", 1)[1].split("private fun configure", 1)[0]
        self.assertNotIn("configure(paths.rootfs)", refresh)
        self.assertIn("== MANAGED_DNS", refresh)


if __name__ == "__main__":
    unittest.main()
