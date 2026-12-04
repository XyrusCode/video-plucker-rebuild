package code.xyrus.ytpluckerrebuild.feature.anime

import android.app.Application
import android.os.Build
import androidx.lifecycle.viewModelScope
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeRepository
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSearchResult
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSite
import code.xyrus.ytpluckerrebuild.core.data.service.DownloadService
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.mvi.BaseViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AnimeViewModel(
    private val app: Application,
    private val repository: AnimeRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseViewModel<AnimeState, AnimeEvent, AnimeEffect>(AnimeState()) {

    override fun onEvent(event: AnimeEvent) {
        when (event) {
            is AnimeEvent.QueryChanged -> updateState { it.copy(query = event.value, searchError = null) }
            is AnimeEvent.SelectSource -> onSelectSource(event.source)
            AnimeEvent.Search -> onSearch()
            is AnimeEvent.SelectAnime -> onSelectAnime(event.result)
            is AnimeEvent.DownloadEpisode -> onDownloadEpisode(event.index)
            AnimeEvent.Back -> onBack()
            AnimeEvent.ClearActionError -> updateState { it.copy(actionError = null) }
        }
    }

    private fun onSelectSource(source: AnimeSite) {
        if (source == AnimeSite.ALLANIME) return
        updateState { it.copy(selectedSource = source, searchError = null) }
    }

    private fun onSearch() {
        val query = currentState.query.trim()
        if (query.isEmpty()) return
        val source = currentState.selectedSource
        if (source == AnimeSite.ALLANIME) return
        viewModelScope.launch {
            updateState { it.copy(isSearching = true, searchError = null, results = emptyList()) }
            runCatching {
                withContext(ioDispatcher) { repository.search(source, query, "sub") }
            }.onSuccess { results ->
                updateState { it.copy(isSearching = false, results = results) }
            }.onFailure { e ->
                updateState {
                    it.copy(
                        isSearching = false,
                        searchError = e.message ?: "Search failed",
                    )
                }
            }
        }
    }

    private fun onSelectAnime(result: AnimeSearchResult) {
        val source = result.site
        viewModelScope.launch {
            updateState {
                it.copy(
                    selectedResult = result,
                    detail = null,
                    isLoadingDetail = true,
                    detailError = null,
                    actionError = null,
                )
            }
            runCatching {
                withContext(ioDispatcher) { repository.detail(source, result.id, "sub") }
            }.onSuccess { detail ->
                updateState { it.copy(isLoadingDetail = false, detail = detail) }
            }.onFailure { e ->
                updateState {
                    it.copy(
                        isLoadingDetail = false,
                        detailError = e.message ?: "Failed to load episodes",
                    )
                }
            }
        }
    }

    private fun onDownloadEpisode(index: Int) {
        val state = currentState
        val result = state.selectedResult ?: return
        val detail = state.detail ?: return
        val episode = state.episodes.getOrNull(index) ?: return
        if (state.resolvingEpisodeIndex != null) return
        viewModelScope.launch {
            updateState { it.copy(resolvingEpisodeIndex = index, actionError = null) }
            runCatching {
                val streams = withContext(ioDispatcher) {
                    repository.resolveStreams(result.site, episode, result.id, "sub")
                }
                val stream = streams.maxByOrNull { it.height ?: 0 }
                    ?: error("No streams found for this episode")
                val outName = "${result.title} - Ep ${episode.number}"
                val jobId = "job-${System.currentTimeMillis()}-$index"
                val intent = DownloadService.streamStartIntent(
                    context = app,
                    jobId = jobId,
                    url = stream.url,
                    quality = Quality.BEST,
                    outName = outName,
                    referer = stream.referer,
                    headers = stream.headers,
                    destDir = null,
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    app.startForegroundService(intent)
                } else {
                    app.startService(intent)
                }
                outName
            }.onSuccess { name ->
                updateState { it.copy(resolvingEpisodeIndex = null) }
                sendEffect(AnimeEffect.ShowMessage("Downloading $name"))
            }.onFailure { e ->
                updateState {
                    it.copy(
                        resolvingEpisodeIndex = null,
                        actionError = e.message ?: "Download failed",
                    )
                }
            }
        }
    }

    private fun onBack() {
        val state = currentState
        if (state.selectedResult != null) {
            updateState {
                it.copy(
                    selectedResult = null,
                    detail = null,
                    isLoadingDetail = false,
                    detailError = null,
                    resolvingEpisodeIndex = null,
                    actionError = null,
                )
            }
        }
    }
}
