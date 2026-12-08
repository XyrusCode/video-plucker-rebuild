package code.xyrus.ytpluckerrebuild.feature.pluck

import code.xyrus.ytpluckerrebuild.core.data.download.DuplicateMatch
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import code.xyrus.ytpluckerrebuild.core.domain.model.VideoMeta

/** Phase of the analyze/probe flow for the current URL. */
enum class AnalysisPhase {
    Idle,
    Probing,
    Ready,
    Failure,
}

/** Whether the add field takes one link or a multi-line batch. */
enum class InputMode { Single, Batch }

/** One link analyzed in a batch. */
data class BatchItem(
    val id: String,
    val url: String,
    val phase: AnalysisPhase = AnalysisPhase.Idle,
    val meta: VideoMeta? = null,
    val error: String? = null,
    val duplicate: DuplicateMatch? = null,
    val plucked: Boolean = false,
)

/** Filter applied to the transfer list of the downloads hub. */
enum class DownloadFilter {
    All,
    Active,
    Queued,
    Paused,
    Completed,
    Failed,
}

/** A pending "already downloaded" decision (single item or bulk start). */
data class DuplicatePrompt(
    val count: Int,
    val title: String?,
)

data class PluckState(
    val url: String = "",
    val quality: Quality = Quality.DEFAULT,
    val phase: AnalysisPhase = AnalysisPhase.Idle,
    val meta: VideoMeta? = null,
    val error: String? = null,
    val jobs: List<DownloadProgress> = emptyList(),
    val queued: List<QueuedItem> = emptyList(),
    val duplicate: DuplicateMatch? = null,
    val duplicatePrompt: DuplicatePrompt? = null,
    val filter: DownloadFilter = DownloadFilter.All,
    /** Single keeps the one-link flow; Batch reads [batchInput] into [batchItems]. */
    val inputMode: InputMode = InputMode.Single,
    val batchInput: String = "",
    val batchItems: List<BatchItem> = emptyList(),
    val detailJobId: String? = null,
    /** Rolling speed samples per job, newest last, for the detail graph. */
    val speedHistory: Map<String, List<Float>> = emptyMap(),
) {
    val analyzing: Boolean get() = phase == AnalysisPhase.Probing
    val batchAnalyzing: Boolean get() = batchItems.any { it.phase == AnalysisPhase.Probing }
    val batchReady: Int get() = batchItems.count { it.phase == AnalysisPhase.Ready && !it.plucked }

    /**
     * Clears the URL and the analyze preview together after a handoff (started or queued), so a
     * second tap cannot spawn a duplicate download of the same video. Quality is kept.
     */
    fun handedOff(): PluckState = copy(
        url = "",
        phase = AnalysisPhase.Idle,
        meta = null,
        error = null,
        duplicate = null,
    )
}

sealed interface PluckEvent {
    data class UrlChanged(val value: String) : PluckEvent
    data class QualitySelected(val quality: Quality) : PluckEvent
    data object Analyze : PluckEvent
    data object StartDownload : PluckEvent
    data object DownloadAnyway : PluckEvent
    data object AddToQueue : PluckEvent
    data class StartQueued(val item: QueuedItem) : PluckEvent
    data object StartAllQueued : PluckEvent
    data class RemoveQueued(val itemId: String) : PluckEvent
    data class DismissJob(val jobId: String) : PluckEvent
    data class PauseJob(val jobId: String) : PluckEvent
    data class ResumeJob(val jobId: String) : PluckEvent
    data class CancelJob(val jobId: String) : PluckEvent
    data class QueueFailedJob(val job: DownloadProgress) : PluckEvent
    data class ConfirmDuplicate(val skipDuplicates: Boolean) : PluckEvent
    data class Prefill(val url: String, val qualityId: String) : PluckEvent
    data class SelectFilter(val filter: DownloadFilter) : PluckEvent
    data class SelectInputMode(val mode: InputMode) : PluckEvent
    data class BatchInputChanged(val value: String) : PluckEvent
    data object AnalyzeBatch : PluckEvent
    data class PluckBatchItem(val id: String) : PluckEvent
    data object PluckBatchAll : PluckEvent
    data class RemoveBatchItem(val id: String) : PluckEvent
    data class OpenJobDetail(val jobId: String) : PluckEvent
    data object DismissJobDetail : PluckEvent
    data object Refresh : PluckEvent
}

sealed interface PluckEffect {
    data class ShowMessage(val message: String) : PluckEffect
    data class OpenUrl(val url: String) : PluckEffect
}
