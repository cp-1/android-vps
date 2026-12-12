"""Check background and resumable-download wiring without an Android build."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps"


class DebianBackgroundSources(unittest.TestCase):
    def test_immutable_debian_asset_verified_before_extraction(self):
        rootfs = (PACKAGE / "core/Rootfs.kt").read_text()
        self.assertRegex(rootfs, r'SOURCE_COMMIT = "[a-f0-9]{40}"')
        self.assertRegex(rootfs, r'ARCHIVE_BLOB = "[a-f0-9]{40}"')
        self.assertIn("ARCHIVE_BYTES = 77_966_184L", rootfs)
        self.assertEqual(rootfs.count("$SOURCE_COMMIT/$ASSET"), 2)
        self.assertIn('MessageDigest.getInstance("SHA-1")', rootfs)
        self.assertIn(r'"blob $ARCHIVE_BYTES\u0000"', rootfs)
        self.assertIn("if (!verifiedArchive()) throw RestartTransfer", rootfs)
        install = rootfs.split("suspend fun install", 1)[1].split("fun clearDownload", 1)[0]
        self.assertLess(install.index("download(report)"), install.index("unpack(archive, report)"))

    def test_only_valid_partial_response_may_append(self):
        rootfs = (PACKAGE / "core/Rootfs.kt").read_text()
        transfer = rootfs.split("private fun transfer", 1)[1].split("private fun verifiedArchive", 1)[0]
        self.assertIn('header("Accept-Encoding", "identity")', transfer)
        self.assertIn('if (offset > 0) header("Range", "bytes=$offset-")', transfer)
        self.assertIn('200 -> 0L', transfer)
        self.assertIn('response.header("Content-Range") != expected', transfer)
        self.assertIn('length != ARCHIVE_BYTES - start', transfer)
        self.assertIn('if (n.toLong() > ARCHIVE_BYTES - done)', transfer)
        self.assertIn('if (done != ARCHIVE_BYTES)', transfer)
        self.assertLess(transfer.index('Content-Range'), transfer.index('FileOutputStream(archive, start > 0L)'))

    def test_pause_cancels_socket_and_for_next_launch_keeps_partial(self):
        rootfs = (PACKAGE / "core/Rootfs.kt").read_text()
        home = (PACKAGE / "ui/screens/HomeScreen.kt").read_text()
        controller = (PACKAGE / "core/ServerController.kt").read_text()
        self.assertIn('File(paths.files, "debian-arm64-$ARCHIVE_BLOB.part")', rootfs)
        self.assertIn("activeCall?.cancel()", rootfs)
        self.assertIn("report(Phase.Paused(cachedBytes(), ARCHIVE_BYTES))", rootfs)
        self.assertIn("phase = rootfs.initialPhase()", controller)
        self.assertIn('onClick = controller::pauseRootfs', home)
        self.assertIn('PrimaryButton(stringResource(R.string.ui_resume_download)', home)

    def test_stop_server_cannot_stop_active_install_work(self):
        service = (PACKAGE / "service/ServerService.kt").read_text()
        controller = (PACKAGE / "core/ServerController.kt").read_text()
        self.assertIn("if (runningServer || operations.value.isNotEmpty()) return", service)
        self.assertIn('check(!packageWork || packageOwner == null)', service)
        self.assertIn("foreground.first { it }", service)
        for method, next_method in (("installRootfs", "pauseRootfs"), ("installStack", "startAll")):
            with self.subTest(method=method):
                block = controller.split(f"fun {method}(", 1)[1].split(f"fun {next_method}(", 1)[0]
                self.assertIn("work.awaitForeground()", block)
                self.assertRegex(block, r"(?s)finally \{.*work\.close\(\)")


if __name__ == "__main__":
    unittest.main()
