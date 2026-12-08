package code.xyrus.ytpluckerrebuild.feature.history

import code.xyrus.ytpluckerrebuild.core.data.history.HistoryEntry
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadedFile

/** One history row: the logged attempt plus the gallery file if it is still on the device. */
data class HistoryItem(
    val entry: HistoryEntry,
    val file: DownloadedFile?,
) {
    val isCompleted: Boolean get() = entry.isCompleted
    val canPluckAgain: Boolean get() = entry.url != null
}

data class HistoryState(
    val items: List<HistoryItem> = emptyList(),
    val loading: Boolean = true,
    val showClearConfirm: Boolean = false,
)

sealed interface HistoryEvent {
    data object Refresh : HistoryEvent
    data class Remove(val id: String) : HistoryEvent
    data object RequestClear : HistoryEvent
    data object DismissClear : HistoryEvent
    data object Clear : HistoryEvent
    data class PluckAgain(val item: HistoryItem) : HistoryEvent
    data class OpenSourceUrl(val url: String) : HistoryEvent
}

sealed interface HistoryEffect {
    data class PrefillPluck(val url: String, val qualityId: String) : HistoryEffect
    data class OpenUrl(val url: String) : HistoryEffect
    data class ShowMessage(val message: String) : HistoryEffect
}
