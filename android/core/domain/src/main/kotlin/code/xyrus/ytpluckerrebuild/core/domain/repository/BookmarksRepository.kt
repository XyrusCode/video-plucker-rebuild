package code.xyrus.ytpluckerrebuild.core.domain.repository

import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
/**
 * Saved videos ("bookmarks") for the sites the Bookmarks tab supports.
 *
 * Read-only by design. Writing back to these lists means calling each site's private mutation
 * endpoint, and every one of them answers HTTP 200 with no error when it declines to act, so a
 * removal cannot be confirmed without re-reading the list. That made the feature hard to trust;
 * see [BookmarkItem] for what is kept and why.
 *
 * Fetching is per-site and never fails as a whole: one site rejecting the request (no login,
 * expired cookie, API moved) must not hide the other sites' results, so failures come back in
 * [BookmarkSnapshot.failures] instead of as an exception.
 */
interface BookmarksRepository {

    /**
     * Fetch saved videos for [sites], merging them into one list.
     *
     * @param youtubeListId YouTube list to read — "WL" (Watch Later) or "LL" (Liked). Ignored
     *   for the other sites, which only expose a single list.
     */
    suspend fun fetch(sites: Set<BookmarkSite>, youtubeListId: String): BookmarkSnapshot

    /** YouTube lists the signed-in account can browse: Watch Later, Liked, and its own playlists. */
    suspend fun youtubeLists(): Result<List<BookmarkList>>
}

/**
 * Result of a multi-site fetch.
 *
 * @param items everything that loaded, in site order.
 * @param failures per-site error messages for the sites that didn't.
 * @param truncated sites whose list is longer than the read allows, so the UI can say so
 *   instead of implying the list is complete.
 */
data class BookmarkSnapshot(
    val items: List<BookmarkItem> = emptyList(),
    val failures: Map<BookmarkSite, String> = emptyMap(),
    val truncated: Set<BookmarkSite> = emptySet(),
)
