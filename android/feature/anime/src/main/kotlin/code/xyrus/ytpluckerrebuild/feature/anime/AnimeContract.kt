package code.xyrus.ytpluckerrebuild.feature.anime

import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSearchResult
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSite
import code.xyrus.ytpluckerrebuild.core.data.anime.Episode
import code.xyrus.ytpluckerrebuild.core.data.anime.SeriesDetail

data class AnimeState(
    val query: String = "",
    val selectedSource: AnimeSite = AnimeSite.ANIME_PAHE,
    val sources: List<AnimeSite> = AnimeSite.entries,
    val results: List<AnimeSearchResult> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val selectedResult: AnimeSearchResult? = null,
    val detail: SeriesDetail? = null,
    val isLoadingDetail: Boolean = false,
    val detailError: String? = null,
    val resolvingEpisodeIndex: Int? = null,
    val actionError: String? = null,
) {
    val episodes: List<Episode> get() = detail?.seasons?.flatMap { it.episodes }.orEmpty()
    val showDetail: Boolean get() = selectedResult != null
}

sealed interface AnimeEvent {
    data class QueryChanged(val value: String) : AnimeEvent
    data class SelectSource(val source: AnimeSite) : AnimeEvent
    data object Search : AnimeEvent
    data class SelectAnime(val result: AnimeSearchResult) : AnimeEvent
    data class DownloadEpisode(val index: Int) : AnimeEvent
    data object Back : AnimeEvent
    data object ClearActionError : AnimeEvent
}

sealed interface AnimeEffect {
    data class ShowMessage(val message: String) : AnimeEffect
}
