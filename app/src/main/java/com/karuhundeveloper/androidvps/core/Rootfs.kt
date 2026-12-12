package com.karuhundeveloper.androidvps.core

import android.content.Context
import android.net.ConnectivityManager
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.tukaani.xz.XZInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Debian bookworm arm64 root filesystem. Downloaded once, unpacked into app storage and
 * configured for proot (DNS, apt, shell).
 */
class Rootfs(private val ctx: Context, private val paths: Paths) {

    sealed interface Phase {
        data object Absent : Phase
        data class Downloading(val bytes: Long, val total: Long) : Phase
        data class Paused(val bytes: Long, val total: Long) : Phase
        data object Verifying : Phase
        data class Extracting(val entries: Int) : Phase
        data object Ready : Phase
        data class Failed(val message: String) : Phase
    }

    val installed: Boolean get() = File(paths.rootfs, ".avps-ready").exists()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    // Version-specific filename: metadata or bytes from an older installer cannot be resumed.
    private val archive = File(paths.files, "debian-arm64-$ARCHIVE_BLOB.part")
    private val downloadLock = Any()
    private var activeCall: Call? = null
    private var canPause = false
    private var pauseRequested = false

    fun initialPhase(): Phase = when {
        installed -> Phase.Ready
        cachedBytes() > 0 -> Phase.Paused(cachedBytes(), ARCHIVE_BYTES)
        else -> Phase.Absent
    }

    fun pauseDownload(): Boolean = synchronized(downloadLock) {
        if (!canPause || pauseRequested) return@synchronized false
        pauseRequested = true
        activeCall?.cancel()
        true
    }

    suspend fun install(report: (Phase) -> Unit): Boolean = withContext(Dispatchers.IO) {
        if (installed) {
            report(Phase.Ready)
            return@withContext true
        }
        synchronized(downloadLock) {
            canPause = true
            pauseRequested = false
        }
        try {
            requireEmptyDestination()
            requireSpace()
            // A corrupt or oversized staging file is never reused.
            if (archive.length() > ARCHIVE_BYTES) discardArchive()
            download(report)
            unpack(archive, report)
            archive.delete()
            report(Phase.Ready)
            true
        } catch (_: DownloadPaused) {
            report(Phase.Paused(cachedBytes(), ARCHIVE_BYTES))
            false
        } finally {
            synchronized(downloadLock) {
                activeCall = null
                canPause = false
                pauseRequested = false
            }
        }
    }

    fun clearDownload() {
        archive.delete()
        File(paths.tmp, "debian-arm64.tar.xz").delete() // remove the legacy cache, too
    }

    private fun cachedBytes(): Long = archive.length().takeIf { it in 0..ARCHIVE_BYTES } ?: 0

    private fun discardArchive() {
        if (archive.exists() && !archive.delete()) throw IOException("Cannot reset Debian download staging file")
    }

    private fun requireEmptyDestination() {
        if (Files.exists(paths.rootfs.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            throw IOException("A Debian folder already exists. It was not replaced. Back up its contents before recovery.")
        }
    }

    private fun requireSpace() {
        val free = StatFs(paths.files.path).availableBytes
        if (free + cachedBytes() < MIN_FREE) {
            throw IOException("Not enough storage: ${free / 1024 / 1024} MB free, about 900 MB needed")
        }
    }

    private class DownloadPaused : IOException()
    private class RestartTransfer(message: String) : IOException(message)

    private fun checkPause() = synchronized(downloadLock) {
        if (pauseRequested) throw DownloadPaused()
    }

    private fun requestCall(request: Request): Call = synchronized(downloadLock) {
        checkPause()
        client.newCall(request).also { activeCall = it }
    }

    private fun reportVerification(report: (Phase) -> Unit) {
        synchronized(downloadLock) {
            checkPause()
            canPause = false
        }
        report(Phase.Verifying)
    }

    private fun download(report: (Phase) -> Unit) {
        var lastError: IOException? = null
        for (url in URLS) {
            synchronized(downloadLock) { canPause = true }
            repeat(2) {
                try {
                    if (cachedBytes() < ARCHIVE_BYTES) transfer(url, report)
                    reportVerification(report)
                    if (!verifiedArchive()) throw RestartTransfer("Debian archive did not match the pinned Git blob")
                    return
                } catch (e: DownloadPaused) {
                    throw e
                } catch (e: RestartTransfer) {
                    checkPause()
                    lastError = e
                    discardArchive()
                    synchronized(downloadLock) { canPause = true }
                } catch (e: IOException) {
                    // A canceled socket is a pause, not a mirror failure.
                    checkPause()
                    lastError = e
                    // Keep a good prefix after transient network errors. The next attempt
                    // may use Range; the full immutable asset is still verified at the end.
                }
            }
        }
        throw IOException("Download failed: ${lastError?.message ?: "no mirror reachable"}")
    }

    private fun transfer(url: String, report: (Phase) -> Unit) {
        val offset = cachedBytes()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "AndroidVPS/0.8")
            .header("Accept-Encoding", "identity")
            .apply { if (offset > 0) header("Range", "bytes=$offset-") }
            .build()
        report(Phase.Downloading(offset, ARCHIVE_BYTES))
        val call = requestCall(request)
        try {
            call.execute().use { response ->
                val body = response.body ?: throw IOException("Empty response")
                val encoding = response.header("Content-Encoding")
                if (encoding != null && !encoding.equals("identity", ignoreCase = true)) {
                    throw RestartTransfer("Debian download used unexpected content encoding")
                }
                val start = when (response.code) {
                    200 -> 0L // Mirror ignored Range: replace the prefix, never append.
                    206 -> {
                        val expected = "bytes $offset-${ARCHIVE_BYTES - 1}/$ARCHIVE_BYTES"
                        if (offset == 0L || response.header("Content-Range") != expected) {
                            throw RestartTransfer("Mirror returned an invalid Debian byte range")
                        }
                        offset
                    }
                    416 -> throw RestartTransfer("Mirror refused the saved Debian byte range")
                    else -> throw IOException("HTTP ${response.code}")
                }
                val length = body.contentLength()
                if (length >= 0 && length != ARCHIVE_BYTES - start) {
                    throw RestartTransfer("Mirror returned an unexpected Debian archive length")
                }
                checkPause()
                if (start == 0L && offset > 0L) report(Phase.Downloading(0, ARCHIVE_BYTES))
                body.byteStream().use { input ->
                    FileOutputStream(archive, start > 0L).use { out ->
                        val buffer = ByteArray(256 * 1024)
                        var done = start
                        var lastReport = done
                        while (true) {
                            checkPause()
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (n.toLong() > ARCHIVE_BYTES - done) {
                                throw RestartTransfer("Mirror sent excess Debian archive data")
                            }
                            out.write(buffer, 0, n)
                            done += n
                            if (done - lastReport > 1_500_000) {
                                lastReport = done
                                report(Phase.Downloading(done, ARCHIVE_BYTES))
                            }
                        }
                        if (done != ARCHIVE_BYTES) throw IOException("Incomplete Debian archive ($done of $ARCHIVE_BYTES bytes)")
                        report(Phase.Downloading(done, ARCHIVE_BYTES))
                    }
                }
            }
        } finally {
            synchronized(downloadLock) {
                if (activeCall === call) activeCall = null
            }
        }
    }

    private fun verifiedArchive(): Boolean {
        if (archive.length() != ARCHIVE_BYTES) return false
        val digest = MessageDigest.getInstance("SHA-1")
        // Git's blob ID is SHA-1 of the typed length header plus all raw file bytes.
        digest.update("blob $ARCHIVE_BYTES\u0000".toByteArray(Charsets.US_ASCII))
        archive.inputStream().buffered().use { input ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return hex == ARCHIVE_BLOB
    }

    private fun unpack(archive: File, report: (Phase) -> Unit) {
        report(Phase.Extracting(0))
        val partial = File(paths.files, "debian.partial")
        removeTree(partial)
        partial.mkdirs()
        try {
            XZInputStream(BufferedInputStream(archive.inputStream(), 1 shl 20)).use { xz ->
                Tar(partial) { n -> report(Phase.Extracting(n)) }.extract(xz)
            }
            configure(partial)
            File(partial, ".avps-ready").writeText("debian-bookworm\n")
            requireEmptyDestination()
            // Never replace an existing rootfs. Only Remove Debian is allowed to delete it.
            Files.move(partial.toPath(), paths.rootfs.toPath())
        } catch (e: Exception) {
            removeTree(partial)
            throw e
        }
    }

    /** Per-boot config that depends on the phone's network. */
    fun refresh() {
        if (!installed) return
        val resolver = File(paths.rootfs, "etc/resolv.conf")
        runCatching {
            if (Files.isRegularFile(resolver.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                resolver.bufferedReader().use { it.readLine() } == MANAGED_DNS) {
                writeResolver(resolver)
            }
        }
    }

    private fun writeResolver(file: File) {
        file.writeText(MANAGED_DNS + "\n" + dnsServers().joinToString("") { dns -> "nameserver $dns\n" })
    }

    private fun configure(root: File) {
        for (dir in listOf("dev", "proc", "sys", "tmp", "run", "root", "var/log", "var/www/html", "etc/apt/apt.conf.d", "etc/profile.d")) {
            File(root, dir).mkdirs()
        }
        File(root, "etc/resolv.conf").let {
            it.delete()
            writeResolver(it)
        }
        File(root, "etc/hosts").let {
            it.delete()
            it.writeText("127.0.0.1 localhost\n::1 localhost\n127.0.1.1 androidvps\n")
        }
        File(root, "etc/apt/apt.conf.d/99androidvps").writeText(
            """
            |Acquire::http::Pipeline-Depth "0";
            |Acquire::Retries "3";
            |APT::Install-Recommends "false";
            |APT::Install-Suggests "false";
            |Dpkg::Use-Pty "0";
            |""".trimMargin()
        )
        File(root, "etc/profile.d/avps.sh").writeText(
            """
            |export PS1='\[\e[38;5;215m\]\u@vps\[\e[0m\]:\[\e[38;5;245m\]\w\[\e[0m\]\$ '
            |export EDITOR=nano
            |export PAGER=less
            |alias ll='ls -alF'
            |alias la='ls -A'
            |cd /root 2>/dev/null || true
            |""".trimMargin()
        )
        val bashrc = File(root, "root/.bashrc")
        val line = "[ -f /etc/profile.d/avps.sh ] && . /etc/profile.d/avps.sh\n"
        if (!bashrc.exists() || !bashrc.readText().contains("avps.sh")) {
            bashrc.appendText(line)
        }
        val profile = File(root, "root/.profile")
        if (!profile.exists() || !profile.readText().contains("avps.sh")) {
            profile.appendText("[ -f /etc/profile.d/avps.sh ] && . /etc/profile.d/avps.sh\n")
        }
    }

    private fun dnsServers(): List<String> {
        val found = runCatching {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val link = cm.activeNetwork?.let { cm.getLinkProperties(it) }
            link?.dnsServers.orEmpty().mapNotNull { it.hostAddress?.substringBefore('%') }
        }.getOrDefault(emptyList())
        return found.ifEmpty { listOf("1.1.1.1", "8.8.8.8") }
    }

    /** rm(1) rather than File.deleteRecursively(), which would follow the rootfs's absolute symlinks. */
    private fun removeTree(dir: File) {
        if (!dir.exists()) return
        try {
            ProcessBuilder("/system/bin/rm", "-rf", "--", dir.path).start().waitFor()
        } catch (_: Exception) {
            dir.deleteRecursively()
        }
    }

    companion object {
        private const val MANAGED_DNS = "# Managed by AndroidVPS"
        private const val MIN_FREE = 900L * 1024 * 1024

        // Immutable AnLinux Debian 12 arm64 snapshot and its Git tree metadata.
        private const val SOURCE_COMMIT = "4d6d1b61da3ab4da3140514c74c42d86a265698e"
        private const val ARCHIVE_BLOB = "9c6db5fa873597dfe92b8e8a6814292d45df9509"
        private const val ARCHIVE_BYTES = 77_966_184L
        private const val ASSET = "Rootfs/Debian/arm64/debian-rootfs-arm64.tar.xz"
        private val URLS = listOf(
            "https://raw.githubusercontent.com/EXALAB/Anlinux-Resources/$SOURCE_COMMIT/$ASSET",
            "https://github.com/EXALAB/Anlinux-Resources/raw/$SOURCE_COMMIT/$ASSET",
        )
    }
}
