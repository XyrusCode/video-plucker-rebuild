package code.xyrus.ytpluckerrebuild.core.data.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import code.xyrus.ytpluckerrebuild.core.domain.AppRelease
import code.xyrus.ytpluckerrebuild.core.domain.UpdateDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
data class UpdateApkInfo(
    val version: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetName: String,
    val htmlUrl: String,
    val publishedAt: Long? = null,
)

sealed interface UpdateCheckResult {
    data class Available(val info: UpdateApkInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object Failed : UpdateCheckResult
}

class UpdateChecker(
    private val context: Context,
    private val okHttp: OkHttpClient = defaultClient(),
) : UpdateDownloader {
    @Volatile
    private var cachedLatest: UpdateApkInfo? = null

    fun cachedLatest(): UpdateApkInfo? = cachedLatest

    override suspend fun downloadLatest(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val info = cachedLatest ?: fetchLatestInfo() ?: error("No update available")
            cachedLatest = info
            startDownload(info)
            info.assetName
        }
    }

    suspend fun fetchReleases(): List<AppRelease> = withContext(Dispatchers.IO) {
        val info = fetchLatestInfo() ?: return@withContext emptyList()
        listOf(info.toAppRelease())
    }

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val info = fetchLatestInfo() ?: return@withContext UpdateCheckResult.Failed
            cachedLatest = info
            if (compareVersions(info.version, currentVersion) <= 0) {
                UpdateCheckResult.UpToDate
            } else {
                UpdateCheckResult.Available(info)
            }
        } catch (_: Exception) {
            UpdateCheckResult.Failed
        }
    }

    suspend fun latestRelease(): UpdateApkInfo? = withContext(Dispatchers.IO) {
        try {
            fetchLatestInfo().also { if (it != null) cachedLatest = it }
        } catch (_: Exception) {
            null
        }
    }

    fun startDownload(info: UpdateApkInfo): Long {
        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val target = downloadTarget(info.assetName)
        target.parentFile?.mkdirs()
        if (target.exists()) target.delete()
        val request = DownloadManager.Request(Uri.parse(info.downloadUrl))
            .setTitle("Video Plucker ${info.version}")
            .setDescription("Downloading update")
            .setMimeType(APK_MIME)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                "$DOWNLOAD_SUBDIR/${info.assetName}",
            )
        val id = downloadManager.enqueue(request)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_PENDING_DOWNLOAD_ID, id)
            .putString(KEY_PENDING_DOWNLOAD_NAME, info.assetName)
            .putString(KEY_PENDING_DOWNLOAD_VERSION, info.version)
            .apply()
        return id
    }

    fun downloadTarget(assetName: String): File {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            DOWNLOAD_SUBDIR,
        )
        return File(dir, assetName)
    }

    fun pendingDownloadId(): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_PENDING_DOWNLOAD_ID, -1L)

    fun pendingDownloadName(): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_DOWNLOAD_NAME, null)

    fun pendingDownloadVersion(): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PENDING_DOWNLOAD_VERSION, null)

    fun clearPendingDownload() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PENDING_DOWNLOAD_ID)
            .remove(KEY_PENDING_DOWNLOAD_NAME)
            .remove(KEY_PENDING_DOWNLOAD_VERSION)
            .apply()
    }

    fun installIntent(file: File): android.content.Intent = installIntentForFile(context, file)

    fun canInstallPackages(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun unknownSourcesSettingsIntent(): android.content.Intent =
        android.content.Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )

    private suspend fun fetchLatestInfo(): UpdateApkInfo? {
        val request = Request.Builder()
            .url(RELEASES_LATEST_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Video-Plucker-Rebuild")
            .build()
        val response = okHttp.newCall(request).execute()
        response.use { res ->
            if (!res.isSuccessful) return null
            val body = res.body?.string() ?: return null
            return parseLatestRelease(body, deviceAbis())
        }
    }

    private fun deviceAbis(): List<String> = Build.SUPPORTED_ABIS.toList()

    companion object {
        const val RELEASES_LATEST_URL =
            "https://api.github.com/repos/XyrusCode/video-plucker-rebuild/releases/latest"
        const val UPDATES_DIR_NAME = "updates"
        const val DOWNLOAD_SUBDIR = "VideoPluckerRebuild"
        const val PREFS_NAME = "update_checker"
        const val KEY_PENDING_DOWNLOAD_ID = "pending_download_id"
        const val KEY_PENDING_DOWNLOAD_NAME = "pending_download_name"
        const val KEY_PENDING_DOWNLOAD_VERSION = "pending_download_version"
        const val APK_MIME = "application/vnd.android.package-archive"
        private const val TAG = "UpdateChecker"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        fun installIntentForFile(context: Context, file: File): android.content.Intent {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            return android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        fun parseLatestRelease(json: String, deviceAbis: List<String>): UpdateApkInfo? {
            val obj = JSONObject(json)
            val tag = obj.optString("tag_name").trim()
            if (tag.isEmpty()) return null
            val version = tag.removePrefix("v").removePrefix("V")
            if (version.isEmpty()) return null
            val notes = obj.optString("body", "")
            val htmlUrl = obj.optString("html_url", RELEASES_LATEST_URL)
            val publishedAt = parseIso8601(obj.optString("published_at", ""))
            val assets = obj.optJSONArray("assets") ?: return null
            val match = selectApkAsset(assets, deviceAbis) ?: return null
            return UpdateApkInfo(
                version = version,
                releaseNotes = notes,
                downloadUrl = match.optString("browser_download_url"),
                assetName = match.optString("name"),
                htmlUrl = htmlUrl,
                publishedAt = publishedAt,
            )
        }

        internal fun selectApkAsset(assets: JSONArray, deviceAbis: List<String>): JSONObject? {
            val apkAssets = buildList {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) add(asset)
                }
            }
            if (apkAssets.isEmpty()) return null
            for (abi in deviceAbis) {
                val match = apkAssets.firstOrNull { asset ->
                    asset.optString("name").contains(abi, ignoreCase = true)
                }
                if (match != null) return match
            }
            val universal = apkAssets.firstOrNull { asset ->
                val name = asset.optString("name")
                name.contains("universal", ignoreCase = true)
            }
            if (universal != null) return universal
            return apkAssets.firstOrNull()
        }

        internal fun compareVersions(a: String, b: String): Int {
            val pa = parseSemver(a)
            val pb = parseSemver(b)
            for (i in 0 until maxOf(pa.size, pb.size)) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }

        private fun parseSemver(version: String): List<Int> =
            version.removePrefix("v").removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .split('.')
                .mapNotNull { it.toIntOrNull() }

        private fun parseIso8601(value: String): Long? {
            if (value.isBlank()) return null
            return try {
                java.time.Instant.parse(value).toEpochMilli()
            } catch (_: Exception) {
                null
            }
        }
    }
}

fun UpdateApkInfo.toAppRelease(): AppRelease = AppRelease(
    version = version,
    url = htmlUrl,
    notes = releaseNotes,
    publishedAt = publishedAt,
)
