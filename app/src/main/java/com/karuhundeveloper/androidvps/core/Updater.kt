package com.karuhundeveloper.androidvps.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.karuhundeveloper.androidvps.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseAsset(
    val name: String,
    val url: String,
    val size: Long,
    val digest: String?,
)

data class AppRelease(
    val tag: String,
    val name: String,
    val notes: String,
    val publishedAt: String,
    val prerelease: Boolean,
    val assets: List<ReleaseAsset>,
) {
    val version: String get() = tag.removePrefix("v")
    val apk: ReleaseAsset? get() = assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
}

/**
 * GitHub release checks, changelog fetch, APK download, and the system installer hand-off.
 *
 * Release APKs must be signed with the same key as the installed app. The release workflow
 * does that when the keystore secrets are configured; otherwise it publishes a debug build
 * that only upgrades other builds from the same workflow run.
 */
class Updater(private val ctx: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val prefs = ctx.getSharedPreferences("avps_settings", Context.MODE_PRIVATE)

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    suspend fun releases(limit: Int = 10): List<AppRelease> = withContext(Dispatchers.IO) {
        val body = get(
            "$API/releases?per_page=$limit",
            "application/vnd.github+json",
        )
        prefs.edit().putString("release_cache", body).apply()
        parseReleases(body)
    }

    /** Parsed releases from the last successful check, for offline viewing. */
    fun cachedReleases(): List<AppRelease> =
        runCatching { parseReleases(prefs.getString("release_cache", "").orEmpty()) }
            .getOrDefault(emptyList())

    suspend fun changelog(): String = withContext(Dispatchers.IO) {
        runCatching {
            get("$RAW_CHANGELOG", "text/plain")
                .also { prefs.edit().putString("changelog_cache", it).apply() }
        }.getOrElse {
            prefs.getString("changelog_cache", "").orEmpty().ifBlank { bundledChangelog() }
        }
    }

    fun cachedChangelog(): String =
        prefs.getString("changelog_cache", "").orEmpty().ifBlank { bundledChangelog() }

    suspend fun download(release: AppRelease, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val asset = release.apk ?: error("This release has no APK asset.")
            val expected = asset.digest
                ?.let { SHA256_DIGEST.matchEntire(it) }
                ?.groupValues?.get(1)
                ?: error("This APK has no valid SHA-256 digest. Download it from the official release page.")
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, asset.name)
            require(target.parentFile == dir && asset.name == target.name) { "Invalid APK filename." }
            val temp = File.createTempFile("apk-", ".part", dir)

            try {
                val request = Request.Builder()
                    .url(asset.url)
                    .header("Accept", "application/octet-stream")
                    .header("User-Agent", userAgent())
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("Download failed: HTTP ${response.code}")
                    val body = response.body ?: error("Download failed: empty response")
                    val total = body.contentLength().takeIf { it > 0 } ?: asset.size
                    var read = 0L
                    body.byteStream().use { input ->
                        temp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                                read += count
                                if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                }

                val bytes = temp.length()
                if (bytes == 0L || (asset.size > 0 && bytes != asset.size)) {
                    error("Download incomplete ($bytes of ${asset.size} bytes).")
                }
                if (!sha256(temp).equals(expected, ignoreCase = true)) {
                    error("Checksum mismatch. Try again.")
                }
                // Same filesystem: publish only the verified APK, with no partial-copy fallback.
                if (!temp.renameTo(target)) error("Could not save the verified APK.")
            } finally {
                temp.delete()
            }
            onProgress(1f)
            target
        }

    fun isNewer(tag: String): Boolean = compareVersions(tag, currentVersion) > 0

    fun canInstallPackages(): Boolean = ctx.packageManager.canRequestPackageInstalls()

    fun requestInstallPermission() {
        runCatching {
            ctx.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${ctx.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    fun install(apk: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    private fun get(url: String, accept: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("User-Agent", userAgent())
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} from GitHub")
            return response.body?.string() ?: error("Empty response from GitHub")
        }
    }

    private fun userAgent(): String =
        "AndroidVPS/${currentVersion} (${ctx.packageName}; Android)"

    private fun bundledChangelog(): String = runCatching {
        ctx.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() }
    }.getOrDefault("Changelog is not bundled in this build.")

    companion object {
        private val SHA256_DIGEST = Regex("sha256:([a-fA-F0-9]{64})")
        private const val API = "https://api.github.com/repos/bayurifkialghifari/android-vps"
        private const val RAW_CHANGELOG =
            "https://raw.githubusercontent.com/bayurifkialghifari/android-vps/main/CHANGELOG.md"

        fun parseReleases(json: String): List<AppRelease> {
            if (json.isBlank()) return emptyList()
            val array = JSONArray(json)
            return buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    if (item.optBoolean("draft")) continue
                    val assets = mutableListOf<ReleaseAsset>()
                    val assetArray = item.optJSONArray("assets") ?: JSONArray()
                    for (assetIndex in 0 until assetArray.length()) {
                        val asset = assetArray.optJSONObject(assetIndex) ?: continue
                        assets += ReleaseAsset(
                            name = asset.optString("name"),
                            url = asset.optString("browser_download_url"),
                            size = asset.optLong("size"),
                            digest = asset.optString("digest").takeIf { it.isNotBlank() },
                        )
                    }
                    add(
                        AppRelease(
                            tag = item.optString("tag_name"),
                            name = item.optString("name").ifBlank { item.optString("tag_name") },
                            notes = item.optString("body").trim(),
                            publishedAt = item.optString("published_at"),
                            prerelease = item.optBoolean("prerelease"),
                            assets = assets,
                        ),
                    )
                }
            }
        }

        /** Returns a positive number when [candidate] is newer than [current]. */
        fun compareVersions(candidate: String, current: String): Int {
            fun parts(value: String) = value
                .removePrefix("v")
                .substringBefore('-')
                .substringBefore('+')
                .split('.')
                .map { it.toIntOrNull() ?: 0 }
            val left = parts(candidate)
            val right = parts(current)
            for (index in 0 until maxOf(left.size, right.size)) {
                val a = left.getOrElse(index) { 0 }
                val b = right.getOrElse(index) { 0 }
                if (a != b) return a.compareTo(b)
            }
            return 0
        }

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
