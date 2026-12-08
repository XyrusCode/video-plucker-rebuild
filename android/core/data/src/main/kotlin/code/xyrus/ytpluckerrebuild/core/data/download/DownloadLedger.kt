package code.xyrus.ytpluckerrebuild.core.data.download

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
/**
 * One finished download. [id] is the yt-dlp video id from the `[id]` token in the output name,
 * which is the key both the duplicate check and the cross-device merge use.
 */
data class LedgerEntry(
    val id: String,
    val title: String,
    val fileName: String,
    val sizeBytes: Long,
    val platform: String,
    val downloadedAt: Long,
)

enum class DuplicateSource { LEDGER, FILE }

/** Why a download was judged a duplicate. [downloadedAt] is set only when the ledger knew it. */
data class DuplicateMatch(
    val title: String,
    val fileName: String,
    val source: DuplicateSource,
    val downloadedAt: Long?,
)

/** Pure rules for the download ledger and duplicate check. No Android types, so they run on the JVM. */
object DuplicateGuard {

    // The last bracket before the extension. Titles may contain brackets of their own.
    private val ID_TOKEN = Regex("""\[([^\[\]]+)]\.[A-Za-z0-9]+$""")

    fun idFromFileName(fileName: String): String? =
        ID_TOKEN.find(fileName)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

    /** The file name without its `[id]` token and extension. Falls back to the bare stem. */
    fun titleFromFileName(fileName: String): String {
        val stripped = fileName.replace(Regex("""\.[A-Za-z0-9]+$"""), "")
        return stripped.replace(Regex("""\s*\[[^\[\]]+]$"""), "").ifBlank { fileName }
    }

    /**
     * The first record of [id] in [ledger] or [fileNames], or null. The ledger is checked first
     * because it carries the date and the device-independent title.
     */
    fun find(id: String, ledger: List<LedgerEntry>, fileNames: List<String>): DuplicateMatch? {
        ledger.firstOrNull { it.id == id }?.let {
            return DuplicateMatch(it.title, it.fileName, DuplicateSource.LEDGER, it.downloadedAt)
        }
        val file = fileNames.firstOrNull { idFromFileName(it) == id } ?: return null
        return DuplicateMatch(titleFromFileName(file), file, DuplicateSource.FILE, null)
    }
}

/** Json and merge rules for the ledger. Shared by the local store and the dump. */
object LedgerCodec {

    fun toJson(entries: List<LedgerEntry>): JSONArray = JSONArray().apply {
        entries.forEach { e ->
            put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("fileName", e.fileName)
                    put("sizeBytes", e.sizeBytes)
                    put("platform", e.platform)
                    put("downloadedAt", e.downloadedAt)
                },
            )
        }
    }

    /** Skips a row it cannot read, so one bad row never drops the rest of the ledger. */
    fun fromJson(arr: JSONArray?): List<LedgerEntry> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotEmpty() } ?: continue
                add(
                    LedgerEntry(
                        id = id,
                        title = o.optString("title").ifEmpty { id },
                        fileName = o.optString("fileName"),
                        sizeBytes = o.optLong("sizeBytes", 0L),
                        platform = o.optString("platform"),
                        downloadedAt = o.optLong("downloadedAt", 0L),
                    ),
                )
            }
        }
    }

    /**
     * Union by id. For an id both sides have, the download with the later [LedgerEntry.downloadedAt]
     * wins, so importing an older dump never rolls a record back.
     */
    fun merge(local: List<LedgerEntry>, incoming: List<LedgerEntry>): List<LedgerEntry> {
        val byId = LinkedHashMap<String, LedgerEntry>()
        local.forEach { byId[it.id] = it }
        incoming.forEach { e ->
            val existing = byId[e.id]
            if (existing == null || e.downloadedAt > existing.downloadedAt) byId[e.id] = e
        }
        return byId.values.toList()
    }
}

/** The on-device ledger of finished downloads, persisted in SharedPreferences. */
object DownloadLedger {

    private const val PREFS = "download_ledger"
    private const val KEY_ENTRIES = "entries"

    fun current(context: Context): List<LedgerEntry> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching { LedgerCodec.fromJson(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun record(context: Context, entry: LedgerEntry) = merge(context, listOf(entry))

    fun merge(context: Context, incoming: List<LedgerEntry>) {
        val merged = LedgerCodec.merge(current(context), incoming)
        prefs(context).edit { putString(KEY_ENTRIES, LedgerCodec.toJson(merged).toString()) }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
