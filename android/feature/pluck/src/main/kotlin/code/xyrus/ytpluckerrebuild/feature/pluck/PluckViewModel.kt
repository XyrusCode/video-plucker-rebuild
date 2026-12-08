package code.xyrus.ytpluckerrebuild.feature.pluck

import android.app.Application
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewModelScope
import code.xyrus.ytpluckerrebuild.core.data.cookies.CookieResolver
import code.xyrus.ytpluckerrebuild.core.data.download.ActiveJobStore
import code.xyrus.ytpluckerrebuild.core.data.download.DownloadLedger
import code.xyrus.ytpluckerrebuild.core.data.download.DuplicateGuard
import code.xyrus.ytpluckerrebuild.core.data.download.DuplicateMatch
import code.xyrus.ytpluckerrebuild.core.data.download.PersistedJob
import code.xyrus.ytpluckerrebuild.core.data.download.QueueStore
import code.xyrus.ytpluckerrebuild.core.data.download.toProgress
import code.xyrus.ytpluckerrebuild.core.data.history.HistoryStore
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.data.service.DownloadService
import code.xyrus.ytpluckerrebuild.core.data.service.isLoginGateMessage
import code.xyrus.ytpluckerrebuild.core.data.service.loginRequiredMessage
import code.xyrus.ytpluckerrebuild.core.data.service.retryQuality
import code.xyrus.ytpluckerrebuild.core.domain.DownloadRepository
import code.xyrus.ytpluckerrebuild.core.domain.ShareRepository
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import code.xyrus.ytpluckerrebuild.core.domain.model.isTikTokPhotoUrl
import code.xyrus.ytpluckerrebuild.core.domain.model.platformForVideoUrl
import code.xyrus.ytpluckerrebuild.core.mvi.BaseViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PluckViewModel(
    private val app: Application,
    private val repository: DownloadRepository,
    private val preferences: AppPreferences,
    private val shareRepository: ShareRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BaseViewModel<PluckState, PluckEvent, PluckEffect>(
    PluckState(quality = Quality.fromId(preferences.defaultQuality.value)),
) {

    /** Called with `true` when the user chooses to skip known duplicates. */
    private var pendingDuplicateAction: ((Boolean) -> Unit)? = null

    /** Persisted paused/waiting jobs, refreshed from disk when the service parks a job. */
    private val restored = MutableStateFlow<List<PersistedJob>>(emptyList())

    init {
        QueueStore.init(app)
        observeJobsAndQueue()
        observeSharedUrls()
        refreshParked()
    }

    override fun onEvent(event: PluckEvent) {
        when (event) {
            is PluckEvent.UrlChanged -> onUrlChange(event.value)
            is PluckEvent.QualitySelected -> onQualityChange(event.quality)
            PluckEvent.Analyze -> onAnalyze()
            PluckEvent.StartDownload -> onDownload()
            PluckEvent.DownloadAnyway -> onDownloadAnyway()
            PluckEvent.AddToQueue -> onAddToQueue()
            is PluckEvent.StartQueued -> onStartQueued(event.item)
            PluckEvent.StartAllQueued -> onStartAllQueued()
            is PluckEvent.RemoveQueued -> QueueStore.remove(app, event.itemId)
            is PluckEvent.DismissJob -> onDismiss(event.jobId)
            is PluckEvent.PauseJob -> sendControlAction(event.jobId, DownloadService.ACTION_PAUSE)
            is PluckEvent.ResumeJob -> sendStartAction(event.jobId, DownloadService.ACTION_RESUME)
            is PluckEvent.CancelJob -> sendControlAction(event.jobId, DownloadService.ACTION_STOP)
            is PluckEvent.QueueFailedJob -> onQueueForLater(event.job)
            is PluckEvent.ConfirmDuplicate -> confirmDuplicate(event.skipDuplicates)
            is PluckEvent.Prefill -> prefill(event.url, event.qualityId)
            is PluckEvent.SelectFilter -> updateState { it.copy(filter = event.filter) }
            is PluckEvent.SelectInputMode -> updateState { it.copy(inputMode = event.mode, error = null) }
            is PluckEvent.BatchInputChanged -> updateState { it.copy(batchInput = event.value, error = null) }
            PluckEvent.AnalyzeBatch -> onAnalyzeBatch()
            is PluckEvent.PluckBatchItem -> onPluckBatchItem(event.id)
            PluckEvent.PluckBatchAll -> onPluckBatchAll()
            is PluckEvent.RemoveBatchItem -> updateState {
                it.copy(batchItems = it.batchItems.filterNot { item -> item.id == event.id })
            }
            is PluckEvent.OpenJobDetail -> updateState { it.copy(detailJobId = event.jobId) }
            PluckEvent.DismissJobDetail -> updateState { it.copy(detailJobId = null) }
            PluckEvent.Refresh -> {
                refreshParked()
                QueueStore.reload(app)
            }
        }
    }

    private fun observeJobsAndQueue() {
        viewModelScope.launch {
            combine(repository.progress, QueueStore.items, restored) { progress, queued, parked ->
                val byId = LinkedHashMap<String, DownloadProgress>()
                parked.forEach { byId[it.jobId] = it.toProgress() }
                progress.values.forEach { byId[it.jobId] = it }
                byId.values.sortedBy { it.jobId } to queued
            }.collect { (jobs, queued) ->
                updateState { state ->
                    val alive = jobs.mapTo(HashSet()) { it.jobId }
                    val history = state.speedHistory
                        .filterKeys { it in alive }
                        .toMutableMap()
                    jobs.forEach { job ->
                        if (job.status == JobStatus.RUNNING && job.speedBytesPerSec > 0f) {
                            history[job.jobId] = (history[job.jobId].orEmpty() + job.speedBytesPerSec).takeLast(60)
                        }
                    }
                    state.copy(jobs = jobs, queued = queued, speedHistory = history)
                }
            }
        }
    }

    private fun observeSharedUrls() {
        viewModelScope.launch {
            shareRepository.pending.collect { pending ->
                val text = pending?.content?.text ?: return@collect
                val url = firstUrl(text) ?: return@collect
                shareRepository.discard()
                prefillAndAnalyze(url)
            }
        }
    }

    private fun prefillAndAnalyze(url: String) {
        updateState { it.copy(url = url, error = null, inputMode = InputMode.Single) }
        onAnalyze()
    }

    private fun prefill(url: String, qualityId: String) {
        val quality = Quality.fromId(qualityId)
        updateState {
            it.copy(
                url = url,
                quality = quality,
                inputMode = InputMode.Single,
                error = null,
                phase = AnalysisPhase.Idle,
                meta = null,
                duplicate = null,
            )
        }
        onAnalyze()
    }

    private fun onUrlChange(value: String) = updateState {
        it.copy(url = value, error = null)
    }

    private fun onQualityChange(quality: Quality) {
        updateState { it.copy(quality = quality) }
        // Persist the pick as the default for the next session, matching the old app.
        preferences.setDefaultQuality(quality.id)
    }

    private fun onAnalyze() {
        val url = currentState.url.trim()
        if (url.isEmpty()) return
        // TikTok photo/slideshow posts must use Image quality — auto-select it.
        val quality = if (isTikTokPhotoUrl(url)) Quality.IMAGE else currentState.quality
        updateState {
            it.copy(
                phase = AnalysisPhase.Probing,
                error = null,
                meta = null,
                duplicate = null,
                quality = quality,
            )
        }
        viewModelScope.launch {
            val cookies = runCatching {
                CookieResolver.resolveCookies(app, preferences, url, "probe-${System.currentTimeMillis()}")
            }.getOrNull()
            runCatching { repository.probe(url, cookies?.first) }
                .onSuccess { meta ->
                    val duplicate = meta.id?.let { id ->
                        withContext(ioDispatcher) { findDuplicate(id) }
                    }
                    updateState {
                        it.copy(
                            phase = AnalysisPhase.Ready,
                            meta = meta,
                            duplicate = duplicate,
                        )
                    }
                }
                .onFailure { e ->
                    val friendly = analyzeErrorText(e, url)
                    Log.w(TAG, "Analyze failed for $url", e)
                    updateState {
                        it.copy(
                            phase = AnalysisPhase.Failure,
                            error = friendly,
                        )
                    }
                }
            if (cookies?.second == true) {
                runCatching { File(cookies.first).delete() }
            }
        }
    }

    /** The message shown for a failed probe, with login-gated sites pointed at Settings. */
    private fun analyzeErrorText(e: Throwable, url: String): String {
        val raw = e.message ?: "Analyze failed"
        val platform = platformForVideoUrl(url)?.name
        return if (platform != null && isLoginGateMessage(raw)) loginRequiredMessage(platform) else raw
    }

    private fun onAnalyzeBatch() {
        val urls = batchUrls(currentState.batchInput)
        if (urls.isEmpty()) return
        val items = urls.map {
            BatchItem(id = UUID.randomUUID().toString(), url = it, phase = AnalysisPhase.Probing)
        }
        updateState { it.copy(batchItems = items, error = null) }
        viewModelScope.launch {
            // Sequential on purpose: each probe is a full yt-dlp run, and a batch should
            // not put a dozen of them on the engine at once.
            for (item in items) {
                val cookies = runCatching {
                    CookieResolver.resolveCookies(app, preferences, item.url, "batch-${item.id}")
                }.getOrNull()
                try {
                    val meta = repository.probe(item.url, cookies?.first)
                    val duplicate = meta.id?.let { id ->
                        withContext(ioDispatcher) { findDuplicate(id) }
                    }
                    updateBatchItem(item.id) {
                        it.copy(phase = AnalysisPhase.Ready, meta = meta, duplicate = duplicate)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Batch analyze failed for ${item.url}", e)
                    updateBatchItem(item.id) {
                        it.copy(phase = AnalysisPhase.Failure, error = analyzeErrorText(e, item.url))
                    }
                } finally {
                    if (cookies?.second == true) {
                        runCatching { File(cookies.first).delete() }
                    }
                }
            }
        }
    }

    private fun updateBatchItem(id: String, transform: (BatchItem) -> BatchItem) = updateState { state ->
        state.copy(batchItems = state.batchItems.map { if (it.id == id) transform(it) else it })
    }

    /** Every link in the field, in order, without duplicates or trailing punctuation. */
    private fun batchUrls(text: String): List<String> =
        URL_REGEX.findAll(text)
            .map { it.value.trimEnd(',', ';', '"', '\'') }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()

    private fun onPluckBatchItem(id: String) {
        val item = currentState.batchItems.firstOrNull { it.id == id } ?: return
        if (item.phase != AnalysisPhase.Ready || item.plucked) return
        if (item.duplicate != null) {
            markBatchPlucked(id)
            return
        }
        startDownload(item.url, batchQuality(item.url))
        markBatchPlucked(id)
    }

    private fun onPluckBatchAll() {
        val ready = currentState.batchItems.filter { it.phase == AnalysisPhase.Ready && !it.plucked }
        if (ready.isEmpty()) return
        var skipped = 0
        for (item in ready) {
            if (item.duplicate != null) {
                skipped++
                markBatchPlucked(item.id)
                continue
            }
            startDownload(item.url, batchQuality(item.url))
            markBatchPlucked(item.id)
        }
        if (skipped > 0) sendEffect(PluckEffect.ShowMessage("Skipped $skipped already downloaded"))
    }

    /** Photo posts need Image quality; unlike the single flow this never changes the global pick. */
    private fun batchQuality(url: String): Quality =
        if (isTikTokPhotoUrl(url)) Quality.IMAGE else currentState.quality

    /** Marks one batch link handed off; when the last one is, the field empties. */
    private fun markBatchPlucked(id: String) {
        updateState { state ->
            val items = state.batchItems.map { if (it.id == id) it.copy(plucked = true) else it }
            if (items.isNotEmpty() && items.all { it.plucked }) {
                state.copy(batchItems = emptyList(), batchInput = "")
            } else {
                state.copy(batchItems = items)
            }
        }
    }

    private fun onDownload() {
        val state = currentState
        val url = state.url.trim()
        if (url.isEmpty()) {
            updateState { it.copy(error = "Enter a URL first") }
            return
        }
        if (state.duplicate != null) {
            sendEffect(PluckEffect.ShowMessage("Skipped: already downloaded"))
            return
        }
        val quality = resolveQuality(url, state.quality)
        startDownload(url, quality)
        updateState { it.handedOff() }
    }

    private fun onDownloadAnyway() {
        val state = currentState
        val url = state.url.trim()
        if (url.isEmpty()) return
        val quality = resolveQuality(url, state.quality)
        startDownload(url, quality)
        updateState { it.handedOff() }
    }

    private fun onAddToQueue() {
        val state = currentState
        val url = state.url.trim()
        if (url.isEmpty()) {
            updateState { it.copy(error = "Enter a URL first") }
            return
        }
        val quality = resolveQuality(url, state.quality)
        val item = QueuedItem(
            itemId = "queue-${System.currentTimeMillis()}",
            url = url,
            quality = quality,
            title = state.meta?.title ?: url,
            thumbnailUrl = state.meta?.thumbnailUrl,
            addedAt = System.currentTimeMillis(),
            videoId = state.meta?.id,
        )
        QueueStore.add(app, item)
        updateState { it.handedOff() }
    }

    private fun onStartQueued(item: QueuedItem) {
        viewModelScope.launch {
            val videoId = item.videoId
            if (videoId != null) {
                val duplicate = withContext(ioDispatcher) { findDuplicate(videoId) }
                if (duplicate != null) {
                    pendingDuplicateAction = { skip ->
                        if (!skip) {
                            QueueStore.remove(app, item.itemId)
                            startDownload(item.url, item.quality)
                        }
                    }
                    updateState { it.copy(duplicatePrompt = DuplicatePrompt(1, duplicate.title)) }
                    return@launch
                }
            }
            QueueStore.remove(app, item.itemId)
            startDownload(item.url, item.quality)
        }
    }

    private fun onStartAllQueued() {
        val items = QueueStore.items.value
        if (items.isEmpty()) return
        viewModelScope.launch {
            var duplicates = 0
            for (item in items) {
                val id = item.videoId ?: continue
                if (withContext(ioDispatcher) { findDuplicate(id) } != null) duplicates++
            }
            if (duplicates == 0) {
                startQueuedAll(items, skipDuplicates = false)
                return@launch
            }
            pendingDuplicateAction = { skip -> startQueuedAll(items, skipDuplicates = skip) }
            updateState { it.copy(duplicatePrompt = DuplicatePrompt(duplicates, null)) }
        }
    }

    private fun startQueuedAll(items: List<QueuedItem>, skipDuplicates: Boolean) {
        viewModelScope.launch {
            var skipped = 0
            for (item in items) {
                if (skipDuplicates) {
                    val duplicate = item.videoId?.let { id ->
                        withContext(ioDispatcher) { findDuplicate(id) }
                    }
                    if (duplicate != null) {
                        skipped++
                        continue
                    }
                }
                QueueStore.remove(app, item.itemId)
                startDownload(item.url, item.quality)
            }
            if (skipped > 0) {
                sendEffect(PluckEffect.ShowMessage("Skipped $skipped already downloaded"))
            }
        }
    }

    private fun confirmDuplicate(skipDuplicates: Boolean) {
        val action = pendingDuplicateAction ?: return
        pendingDuplicateAction = null
        updateState { it.copy(duplicatePrompt = null) }
        action(skipDuplicates)
    }

    private fun onDismiss(jobId: String) {
        repository.clear(jobId)
        ActiveJobStore.remove(app, jobId)
        updateState { if (it.detailJobId == jobId) it.copy(detailJobId = null) else it }
        refreshParked()
    }

    private fun onQueueForLater(job: DownloadProgress) {
        repository.clear(job.jobId)
        ActiveJobStore.remove(app, job.jobId)
        val item = QueuedItem(
            itemId = "queue-${System.currentTimeMillis()}",
            url = job.url,
            quality = retryQuality(job),
            title = job.title,
            thumbnailUrl = null,
            addedAt = System.currentTimeMillis(),
        )
        QueueStore.add(app, item)
    }

    private fun refreshParked() {
        restored.value = ActiveJobStore.recoverable(app)
    }

    private fun findDuplicate(id: String): DuplicateMatch? =
        DuplicateGuard.find(id, DownloadLedger.current(app), HistoryStore.displayNames(app))

    /**
     * Photo posts require Image quality. Enforce it even if the user bypassed Analyze.
     */
    private fun resolveQuality(url: String, current: Quality): Quality =
        if (isTikTokPhotoUrl(url) && !current.isImage) {
            updateState { it.copy(quality = Quality.IMAGE) }
            Quality.IMAGE
        } else {
            current
        }

    private fun startDownload(url: String, quality: Quality) {
        // A pluck-all loop can start several jobs inside one millisecond, and the
        // service keys jobs by id, so the timestamp alone is not unique enough.
        val jobId = "job-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}"
        val intent = DownloadService.startIntent(app, jobId, url, quality, destDir = null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(intent)
        } else {
            app.startService(intent)
        }
    }

    private fun sendControlAction(jobId: String, action: String) {
        val intent = Intent(app, DownloadService::class.java).apply {
            this.action = action
            putExtra(DownloadService.EXTRA_JOB_ID, jobId)
        }
        runCatching { ContextCompat.startForegroundService(app, intent) }
            .onFailure {
                refreshParked()
                sendEffect(PluckEffect.ShowMessage("Could not reach the downloader"))
            }
    }

    private fun sendStartAction(jobId: String, action: String) {
        val intent = Intent(app, DownloadService::class.java).apply {
            this.action = action
            putExtra(DownloadService.EXTRA_JOB_ID, jobId)
        }
        runCatching { ContextCompat.startForegroundService(app, intent) }
            .onFailure {
                refreshParked()
                sendEffect(PluckEffect.ShowMessage("Could not reach the downloader"))
            }
        refreshParked()
    }

    private fun firstUrl(text: String): String? = URL_REGEX.find(text)?.value

    companion object {
        private const val TAG = "PluckViewModel"
        private val URL_REGEX = Regex("""https?://\S+""")
    }
}
