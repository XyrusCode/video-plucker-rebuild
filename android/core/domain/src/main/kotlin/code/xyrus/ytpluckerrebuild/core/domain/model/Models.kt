package code.xyrus.ytpluckerrebuild.core.domain.model

import android.net.Uri
/**
 * Quality options — mirror the desktop yt-grab dropdown 1:1. Each maps to the exact
 * yt-dlp format selector used by the desktop `download.rs::build_args`.
 */
enum class Quality(val id: String, val label: String) {
    BEST("best", "Best available"),
    P2160("2160", "2160p (4K)"),
    P1440("1440", "1440p"),
    P1080("1080", "1080p"),
    P720("720", "720p"),
    P480("480", "480p"),
    IMAGE("image", "Image (photo/slideshow)"),
    MP3("mp3", "Audio only — MP3"),
    M4A("m4a", "Audio only — M4A"),
    ;

    val isAudio: Boolean get() = this == MP3 || this == M4A
    val isImage: Boolean get() = this == IMAGE

    companion object {
        /** Global default: 480p — higher defaults hard-fail on some TikTok/X sources. */
        val DEFAULT: Quality = P480

        fun fromId(id: String): Quality = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** Lightweight metadata returned by an "Analyze" probe (yt-dlp getInfo). */
data class VideoMeta(
    val title: String,
    val thumbnailUrl: String?,
    val durationSeconds: Int?,
    val uploader: String?,
    val source: String? = null,          // yt-dlp extractor key, e.g. "Youtube", "Twitter"
    val availableHeights: List<Int> = emptyList(),
    /** yt-dlp video id: the `[id]` token in the output name, used for the duplicate check. */
    val id: String? = null,
) {
    /** Human label for the source: a known platform's name, or the raw extractor name. */
    val prettySource: String?
        get() {
            val s = source?.takeIf { it.isNotBlank() } ?: return null
            return platformForExtractorKey(s)?.name ?: s
        }
}

/**
 * States for a single download job. [QUEUED], [PAUSED] and [WAITING_FOR_NETWORK] are non-terminal;
 * the rest are terminal.
 *
 * [PAUSED] and [WAITING_FOR_NETWORK] both keep the partial file + download archive on disk so a
 * later resume continues with yt-dlp's `--continue`. They differ only in intent: [PAUSED] is a
 * deliberate user action, [WAITING_FOR_NETWORK] is the runner holding a job whose transfer died
 * because the network went away, and it will resume by itself.
 */
enum class JobStatus { RUNNING, QUEUED, PAUSED, WAITING_FOR_NETWORK, COMPLETED, FAILED, CANCELLED }

/** True while the job is unfinished and its partial file is still on disk. */
val JobStatus.isRecoverable: Boolean
    get() = this == JobStatus.PAUSED || this == JobStatus.WAITING_FOR_NETWORK

/** A file this app has downloaded, as seen in MediaStore (backing the History tab). */
data class DownloadedFile(
    val uri: Uri,
    val name: String,
    val mime: String,
    val sizeBytes: Long,
    val dateAddedSec: Long,
) {
    val isVideo get() = mime.startsWith("video")
    val isAudio get() = mime.startsWith("audio")
    val isImage get() = mime.startsWith("image")
}

/**
 * A snapshot of a download's progress. Immutable so it is safe to publish through a
 * StateFlow and consume in Compose without triggering unstable recompositions.
 */
data class DownloadProgress(
    val jobId: String,
    val title: String,
    val percent: Float,          // 0..100
    val speedBytesPerSec: Float, // bytes/s, -1 when unknown
    val etaSeconds: Long,        // -1 when unknown
    val status: JobStatus,
    val error: String? = null,
    val url: String = "",
)

/**
 * A video the user parked in the Queue tab — analyzed but NOT downloading yet.
 * Pressing Start on the Queue screen moves it into the Download list (starts it).
 */
data class QueuedItem(
    val itemId: String,
    val url: String,
    val quality: Quality,
    val title: String,
    val thumbnailUrl: String? = null,
    val addedAt: Long,
    /** yt-dlp video id, when the item was analyzed. Null for a row from an older backup. */
    val videoId: String? = null,
)
