package code.xyrus.ytpluckerrebuild.core.engine

import android.content.Context
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.VideoMeta
import code.xyrus.ytpluckerrebuild.core.domain.model.isTikTokPhotoUrl
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Thin wrapper over youtubedl-android (yt-dlp + ffmpeg). This is the piece that "pipes the
 * stream to disk": it configures yt-dlp and lets it stream bytes straight to [destDir].
 * The app never holds the video file in the Java heap — yt-dlp owns the socket and the
 * file handle, so heap usage stays flat regardless of file size.
 *
 * The yt-dlp arguments below are a faithful port of the desktop app's
 * `src-tauri/src/download.rs::build_args`.
 */
class EngineManager {

    companion object {
        private const val PLUGIN_DIR_NAME = "yt-dlp-plugins"
        private const val VK_PLUGIN_ASSET = "vkfix.py"

        @Volatile
        private var pluginDir: String? = null

        /**
         * Writes the bundled yt-dlp extractor plugins into app storage and points every
         * request at them. Called once after the engine has been initialised; the files
         * are rewritten so an app update ships an updated plugin.
         */
        fun configurePlugins(context: Context) {
            val root = File(context.filesDir, PLUGIN_DIR_NAME)
            val target = File(root, "vkfix/yt_dlp_plugins/extractor/vkfix.py")
            target.parentFile?.mkdirs()
            context.assets.open(VK_PLUGIN_ASSET).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            pluginDir = root.absolutePath
        }
    }

    /**
     * Fetch metadata only (yt-dlp `-J` under the hood). Safe to call on any thread; hops to IO.
     * Pass [cookiesPath] for login-gated URLs — analyze must authenticate exactly like the
     * download does, otherwise private/age-gated content fails before it ever reaches yt-dlp.
     */
    suspend fun probe(url: String, cookiesPath: String? = null): VideoMeta = withContext(Dispatchers.IO) {
        val request = YoutubeDLRequest(url).apply {
            applyPluginDirs()
            if (cookiesPath != null) addOption("--cookies", cookiesPath)
        }
        val info = YoutubeDL.getInfo(request)
        val heights = info.formats
            ?.mapNotNull { it.height.takeIf { h -> h > 0 } }
            ?.distinct()
            ?.sorted()
            ?: emptyList()
        VideoMeta(
            title = info.title ?: url,
            thumbnailUrl = info.thumbnail,
            durationSeconds = info.duration.takeIf { it > 0 },
            uploader = info.uploader,
            // yt-dlp extractor, e.g. "Youtube", "Twitter" — surfaced so the UI can label
            // the source (YouTube / X). Extraction itself is native to yt-dlp for both.
            source = info.extractorKey?.takeIf { it.isNotBlank() } ?: info.extractor,
            availableHeights = heights,
            id = info.id?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Run a download to completion. Blocking (yt-dlp runs synchronously) — always called from
     * a background dispatcher inside the foreground service.
     *
     * @param jobId stable id used both to route progress and to cancel via [cancel].
     * @param onProgress invoked with (percent 0..100, etaSeconds, raw yt-dlp line).
     */
    suspend fun download(
        url: String,
        quality: Quality,
        destDir: String,
        jobId: String,
        cookiesPath: String? = null,
        archivePath: String? = null,
        namePrefix: String = "",
        tiktokWebFallback: Boolean = false,
        onProgress: (Float, Long, String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val request = YoutubeDLRequest(url).apply {
            applyPluginDirs()
            // Output template mirrors desktop: "Title [id].ext". [namePrefix] tags staging files
            // for jobs sharing ONE flat work directory so each job exports exactly its own.
            addOption("-o", "$destDir/$namePrefix%(title)s [%(id)s].%(ext)s")
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--newline")
            addOption("--no-config")
            // The app updates yt-dlp itself at startup; let the binary do no update checks
            // of its own, which also suppresses its "older than 90 days" stderr warning.
            addOption("--no-update")
            // Long titles with multibyte characters (emoji, Thai) can exceed the
            // filesystem's byte limit even after yt-dlp's own sanitising.
            addOption("--trim-filenames", "120")
            // Resume partial downloads after a pause; harmless on a fresh download.
            addOption("--continue")
            if (archivePath != null) {
                addOption("--download-archive", archivePath)
            }
            // Numeric options passed as strings for API stability across wrapper versions.
            addOption("--retries", "10")
            addOption("--extractor-retries", "3")
            addOption("--file-access-retries", "3")
            // Tolerate a short Wi-Fi gap before the socket gives up. The default is 20s, which a
            // one-second dropout trips comfortably inside.
            addOption("--socket-timeout", "30")
            // Back off exponentially between retries instead of burning all ten in a couple of
            // seconds while the interface is still down. This is what lets the engine ride out a
            // brief outage on its own; the app-level supervisor in DownloadService is what covers
            // outages longer than the sleep window.
            addOption("--retry-sleep", "http:exp=1:20")
            addOption("--retry-sleep", "extractor:exp=1:10")
            // Note: no --fragment-retries. It only governs DASH/HLS fragment fetches, not the
            // progressive HTTP transfers YouTube / X / TikTok mostly serve, so it would add
            // nothing here.
            // Bandwidth: parallel fragment fetch + generous socket/chunk sizing.
            addOption("--concurrent-fragments", "4")
            addOption("--buffer-size", "16K")
            addOption("--http-chunk-size", "10M")
            if (cookiesPath != null) {
                addOption("--cookies", cookiesPath)
            }
            // TikTok: force the mobile API extraction path.
            // Without app_info, yt-dlp's TikTok extractor skips the API and goes straight
            // to web extraction, which requires curl_cffi for browser impersonation
            // (unavailable on Android → 403 Forbidden). Passing app_info makes the
            // extractor try the API path first, which needs no impersonation.
            // For photo/slideshow posts, declare media_type so the extractor selects the
            // image pipeline rather than falling back to the generic extractor.
            // web_fallback is an opt-in toggle (Settings/Cookies) for regions where the
            // mobile API path is blocked.
            if (url.contains("tiktok.com", ignoreCase = true)) {
                addOption("--extractor-retries", "5")
                val fallback = if (tiktokWebFallback) ";web_fallback=true" else ""
                if (isTikTokPhotoUrl(url)) {
                    addOption("--extractor-args", "tiktok:app_info=musical_ly;media_type=image$fallback")
                } else {
                    addOption("--extractor-args", "tiktok:app_info=musical_ly$fallback")
                }
            }
            applyFormat(quality)
        }
        // ffmpeg (from the youtubedl-android ffmpeg module) is auto-discovered for merging.
        YoutubeDL.execute(request, jobId) { progress, etaInSeconds, line ->
            onProgress(progress, etaInSeconds, line)
        }
    }

    /** Kill the yt-dlp (+ffmpeg) process tree for a job. */
    fun cancel(jobId: String): Boolean = YoutubeDL.destroyProcessById(jobId)

    /**
     * Download a pre-resolved stream URL (e.g. from AllAnime/LuciferDonghua).
     * The caller resolves stream URLs fresh before each download (tokens expire).
     * Referer and headers are passed through so the CDN doesn't 403 the fetch.
     */
    suspend fun downloadStream(
        url: String,
        referer: String?,
        headers: Map<String, String>,
        quality: Quality,
        outName: String,
        destDir: String,
        jobId: String,
        namePrefix: String = "",
        onProgress: (Float, Long, String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val request = YoutubeDLRequest(url).apply {
            addOption("-o", "$destDir/$namePrefix${safeOutputName(outName)}.%(ext)s")
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--newline")
            addOption("--no-config")
            addOption("--no-update")
            addOption("--trim-filenames", "120")
            addOption("--continue")
            addOption("--retries", "10")
            addOption("--extractor-retries", "3")
            addOption("--file-access-retries", "3")
            addOption("--socket-timeout", "30")
            addOption("--retry-sleep", "http:exp=1:20")
            addOption("--concurrent-fragments", "4")
            addOption("--buffer-size", "16K")
            addOption("--http-chunk-size", "10M")
            if (referer != null) addOption("--referer", referer)
            headers.forEach { (k, v) -> addOption("--add-header", "$k: $v") }
            applyFormat(quality)
        }
        YoutubeDL.execute(request, jobId) { progress, etaInSeconds, line ->
            onProgress(progress, etaInSeconds, line)
        }
    }

    /**
     * Pull the latest yt-dlp binary (from yt-dlp's own GitHub releases) and persist it.
     * Fixes extraction breakage when the bundled binary has gone stale against site changes.
     * Best-effort — returns false if the update could not complete (e.g. offline).
     */
    suspend fun updateEngine(context: Context): Boolean = withContext(Dispatchers.IO) {
        runCatching { YoutubeDL.updateYoutubeDL(context) }.isSuccess
    }

    /** Load the extractor fixes bundled in assets, when [configurePlugins] staged them. */
    private fun YoutubeDLRequest.applyPluginDirs() {
        pluginDir?.let { addOption("--plugin-dirs", it) }
    }

    private fun YoutubeDLRequest.applyFormat(quality: Quality) {
        when (quality) {
            Quality.BEST -> {
                addOption("-f", "bv*+ba/b")
                addOption("--merge-output-format", "mp4")
            }
            Quality.P2160, Quality.P1440, Quality.P1080, Quality.P720, Quality.P480 -> {
                val h = quality.id
                // Trailing `/b` falls back to the best available stream when nothing sits at or
                // below the requested height (e.g. a short X clip whose only stream is above the
                // cap), so a download never hard-fails on limited-resolution sources.
                addOption("-f", "bv*[height<=$h]+ba/b[height<=$h]/b")
                addOption("--merge-output-format", "mp4")
            }
            Quality.IMAGE -> {
                addOption("-f", "bestimage/best")
                addOption("--merge-output-format", "jpg")
            }
            Quality.MP3 -> {
                addOption("-f", "ba/b")
                addOption("-x")
                addOption("--audio-format", "mp3")
                addOption("--audio-quality", "0")
            }
            Quality.M4A -> {
                addOption("-f", "ba[ext=m4a]/ba/b")
                addOption("-x")
                addOption("--audio-format", "m4a")
            }
        }
    }
}
