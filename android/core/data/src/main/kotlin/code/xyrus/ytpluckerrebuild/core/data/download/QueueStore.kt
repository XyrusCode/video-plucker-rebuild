package code.xyrus.ytpluckerrebuild.core.data.download

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
/**
 * Persistent store for the Queue tab. Items parked here are NOT downloading yet — the
 * user starts them (which moves them to the Download list) from the Queue screen.
 * Plain SharedPreferences + org.json keeps the store dependency-free and survives
 * service and process restarts.
 *
 * The list is also the process-wide source of truth ([items]), because more than one caller can
 * park a video: DownloadViewModel, BookmarksViewModel, DownloadService's failure notification,
 * and the backup/restore path. Holding a copy per caller is what made an item queued from the
 * Bookmarks tab invisible in the Queue tab, so every mutation goes through here.
 */
object QueueStore {

    private val _items = MutableStateFlow<List<QueuedItem>>(emptyList())
    val items: StateFlow<List<QueuedItem>> = _items.asStateFlow()

    @Volatile
    private var loaded = false

    /** The queue as it stands now; reads from disk on first call. */
    fun current(context: Context): List<QueuedItem> {
        init(context)
        return _items.value
    }

    /** Reads from disk once per process. Safe to call repeatedly. */
    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            publish(read(context))
        }
    }

    /** Re-reads the persistent list — covers changes made outside this process. */
    fun reload(context: Context) {
        synchronized(this) { publish(read(context)) }
    }

    fun add(context: Context, item: QueuedItem) {
        update(context) { current -> current + item }
    }

    fun remove(context: Context, itemId: String) {
        update(context) { current -> current.filterNot { it.itemId == itemId } }
    }

    fun clear(context: Context) {
        update(context) { emptyList() }
    }

    /**
     * Replaces the persisted list, used by backup restore.
     *
     * Publishes as well as persists, so a restored queue shows up immediately instead of
     * waiting for the next process start.
     */
    fun save(context: Context, items: List<QueuedItem>) {
        synchronized(this) {
            write(context, items)
            publish(items)
        }
    }

    /**
     * Adds [items] that the queue does not already hold, keyed by itemId, and leaves everything
     * else alone. Used by restore, so importing a dump can never delete a parked download.
     */
    fun merge(context: Context, items: List<QueuedItem>) {
        update(context) { current ->
            val known = current.map { it.itemId }.toSet()
            current + items.filterNot { it.itemId in known }
        }
    }

    private fun update(context: Context, transform: (List<QueuedItem>) -> List<QueuedItem>) {
        // Read the disk first: a notification action can start the service in a process where no
        // ViewModel was ever built, and transforming an empty in-memory list would persist only
        // the new item, silently discarding everything the user had queued.
        init(context)
        synchronized(this) {
            val updated = transform(_items.value)
            write(context, updated)
            publish(updated)
        }
    }

    private fun publish(items: List<QueuedItem>) {
        _items.value = items
        loaded = true
    }

    private fun read(context: Context): List<QueuedItem> {
        val raw = prefs(context).getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        QueuedItem(
                            itemId = o.getString("itemId"),
                            url = o.getString("url"),
                            quality = Quality.fromId(o.getString("quality")),
                            title = o.getString("title"),
                            thumbnailUrl = o.optString("thumbnailUrl").takeIf { it.isNotEmpty() },
                            addedAt = o.optLong("addedAt", 0L),
                            videoId = o.optString("videoId").takeIf { it.isNotEmpty() },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(context: Context, items: List<QueuedItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("itemId", item.itemId)
                    put("url", item.url)
                    put("quality", item.quality.id)
                    put("title", item.title)
                    put("thumbnailUrl", item.thumbnailUrl ?: "")
                    put("addedAt", item.addedAt)
                    put("videoId", item.videoId ?: "")
                },
            )
        }
        prefs(context).edit { putString(KEY_ITEMS, arr.toString()) }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences("download_queue", Context.MODE_PRIVATE)

    private const val KEY_ITEMS = "items"
}
