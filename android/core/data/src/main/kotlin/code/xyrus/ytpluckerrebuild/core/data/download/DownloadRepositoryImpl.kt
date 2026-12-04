package code.xyrus.ytpluckerrebuild.core.data.download

import code.xyrus.ytpluckerrebuild.core.domain.DownloadRepository
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.VideoMeta
import code.xyrus.ytpluckerrebuild.core.engine.EngineManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
/**
 * Process-wide holder for download progress. The foreground service publishes progress via
 * [publish]; ViewModels observe [progress]. Bound as a Koin single so the flow outlives any
 * Activity/ViewModel.
 */
class DownloadRepositoryImpl(
    private val engine: EngineManager,
) : DownloadRepository {

    private val _progress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    override val progress: StateFlow<Map<String, DownloadProgress>> = _progress.asStateFlow()

    override suspend fun probe(url: String, cookiesPath: String?): VideoMeta = engine.probe(url, cookiesPath)

    override fun publish(progress: DownloadProgress) {
        _progress.update { it + (progress.jobId to progress) }
    }

    override fun clear(jobId: String) {
        _progress.update { it - jobId }
    }
}
