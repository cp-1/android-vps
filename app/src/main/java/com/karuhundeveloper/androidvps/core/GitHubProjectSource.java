package com.karuhundeveloper.androidvps.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Downloads a public GitHub default-branch source snapshot. Never opens Git, SSH, or a shell. */
public final class GitHubProjectSource {
    public static final long MAX_ARCHIVE_BYTES = 64L * 1024 * 1024;
    private static final int MAX_REDIRECTS = 3;
    private static final long TIMEOUT_NANOS = 90_000_000_000L;
    private static final int IO_TIMEOUT_MS = 10_000;
    private static final String API_HOST = "api.github.com";
    private static final String DOWNLOAD_HOST = "codeload.github.com";
    private static final String OWNER = "[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?";
    private static final String REPOSITORY = "[A-Za-z0-9_.-]{1,100}";
    private static final Pattern PUBLIC_REPO = Pattern.compile(
        "^(?:https://github\\.com/)?(" + OWNER + ")/(" + REPOSITORY + ")/?$",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern REDIRECT_API = Pattern.compile(
        "^/(?:repos/" + OWNER + "/" + REPOSITORY + "|repositories/[0-9]+)/zipball/?$"
    );
    private static final Pattern REDIRECT_ARCHIVE = Pattern.compile(
        "^/" + OWNER + "/" + REPOSITORY + "/(?:legacy\\.zip|zip)/.+$"
    );

    public enum Reason {
        NOT_PUBLIC_OR_EMPTY, RATE_LIMITED, TOO_LARGE, TIMEOUT, UNEXPECTED_RESPONSE
    }

    public static final class DownloadException extends IOException {
        private final Reason reason;

        private DownloadException(Reason reason, String message) {
            super(message);
            this.reason = reason;
        }

        public Reason getReason() { return reason; }
    }

    public static final class Source {
        private final String owner;
        private final String repository;

        private Source(String owner, String repository) {
            this.owner = owner;
            this.repository = repository;
        }

        public String getOwner() { return owner; }
        public String getRepository() { return repository; }
        public String getCanonicalUrl() { return "https://github.com/" + owner + "/" + repository; }

        URI archiveRequest() {
            return URI.create("https://" + API_HOST + "/repos/" + owner + "/" + repository + "/zipball");
        }
    }

    @FunctionalInterface
    interface ConnectionFactory {
        HttpURLConnection open(URI uri) throws IOException;
    }

    private GitHubProjectSource() {}

    /** Returns null for non-GitHub, private-style, malformed, or branch/file URLs. */
    public static Source parse(String input) {
        if (input == null) return null;
        Matcher match = PUBLIC_REPO.matcher(input.trim());
        if (!match.matches()) return null;
        String repository = match.group(2);
        if (repository.toLowerCase(Locale.ROOT).endsWith(".git")) {
            repository = repository.substring(0, repository.length() - 4);
        }
        if (repository.isEmpty() || repository.equals(".") || repository.equals("..")) return null;
        return new Source(match.group(1), repository);
    }

    /**
     * Writes a new archive into app-private staging. The caller provides a path that does not exist,
     * deletes the file after import, and validates/expands the ZIP before placing the project.
     */
    public static void download(Source source, Path targetArchive) throws IOException {
        download(source, targetArchive,
            uri -> (HttpURLConnection) uri.toURL().openConnection(), MAX_ARCHIVE_BYTES);
    }

    static void download(Source source, Path targetArchive, ConnectionFactory factory, long maxBytes)
        throws IOException {
        URI current = source.archiveRequest();
        long deadline = System.nanoTime() + TIMEOUT_NANOS;
        boolean created = false;
        boolean completed = false;
        try {
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                int timeout = timeoutMillis(deadline);
                HttpURLConnection connection = factory.open(current);
                try {
                    connection.setInstanceFollowRedirects(false);
                    connection.setUseCaches(false);
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(timeout);
                    connection.setReadTimeout(timeout);
                    connection.setRequestProperty("User-Agent", "AndroidVPS-ProjectImport");
                    connection.setRequestProperty("Accept-Encoding", "identity");
                    connection.setRequestProperty("Accept", API_HOST.equals(current.getHost())
                        ? "application/vnd.github+json" : "application/zip");

                    int code = connection.getResponseCode();
                    if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                        if (hop == MAX_REDIRECTS) {
                            throw failure(Reason.UNEXPECTED_RESPONSE, "Too many GitHub archive redirects");
                        }
                        current = redirect(current, connection.getHeaderField("Location"));
                        continue;
                    }
                    if (code == 429 || (code == 403 && ("0".equals(connection.getHeaderField("X-RateLimit-Remaining"))
                        || connection.getHeaderField("Retry-After") != null))) {
                        throw failure(Reason.RATE_LIMITED, "GitHub is temporarily rate limiting public downloads");
                    }
                    if (code == 401 || code == 404 || code == 409 || code == 410) {
                        throw failure(Reason.NOT_PUBLIC_OR_EMPTY, "Repository is unavailable, private, or empty");
                    }
                    if (code != 200 || !DOWNLOAD_HOST.equals(current.getHost())) {
                        throw failure(Reason.UNEXPECTED_RESPONSE, "Unexpected GitHub archive response (HTTP " + code + ")");
                    }
                    long declared = connection.getContentLengthLong();
                    if (declared > maxBytes) {
                        throw failure(Reason.TOO_LARGE, "GitHub archive exceeds the compressed size limit");
                    }
                    String encoding = connection.getContentEncoding();
                    if (encoding != null && !encoding.equalsIgnoreCase("identity")) {
                        throw failure(Reason.UNEXPECTED_RESPONSE, "Unexpected HTTP encoding for GitHub archive");
                    }
                    try (InputStream input = connection.getInputStream()) {
                        byte[] signature = new byte[4];
                        int head = 0;
                        while (head < signature.length) {
                            timeoutMillis(deadline);
                            int read = input.read(signature, head, signature.length - head);
                            if (read < 0) break;
                            head += read;
                        }
                        if (head != 4 || signature[0] != 'P' || signature[1] != 'K'
                            || signature[2] != 3 || signature[3] != 4) {
                            throw failure(Reason.UNEXPECTED_RESPONSE, "GitHub did not return a source ZIP");
                        }
                        if (maxBytes < signature.length) {
                            throw failure(Reason.TOO_LARGE, "GitHub archive exceeds the compressed size limit");
                        }
                        try (OutputStream output = Files.newOutputStream(targetArchive,
                            StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                            created = true;
                            output.write(signature);
                            long size = signature.length;
                            byte[] buffer = new byte[32 * 1024];
                            while (true) {
                                timeoutMillis(deadline);
                                int count = input.read(buffer);
                                if (count < 0) break;
                                if (count > maxBytes - size) {
                                    throw failure(Reason.TOO_LARGE, "GitHub archive exceeds the compressed size limit");
                                }
                                output.write(buffer, 0, count);
                                size += count;
                            }
                            if (declared >= 0 && size != declared) {
                                throw failure(Reason.UNEXPECTED_RESPONSE, "GitHub archive transfer was incomplete");
                            }
                        }
                    }
                    completed = true;
                    return;
                } finally {
                    connection.disconnect();
                }
            }
        } catch (SocketTimeoutException e) {
            throw failure(Reason.TIMEOUT, "GitHub archive download timed out");
        } finally {
            if (created && !completed) {
                try { Files.deleteIfExists(targetArchive); }
                catch (IOException ignored) { /* Caller also cleans the private staging directory. */ }
            }
        }
        throw failure(Reason.UNEXPECTED_RESPONSE, "No GitHub archive was downloaded");
    }

    static URI redirect(URI current, String location) throws IOException {
        if (location == null || location.length() > 2048) {
            throw failure(Reason.UNEXPECTED_RESPONSE, "Missing or invalid GitHub archive redirect");
        }
        try {
            URI next = current.resolve(location);
            String host = next.getHost();
            boolean allowedApi = API_HOST.equals(current.getHost()) && API_HOST.equals(host)
                && REDIRECT_API.matcher(next.getRawPath()).matches();
            boolean allowedDownload = DOWNLOAD_HOST.equals(host)
                && REDIRECT_ARCHIVE.matcher(next.getRawPath()).matches();
            if (!"https".equals(next.getScheme()) || next.getRawUserInfo() != null
                || next.getPort() != -1 || next.getRawQuery() != null || next.getRawFragment() != null
                || !(allowedApi || allowedDownload)) {
                throw failure(Reason.UNEXPECTED_RESPONSE, "GitHub redirected to an unexpected archive URL");
            }
            return next;
        } catch (IllegalArgumentException e) {
            throw failure(Reason.UNEXPECTED_RESPONSE, "Malformed GitHub archive redirect");
        }
    }

    private static int timeoutMillis(long deadline) throws IOException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedIOException("GitHub archive download was interrupted");
        }
        long remaining = deadline - System.nanoTime();
        if (remaining <= 0) throw failure(Reason.TIMEOUT, "GitHub archive download timed out");
        return (int) Math.max(1, Math.min(IO_TIMEOUT_MS, remaining / 1_000_000));
    }

    private static DownloadException failure(Reason reason, String message) {
        return new DownloadException(reason, message);
    }
}
