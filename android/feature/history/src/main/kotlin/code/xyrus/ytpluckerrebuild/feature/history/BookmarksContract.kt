package code.xyrus.ytpluckerrebuild.feature.history

import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite

enum class BookmarkFilter(val label: String, val sites: Set<BookmarkSite>?) {
    ALL("All", null),
    YOUTUBE("YouTube", setOf(BookmarkSite.YOUTUBE)),
    TIKTOK("TikTok", setOf(BookmarkSite.TIKTOK)),
    TWITTER("X", setOf(BookmarkSite.TWITTER)),
    VK("VK", setOf(BookmarkSite.VK)),
    ;

    fun shows(site: BookmarkSite): Boolean = sites == null || site in sites

    companion object {
        fun forSites(connected: Set<BookmarkSite>): List<BookmarkFilter> =
            entries.filter { filter -> filter.sites == null || filter.sites.any { site -> site in connected } }
    }
}

data class BookmarkDuplicatePrompt(
    val count: Int,
    val title: String?,
)

data class BookmarksState(
    val filter: BookmarkFilter = BookmarkFilter.ALL,
    val youtubeListId: String = "WL",
    val youtubeLists: List<BookmarkList> = emptyList(),
    val items: List<BookmarkItem> = emptyList(),
    val allItems: List<BookmarkItem> = emptyList(),
    val failures: Map<BookmarkSite, String> = emptyMap(),
    val truncated: Set<BookmarkSite> = emptySet(),
    val connectedSites: Set<BookmarkSite> = emptySet(),
    val loading: Boolean = false,
    val noCredentials: Boolean = false,
    val notice: String? = null,
    val duplicatePrompt: BookmarkDuplicatePrompt? = null,
) {
    val youtubeListLabel: String?
        get() = youtubeLists.firstOrNull { it.id == youtubeListId }?.label

    val filters: List<BookmarkFilter> get() = BookmarkFilter.forSites(connectedSites)
}

sealed interface BookmarksEvent {
    data object Refresh : BookmarksEvent
    data object RefreshOnce : BookmarksEvent
    data class SelectFilter(val filter: BookmarkFilter) : BookmarksEvent
    data class SelectYoutubeList(val listId: String) : BookmarksEvent
    data class Pluck(val item: BookmarkItem) : BookmarksEvent
    data object PluckAllVisible : BookmarksEvent
    data class Queue(val item: BookmarkItem) : BookmarksEvent
    data class OpenUrl(val url: String) : BookmarksEvent
    data class ConfirmDuplicate(val skipDuplicates: Boolean) : BookmarksEvent
    data object ConsumeNotice : BookmarksEvent
}

sealed interface BookmarksEffect {
    data class OpenUrl(val url: String) : BookmarksEffect
    data class ShowMessage(val message: String) : BookmarksEffect
}
