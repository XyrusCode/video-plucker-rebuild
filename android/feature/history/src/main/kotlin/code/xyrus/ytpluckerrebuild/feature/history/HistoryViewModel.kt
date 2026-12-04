package code.xyrus.ytpluckerrebuild.feature.history

import android.app.Application
import androidx.lifecycle.viewModelScope
import code.xyrus.ytpluckerrebuild.core.data.history.DownloadHistory
import code.xyrus.ytpluckerrebuild.core.data.history.HistoryStore
import code.xyrus.ytpluckerrebuild.core.mvi.BaseViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryViewModel(
    private val app: Application,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseViewModel<HistoryState, HistoryEvent, HistoryEffect>(HistoryState()) {

    init {
        refresh()
    }

    override fun onEvent(event: HistoryEvent) {
        when (event) {
            HistoryEvent.Refresh -> refresh()
            is HistoryEvent.Remove -> remove(event.id)
            HistoryEvent.RequestClear -> updateState { it.copy(showClearConfirm = true) }
            HistoryEvent.DismissClear -> updateState { it.copy(showClearConfirm = false) }
            HistoryEvent.Clear -> clear()
            is HistoryEvent.PluckAgain -> pluckAgain(event.item)
            is HistoryEvent.OpenSourceUrl -> sendEffect(HistoryEffect.OpenUrl(event.url))
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            updateState { it.copy(loading = true) }
            val items = withContext(ioDispatcher) {
                val present = HistoryStore.displayNames(app).toSet()
                DownloadHistory.current(app).asReversed().map { entry ->
                    HistoryItem(
                        entry = entry,
                        file = entry.fileName?.takeIf { name -> name in present }?.let { name ->
                            HistoryStore.findByName(app, name)
                        },
                    )
                }
            }
            updateState { it.copy(items = items, loading = false) }
        }
    }

    private fun remove(id: String) {
        viewModelScope.launch {
            withContext(ioDispatcher) { DownloadHistory.remove(app, id) }
            updateState { state -> state.copy(items = state.items.filterNot { it.entry.id == id }) }
        }
    }

    private fun clear() {
        viewModelScope.launch {
            withContext(ioDispatcher) { DownloadHistory.clear(app) }
            updateState { it.copy(items = emptyList(), showClearConfirm = false) }
        }
    }

    private fun pluckAgain(item: HistoryItem) {
        val url = item.entry.url ?: return
        sendEffect(HistoryEffect.PrefillPluck(url = url, qualityId = item.entry.quality))
    }
}
