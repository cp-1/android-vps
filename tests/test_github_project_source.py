"""Host tests for the strictly public, bounded GitHub project snapshot downloader."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app/src/main/java/com/karuhundeveloper/androidvps/core/GitHubProjectSource.java"
PACKAGE = "com.karuhundeveloper.androidvps.core"
PROBE = r"""
package com.karuhundeveloper.androidvps.core;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class GitHubProjectSourceProbe {
    private static final URI ENTRY =
        URI.create("https://api.github.com/repos/octocat/Hello-World/zipball");
    private static final URI ARCHIVE =
        URI.create("https://codeload.github.com/octocat/Hello-World/legacy.zip/refs/heads/main");
    private static final byte[] SAMPLE = { 'P', 'K', 3, 4, 1, 2, 3, 4, 5, 6 };
    private static final GitHubProjectSource.Source SOURCE =
        GitHubProjectSource.parse("https://github.com/octocat/Hello-World.git/");

    private static final class Response extends HttpURLConnection {
        private final int code;
        private final byte[] body;
        private final Map<String, String> headers = new LinkedHashMap<>();
        private long bodyLength = -1;
        boolean disconnected;

        Response(URI uri, int code, byte[] body) throws Exception {
            super(uri.toURL());
            this.code = code;
            this.body = body;
        }

        Response header(String key, String value) {
            headers.put(key, value);
            return this;
        }

        Response length(long length) {
            bodyLength = length;
            return this;
        }

        @Override public void connect() {}
        @Override public void disconnect() { disconnected = true; }
        @Override public boolean usingProxy() { return false; }
        @Override public int getResponseCode() { return code; }
        @Override public String getHeaderField(String name) { return headers.get(name); }
        @Override public long getContentLengthLong() { return bodyLength; }
        @Override public InputStream getInputStream() {
            if (body == null) throw new AssertionError("unexpected body read");
            return new ByteArrayInputStream(body);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static Response redirect() throws Exception {
        return new Response(ENTRY, 302, null).header("Location", ARCHIVE.toString());
    }

    private static void download(Path target, long max, Response... steps) throws Exception {
        ArrayDeque<Response> queue = new ArrayDeque<>(Arrays.asList(steps));
        GitHubProjectSource.download(SOURCE, target, uri -> {
            Response current = queue.remove();
            check(uri.toString().equals(current.getURL().toString()), "unexpected request target " + uri);
            return current;
        }, max);
        check(queue.isEmpty(), "all redirect steps were consumed");
        for (Response item : steps) {
            check(!item.getInstanceFollowRedirects(), "redirects must use the explicit check");
            check(item.getRequestProperty("Authorization") == null, "never send an auth header");
            check(item.disconnected, "connections must close");
        }
    }

    private static void expectFailure(
        GitHubProjectSource.Reason reason, Path target, long max, Response... steps
    ) throws Exception {
        try {
            download(target, max, steps);
            throw new AssertionError("expected " + reason);
        } catch (GitHubProjectSource.DownloadException e) {
            check(e.getReason() == reason, "expected " + reason + " but got " + e.getReason());
            check(!Files.exists(target), "a failed download left an archive");
            for (Response step : steps) check(step.disconnected, "failed connections must close");
        }
    }

    private static void parse() {
        check(SOURCE != null, "canonical URL should be accepted");
        check(SOURCE.getOwner().equals("octocat"), "correct owner");
        check(SOURCE.getRepository().equals("Hello-World"), "strip .git suffix");
        check(SOURCE.getCanonicalUrl().equals("https://github.com/octocat/Hello-World"), "canonical URL");
        check(SOURCE.archiveRequest().equals(ENTRY), "default-branch archive request");
        check(GitHubProjectSource.parse(" Octocat/Project.With_Dots ") != null, "support simple owner/repo");
        for (String invalid : new String[] {
            "", "/owner/repo", "http://github.com/o/r", "https://www.github.com/o/r",
            "https://github.com.evil.example/o/r", "https://gitlab.com/o/r",
            "https://user@github.com/o/r", "https://github.com:443/o/r",
            "https://github.com/o/r?branch=dev", "https://github.com/o/r#token",
            "https://github.com/o/r/tree/main", "https://github.com/o/%2e%2e",
            "o/.", "o/..", "o/.git", "a/b c", "a/b\\c", "a/b\nc", "--option/target"
        }) check(GitHubProjectSource.parse(invalid) == null, "accepted invalid repo " + invalid);
    }

    private static void redirects() throws Exception {
        check(GitHubProjectSource.redirect(ENTRY, ARCHIVE.toString()).equals(ARCHIVE), "CDN redirect");
        check(GitHubProjectSource.redirect(ENTRY, "/repositories/25/zipball").toString()
            .equals("https://api.github.com/repositories/25/zipball"), "accept GitHub moved repository");
        for (String bad : new String[] {
            null, "http://codeload.github.com/octocat/Hello-World/zip/main",
            "https://codeload.github.com.evil.example/octocat/Hello-World/zip/main",
            "https://user@codeload.github.com/octocat/Hello-World/zip/main",
            "https://codeload.github.com:1234/octocat/Hello-World/zip/main",
            "https://codeload.github.com/octocat/Hello-World/zip/main?token=secret",
            "https://api.github.com/user", "https://127.0.0.1/archive.zip", "file:///etc/passwd"
        }) {
            try {
                GitHubProjectSource.redirect(ENTRY, bad);
                throw new AssertionError("accepted disallowed redirect " + bad);
            } catch (GitHubProjectSource.DownloadException e) {
                check(e.getReason() == GitHubProjectSource.Reason.UNEXPECTED_RESPONSE, "bad redirect reason");
            }
        }
        AtomicInteger calls = new AtomicInteger();
        try {
            GitHubProjectSource.download(SOURCE, Path.of("unreachable.zip"), uri -> {
                int ignored = calls.incrementAndGet();
                try { return new Response(uri, 302, null).header("Location", ENTRY.toString()); }
                catch (Exception impossible) { throw new AssertionError(impossible); }
            }, 100);
            throw new AssertionError("redirect loop did not stop");
        } catch (GitHubProjectSource.DownloadException e) {
            check(calls.get() == 4, "redirect loop should take four requests at most");
        }
    }

    private static void downloadChecks(Path dir) throws Exception {
        Path archive = dir.resolve("download.zip");
        download(archive, 50, redirect(), new Response(ARCHIVE, 200, SAMPLE).length(SAMPLE.length));
        check(Arrays.equals(Files.readAllBytes(archive), SAMPLE), "archive bytes");
        try {
            download(archive, 50, redirect(), new Response(ARCHIVE, 200, SAMPLE));
            throw new AssertionError("overwrote existing archive");
        } catch (FileAlreadyExistsException expected) {
            check(Arrays.equals(Files.readAllBytes(archive), SAMPLE), "left existing archive alone");
        }
        Files.delete(archive);

        expectFailure(GitHubProjectSource.Reason.TOO_LARGE, archive, 7,
            redirect(), new Response(ARCHIVE, 200, null).length(8));
        expectFailure(GitHubProjectSource.Reason.TOO_LARGE, archive, 7,
            redirect(), new Response(ARCHIVE, 200, SAMPLE));
        expectFailure(GitHubProjectSource.Reason.UNEXPECTED_RESPONSE, archive, 50,
            redirect(), new Response(ARCHIVE, 200, SAMPLE).length(SAMPLE.length + 1));
        expectFailure(GitHubProjectSource.Reason.UNEXPECTED_RESPONSE, archive, 50,
            redirect(), new Response(ARCHIVE, 200, "not zip".getBytes()));
        expectFailure(GitHubProjectSource.Reason.NOT_PUBLIC_OR_EMPTY, archive, 50,
            new Response(ENTRY, 404, null));
        expectFailure(GitHubProjectSource.Reason.RATE_LIMITED, archive, 50,
            new Response(ENTRY, 403, null).header("X-RateLimit-Remaining", "0"));
    }

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "parse": parse(); break;
            case "redirects": redirects(); break;
            case "download": downloadChecks(Path.of(args[1])); break;
            default: throw new AssertionError("unknown test case");
        }
    }
}
"""


@unittest.skipUnless(shutil.which("java"), "Java runtime unavailable")
class GitHubProjectSourceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.staging = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.staging.cleanup)
        cls.path = Path(cls.staging.name)
        probe = cls.path / "GitHubProjectSourceProbe.java"
        probe.write_text(PROBE, encoding="utf-8")
        result = subprocess.run(
            ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-encoding", "UTF-8",
             "-d", str(cls.path), str(SOURCE), str(probe)],
            capture_output=True, text=True, timeout=35,
        )
        if result.returncode:
            raise AssertionError(result.stderr)

    def check_case(self, name):
        result = subprocess.run(
            ["java", "-cp", str(self.path), f"{PACKAGE}.GitHubProjectSourceProbe", name, str(self.path)],
            capture_output=True, text=True, timeout=15,
        )
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_public_repo_input_validation(self):
        self.check_case("parse")

    def test_only_documented_https_redirects_and_loop_limit(self):
        self.check_case("redirects")

    def test_download_bounds_cleanup_and_no_overwrite(self):
        self.check_case("download")


if __name__ == "__main__":
    unittest.main()
