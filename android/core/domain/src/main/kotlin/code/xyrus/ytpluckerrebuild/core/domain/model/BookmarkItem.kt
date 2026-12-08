package code.xyrus.ytpluckerrebuild.core.domain.model

/** A site the Bookmarks tab can pull saved videos from. */
enum class BookmarkSite(val key: String, val label: String) {
    YOUTUBE("youtube", "YouTube"),
    TIKTOK("tiktok", "TikTok"),
    TWITTER("twitter", "X / Twitter"),
    VK("vk", "VK"),
    ;

    /**
     * [key] doubles as the cookie-storage key in [AppPreferences], so it must match the
     * platform's cookie key (see [SUPPORTED_PLATFORMS]) for a stored login to be found.
     */
    companion object {
        fun fromKey(key: String): BookmarkSite? =
            entries.firstOrNull { it.key == key.trim().lowercase() }
    }
}

/**
 * One saved / favourited video, normalised across the sites the Bookmarks tab supports.
 *
 * [id] identifies the item within its list: a tweet id, a TikTok item id, a VK object id, or a
 * YouTube playlist-entry id. It is not always the id in [url], which is why the list key travels
 * with it.
 *
 * [listKey] records which list on the site the item came from: a YouTube playlist id ("WL" for
 * Watch Later, "LL" for Liked, otherwise a real playlist id), or TikTok's "collect" (Saved) vs
 * "favorite" (Liked).
 */
data class BookmarkItem(
    val id: String,
    val site: BookmarkSite,
    val url: String,
    val title: String,
    val author: String? = null,
    val thumbnailUrl: String? = null,
    val durationSeconds: Int? = null,
    val listKey: String? = null,
)

/** A YouTube list the user can browse saved videos from. */
data class BookmarkList(
    /** Playlist id as YouTube knows it: "WL", "LL", or a "PL…" id. */
    val id: String,
    val label: String,
    /** Built-in lists are always offered even when the playlist-listing call fails. */
    val builtIn: Boolean = false,
)
