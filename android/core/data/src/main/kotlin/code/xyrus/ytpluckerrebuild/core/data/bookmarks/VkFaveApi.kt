package code.xyrus.ytpluckerrebuild.core.data.bookmarks

import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * Pure JSON and paging helpers for the VK Saved reader.
 *
 * The network calls live in [BookmarksRepositoryImpl]; everything here is a function of its
 * input, so the web-token shape and the fave.get envelope can be pinned in JVM tests without a
 * session, cookie or token ever reaching CI.
 */
internal object VkFaveApi {

    /** fave.get page size, and the safety caps for one Saved read. */
    const val PAGE_SIZE = 100
    const val MAX_ITEMS = 1000
    const val MAX_PAGES = 10

    private const val TARGET_THUMBNAIL_WIDTH = 320

    /**
     * The access token from `al_video.php?act=web_token`, or null.
     *
     * The endpoint has put the token at the top level and nested under `data` / `payload`, so
     * all of those are accepted. Anything that is not JSON, or has no non-blank token, reads as
     * null and the caller decides what that means.
     */
    fun parseWebToken(json: String): String? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val candidates = listOf(
            root,
            root.optJSONObject("data"),
            root.optJSONObject("payload"),
            root.optJSONObject("response"),
            root.optJSONObject("data")?.optJSONObject("payload"),
        )
        return candidates.firstNotNullOfOrNull { candidate ->
            candidate?.optString("access_token")?.takeIf { it.isNotBlank() }
        }
    }

    /**
     * One fave.get page: the mapped videos, the raw item count (paging advances by it even when
     * an item is dropped), VK's total, or the API error envelope.
     */
    data class Page(
        val videos: List<BookmarkItem> = emptyList(),
        val receivedCount: Int = 0,
        val totalCount: Int? = null,
        val errorCode: Int? = null,
        val errorMessage: String? = null,
    )

    /**
     * Reads a fave.get envelope.
     *
     * Items arrive as `{"type": "video", "video": {...}}` for video favourites, but a bare
     * object with `owner_id`/`id` is accepted too since that is what some item types (and older
     * responses) look like.
     */
    fun parsePage(json: String): Page {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return Page()
        root.optJSONObject("error")?.let { error ->
            return Page(
                errorCode = error.optInt("error_code", 0).takeIf { it != 0 },
                errorMessage = error.optString("error_msg").takeIf { it.isNotBlank() },
            )
        }
        val response = root.optJSONObject("response") ?: return Page()
        val items = response.optJSONArray("items") ?: JSONArray()
        val videos = (0 until items.length()).mapNotNull { index ->
            val entry = items.optJSONObject(index) ?: return@mapNotNull null
            (entry.optJSONObject("video") ?: entry).toBookmarkItem()
        }
        return Page(
            videos = videos,
            receivedCount = items.length(),
            totalCount = response.optInt("count", -1).takeIf { it >= 0 },
        )
    }

    private fun JSONObject.toBookmarkItem(): BookmarkItem? {
        val id = optInt("id", 0)
        val ownerId = optInt("owner_id", 0)
        if (id == 0 || ownerId == 0) return null
        val objectId = "${ownerId}_$id"
        return BookmarkItem(
            id = objectId,
            site = BookmarkSite.VK,
            url = "https://vk.com/video$objectId",
            title = optString("title").takeIf { it.isNotBlank() } ?: "VK video $objectId",
            thumbnailUrl = thumbnail(),
        )
    }

    /** The closest entry to ~320px from `image`, falling back to the fixed `photo_320` field. */
    private fun JSONObject.thumbnail(): String? {
        val image = optJSONArray("image")
        if (image != null) {
            var best: String? = null
            var bestDistance = Int.MAX_VALUE
            for (index in 0 until image.length()) {
                val entry = image.optJSONObject(index) ?: continue
                val url = entry.optString("url").takeIf { it.startsWith("http") } ?: continue
                val distance = abs(entry.optInt("width", 0) - TARGET_THUMBNAIL_WIDTH)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = url
                }
            }
            if (best != null) return best
        }
        return optString("photo_320").takeIf { it.startsWith("http") }
    }
}

/**
 * Folds fave.get pages into one de-duplicated list.
 *
 * De-duplication is by [BookmarkItem.id] (`owner_id` + `_` + `id`), so a video that shifts
 * between pages while the list is read is kept once, at its first position. Paging stops on an
 * empty page, when VK's count is reached, or at the [maxItems] / [maxPages] caps; the last case
 * reports [truncated] so the tab can say the list was cut short instead of looking complete.
 */
internal class VkFaveCollector(
    private val pageSize: Int = VkFaveApi.PAGE_SIZE,
    private val maxItems: Int = VkFaveApi.MAX_ITEMS,
    private val maxPages: Int = VkFaveApi.MAX_PAGES,
) {
    private val seen = mutableSetOf<String>()
    private val collected = mutableListOf<BookmarkItem>()
    private var pages = 0
    private var offset = 0
    private var totalCount: Int? = null

    val items: List<BookmarkItem> get() = collected
    val nextOffset: Int get() = offset
    var truncated: Boolean = false
        private set

    /** Folds one page in and returns true when another request is worth making. */
    fun accept(page: VkFaveApi.Page): Boolean {
        pages++
        totalCount = page.totalCount ?: totalCount
        page.videos.forEach { video -> if (seen.add(video.id)) collected += video }
        offset += page.receivedCount

        val exhausted = page.receivedCount == 0 ||
            totalCount?.let { offset >= it } == true ||
            (totalCount == null && page.receivedCount < pageSize)
        if (exhausted) {
            truncated = false
            return false
        }
        if (collected.size >= maxItems || pages >= maxPages) {
            truncated = true
            return false
        }
        return true
    }
}
