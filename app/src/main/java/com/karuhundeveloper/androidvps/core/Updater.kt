package com.karuhundeveloper.androidvps.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
    val apk: ReleaseAsset? get() = assets.singleOrNull { asset ->
        SIGNED_UPDATE_ASSET.matches(asset.name) &&
            asset.url == "$FORK_RELEASES/download/$tag/${asset.name}" &&
            asset.size > 0 && asset.digest?.let(UPDATE_DIGEST::matches) == true
    }
    val apkVersionCode: Long? get() =
        apk?.name?.let { SIGNED_UPDATE_ASSET.matchEntire(it)?.groupValues?.get(1)?.toLongOrNull() }
}

private const val FORK_RELEASES = "https://github.com/cp-1/android-vps/releases"
private val SIGNED_UPDATE_ASSET = Regex("androidvps-update-([1-9][0-9]{0,9})[.]apk")
private val UPDATE_DIGEST = Regex("sha256:([a-fA-F0-9]{64})")
private val RELEASE_TAG = Regex("v[0-9]+[.][0-9]+[.][0-9]+")

/**
 * GitHub release checks, changelog fetch, APK download, and the system installer hand-off.
 *
 * Only application updates from the fork are accepted. Android's installer remains the
 * final verifier; preflight avoids offering a mismatched APK as an in-place update.
 */
class Updater(private val ctx: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val prefs = ctx.getSharedPreferences("avps_settings", Context.MODE_PRIVATE)

    val currentVersion: String get() = BuildConfig.VERSION_NAME
    val updatesEnabled: Boolean get() = !BuildConfig.DEBUG
    val releasesPage: String get() = FORK_RELEASES

    fun latestStable(releases: List<AppRelease>): AppRelease? = releases
        .filter { !it.prerelease && RELEASE_TAG.matches(it.tag) && it.apkVersionCode != null }
        .maxByOrNull { it.apkVersionCode ?: 0L }

    fun isNewer(release: AppRelease): Boolean =
        (release.apkVersionCode ?: 0L) > BuildConfig.VERSION_CODE.toLong()


    suspend fun releases(limit: Int = 20): List<AppRelease> = withContext(Dispatchers.IO) {
        if (!updatesEnabled) return@withContext emptyList()
        val body = get(
            "$API/releases?per_page=$limit",
            "application/vnd.github+json",
        )
        prefs.edit().putString("fork_release_cache_v1", body).apply()
        parseReleases(body)
    }

    /** Parsed releases from the last successful check, for offline viewing. */
    fun cachedReleases(): List<AppRelease> =
        if (updatesEnabled) runCatching { parseReleases(prefs.getString("fork_release_cache_v1", "").orEmpty()) }
            .getOrDefault(emptyList()) else emptyList()

    suspend fun changelog(): String = withContext(Dispatchers.IO) {
        runCatching {
            get("$RAW_CHANGELOG", "text/plain")
                .also { prefs.edit().putString("fork_changelog_cache_v1", it).apply() }
        }.getOrElse {
            prefs.getString("fork_changelog_cache_v1", "").orEmpty().ifBlank { bundledChangelog() }
        }
    }

    fun cachedChangelog(): String =
        prefs.getString("fork_changelog_cache_v1", "").orEmpty().ifBlank { bundledChangelog() }

    suspend fun download(release: AppRelease, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            check(updatesEnabled) { "Preview APKs do not use the stable update channel." }
            check(!release.prerelease && RELEASE_TAG.matches(release.tag) && isNewer(release)) {
                "This release is not a newer stable update."
            }
            val asset = release.apk ?: error("This release has no verified APK asset.")
            val expected = asset.digest
                ?.let { UPDATE_DIGEST.matchEntire(it) }
                ?.groupValues?.get(1)
                ?: error("This APK has no valid SHA-256 digest. Download it from the official release page.")
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, asset.name)
            require(target.parentFile == dir && asset.name == target.name) { "Invalid APK filename." }
            val temp = File.createTempFile("apk-", ".apk", dir)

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
                verifyUpdate(temp, release)
                // Same filesystem: publish only the verified APK, with no partial-copy fallback.
                if (!temp.renameTo(target)) error("Could not save the verified APK.")
            } finally {
                temp.delete()
            }
            onProgress(1f)
            target
        }

    @Suppress("DEPRECATION")
    private fun verifyUpdate(apk: File, release: AppRelease) {
        val manager = ctx.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = manager.getPackageInfo(ctx.packageName, flags)
        val candidate = manager.getPackageArchiveInfo(apk.path, flags)
            ?: error("Android could not read or verify the downloaded APK.")
        check(candidate.packageName == installed.packageName) {
            "Wrong app package. Your existing installation was not changed."
        }
        check(candidate.longVersionCode > installed.longVersionCode &&
            candidate.longVersionCode == release.apkVersionCode &&
            candidate.versionName == release.version) {
            "The APK version does not match this newer release."
        }
        val currentSigners = installed.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        val updateSigners = candidate.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        check(currentSigners.isNotEmpty() && updateSigners == currentSigners) {
            "The update uses a different signing key. Keep AndroidVPS installed; back up Debian before any migration."
        }
    }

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
        private const val API = "https://api.github.com/repos/cp-1/android-vps"
        private const val RAW_CHANGELOG =
            "https://raw.githubusercontent.com/cp-1/android-vps/integrate/upstream-v0.8.0/log.md"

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
