package code.xyrus.ytpluckerrebuild.feature.history

import android.app.Application
import android.os.Build
import androidx.lifecycle.viewModelScope
import code.xyrus.ytpluckerrebuild.core.data.download.DownloadLedger
import code.xyrus.ytpluckerrebuild.core.data.download.DuplicateGuard
import code.xyrus.ytpluckerrebuild.core.data.download.DuplicateMatch
import code.xyrus.ytpluckerrebuild.core.data.download.QueueStore
import code.xyrus.ytpluckerrebuild.core.data.history.HistoryStore
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.data.service.DownloadService
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import code.xyrus.ytpluckerrebuild.core.domain.repository.BookmarksRepository
import code.xyrus.ytpluckerrebuild.core.mvi.BaseViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BookmarksViewModel(
    private val app: Application,
    private val preferences: AppPreferences,
    private val repository: BookmarksRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseViewModel<BookmarksState, BookmarksEvent, BookmarksEffect>(BookmarksState()) {

    /** Called with `true` when the user chooses to skip the known duplicates. */
    private var pendingDuplicateAction: ((Boolean) -> Unit)? = null

    /** Cancelled on every new load so a slow response can't overwrite a newer one. */
    private var loadJob: Job? = null

    /** True once a load that actually reached the network has finished. */
    private var loadedFromNetwork = false

    override fun onEvent(event: BookmarksEvent) {
        when (event) {
            BookmarksEvent.Refresh -> refresh()
            BookmarksEvent.RefreshOnce -> refreshOnce()
            is BookmarksEvent.SelectFilter -> selectFilter(event.filter)
            is BookmarksEvent.SelectYoutubeList -> selectYoutubeList(event.listId)
            is BookmarksEvent.Pluck -> pluck(event.item)
            BookmarksEvent.PluckAllVisible -> pluckAllVisible()
            is BookmarksEvent.Queue -> queue(event.item)
            is BookmarksEvent.OpenUrl -> sendEffect(BookmarksEffect.OpenUrl(event.url))
            is BookmarksEvent.ConfirmDuplicate -> confirmDuplicate(event.skipDuplicates)
            BookmarksEvent.ConsumeNotice -> updateState { it.copy(notice = null) }
        }
    }

    private fun selectFilter(filter: BookmarkFilter) {
        if (currentState.filter == filter) return
        updateState { state -> state.copy(filter = filter, notice = null, items = visibleFor(state.allItems, filter)) }
    }

    /** Switching YouTube lists needs a fresh read — only that list changes. */
    private fun selectYoutubeList(listId: String) {
        if (currentState.youtubeListId == listId) return
        updateState { it.copy(youtubeListId = listId) }
        refresh()
    }

    private fun refreshOnce() {
        if (loadedFromNetwork) return
        refresh()
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val sites = connectedSites()
            if (sites.isEmpty()) {
                updateState {
                    it.copy(
                        loading = false,
                        noCredentials = true,
                        connectedSites = emptySet(),
                        allItems = emptyList(),
                        items = emptyList(),
                    )
                }
                return@launch
            }
            loadedFromNetwork = true

            updateState { it.copy(loading = true, noCredentials = false, notice = null) }
            if (currentState.youtubeLists.isEmpty() && BookmarkSite.YOUTUBE in sites) {
                repository.youtubeLists().onSuccess { lists ->
                    updateState { it.copy(youtubeLists = lists) }
                }
            }

            val state = currentState
            val snapshot = repository.fetch(sites, state.youtubeListId)
            updateState {
                it.copy(
                    loading = false,
                    connectedSites = sites,
                    allItems = snapshot.items,
                    items = visibleFor(snapshot.items, state.filter),
                    failures = snapshot.failures,
                    truncated = snapshot.truncated,
                )
            }
        }
    }

    private fun pluck(item: BookmarkItem, quality: Quality = Quality.DEFAULT) {
        viewModelScope.launch {
            val duplicate = withContext(ioDispatcher) { findDuplicate(item.id) }
            if (duplicate != null) {
                pendingDuplicateAction = { skip ->
                    if (!skip) startDownload(item, quality)
                }
                updateState { it.copy(duplicatePrompt = BookmarkDuplicatePrompt(1, duplicate.title)) }
                return@launch
            }
            startDownload(item, quality)
        }
    }

    /** Queue every currently visible bookmark; one prompt covers duplicates across the batch. */
    private fun pluckAllVisible(quality: Quality = Quality.DEFAULT) {
        val items = currentState.items
        if (items.isEmpty()) return
        viewModelScope.launch {
            val matches = items.map { item -> withContext(ioDispatcher) { findDuplicate(item.id) } }
            val duplicates = matches.count { it != null }

            fun go(skipDuplicates: Boolean) {
                for ((i, item) in items.withIndex()) {
                    if (skipDuplicates && matches[i] != null) continue
                    startDownload(item, quality)
                }
            }

            if (duplicates == 0) {
                go(skipDuplicates = false)
                return@launch
            }
            pendingDuplicateAction = { skip -> go(skip) }
            updateState { it.copy(duplicatePrompt = BookmarkDuplicatePrompt(duplicates, null)) }
        }
    }

    private fun confirmDuplicate(skipDuplicates: Boolean) {
        val action = pendingDuplicateAction ?: return
        pendingDuplicateAction = null
        updateState { it.copy(duplicatePrompt = null) }
        action(skipDuplicates)
    }

    private fun findDuplicate(id: String): DuplicateMatch? =
        DuplicateGuard.find(id, DownloadLedger.current(app), HistoryStore.displayNames(app))

    private fun startDownload(item: BookmarkItem, quality: Quality) {
        val intent = DownloadService.startIntent(
            app,
            jobId = "bookmark-${System.currentTimeMillis()}",
            url = item.url,
            quality = quality,
            destDir = null,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(intent)
        } else {
            app.startService(intent)
        }
        updateState { it.copy(notice = "Plucked \"${item.title.take(48)}\"") }
    }

    /** Parks a bookmark in the queue without starting it. */
    private fun queue(item: BookmarkItem, quality: Quality = Quality.DEFAULT) {
        QueueStore.add(
            app,
            QueuedItem(
                itemId = "queue-${System.currentTimeMillis()}",
                url = item.url,
                quality = quality,
                title = item.title,
                thumbnailUrl = item.thumbnailUrl,
                addedAt = System.currentTimeMillis(),
            ),
        )
        updateState { it.copy(notice = "Queued \"${item.title.take(48)}\"") }
    }

    /** Sites with a usable login, so an unconnected site is never fetched or offered. */
    private fun connectedSites(): Set<BookmarkSite> =
        BookmarkSite.entries.filterTo(mutableSetOf()) { site ->
            preferences.isLoggedIn(site.key) || preferences.getCookieFilePath(site.key) != null
        }

    private fun visibleFor(items: List<BookmarkItem>, filter: BookmarkFilter): List<BookmarkItem> =
        items.filter { filter.shows(it.site) }
}
