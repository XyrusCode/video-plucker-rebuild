package code.xyrus.ytpluckerrebuild.core.data.history

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
/**
 * One download this install ever attempted. [url] is null for streaming-site jobs, whose
 * job URLs are pre-resolved playlist fragments and cannot be replayed.
 */
data class HistoryEntry(
    val id: String,
    val url: String?,
    val videoId: String?,
    val title: String,
    val platform: String,
    val quality: String,
    val playlistMode: Boolean,
    val status: String, // "completed" | "failed"
    val failureKind: String?,
    val fileName: String?,
    val sizeBytes: Long?,
    val downloadedAt: Long,
) {
    val isCompleted: Boolean get() = status == STATUS_COMPLETED

    companion object {
        const val STATUS_COMPLETED = "completed"
        const val STATUS_FAILED = "failed"
    }
}

/** Json for the history log. Kept separate from the ledger's codec (the log is app-local). */
object HistoryCodec {

    /** Oldest rows beyond this are dropped on save. */
    const val MAX_ENTRIES = 1000

    fun toJson(entries: List<HistoryEntry>): JSONArray = JSONArray().apply {
        entries.forEach { e ->
            put(
                JSONObject().apply {
                    put("id", e.id)
                    e.url?.let { put("url", it) }
                    e.videoId?.let { put("videoId", it) }
                    put("title", e.title)
                    put("platform", e.platform)
                    put("quality", e.quality)
                    put("playlistMode", e.playlistMode)
                    put("status", e.status)
                    e.failureKind?.let { put("failureKind", it) }
                    e.fileName?.let { put("fileName", it) }
                    e.sizeBytes?.let { put("sizeBytes", it) }
                    put("downloadedAt", e.downloadedAt)
                },
            )
        }
    }

    /** Skips a row it cannot read, so one bad row never drops the rest of the log. */
    fun fromJson(arr: JSONArray?): List<HistoryEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotEmpty() } ?: continue
                add(
                    HistoryEntry(
                        id = id,
                        url = o.optString("url").takeIf { it.isNotEmpty() },
                        videoId = o.optString("videoId").takeIf { it.isNotEmpty() },
                        title = o.optString("title").ifEmpty { id },
                        platform = o.optString("platform"),
                        quality = o.optString("quality"),
                        playlistMode = o.optBoolean("playlistMode", false),
                        status = o.optString("status").ifEmpty { HistoryEntry.STATUS_COMPLETED },
                        failureKind = o.optString("failureKind").takeIf { it.isNotEmpty() },
                        fileName = o.optString("fileName").takeIf { it.isNotEmpty() },
                        sizeBytes = o.optLong("sizeBytes", -1L).takeIf { it >= 0 },
                        downloadedAt = o.optLong("downloadedAt", 0L),
                    ),
                )
            }
        }
    }

    /** The tail of the log, capped at [MAX_ENTRIES], newest last. */
    fun cap(entries: List<HistoryEntry>): List<HistoryEntry> =
        if (entries.size > MAX_ENTRIES) entries.takeLast(MAX_ENTRIES) else entries
}

/**
 * The on-device diary of downloads. Persisted in SharedPreferences, local to this install —
 * never leaves the device in backups (the cross-app ledger keeps the dump's schema).
 */
object DownloadHistory {

    private const val PREFS = "download_history"
    private const val KEY_ENTRIES = "entries"

    fun current(context: Context): List<HistoryEntry> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching { HistoryCodec.cap(HistoryCodec.fromJson(JSONArray(raw))) }
            .getOrDefault(emptyList())
    }

    fun record(context: Context, entry: HistoryEntry) {
        val entries = HistoryCodec.cap(current(context) + entry)
        prefs(context).edit { putString(KEY_ENTRIES, HistoryCodec.toJson(entries).toString()) }
    }

    fun remove(context: Context, id: String) {
        prefs(context).edit {
            putString(
                KEY_ENTRIES,
                HistoryCodec.toJson(current(context).filterNot { it.id == id }).toString(),
            )
        }
    }

    fun clear(context: Context) {
        prefs(context).edit { putString(KEY_ENTRIES, HistoryCodec.toJson(emptyList()).toString()) }
    }

    /** A fresh id for a new row. */
    fun newId(): String = "h-${System.currentTimeMillis()}-${System.nanoTime() % 1_000_000}"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
