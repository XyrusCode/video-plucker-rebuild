package code.xyrus.ytpluckerrebuild

import android.app.Application
import android.util.Log
import code.xyrus.ytpluckerrebuild.core.data.service.DownloadNotifications
import code.xyrus.ytpluckerrebuild.core.domain.UpdateRepository
import code.xyrus.ytpluckerrebuild.core.engine.EngineFetcher
import code.xyrus.ytpluckerrebuild.core.engine.EngineManager
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.context.startKoin
class VideoPluckerApplication : Application(), KoinComponent {

    /**
     * Download-engine preparation state. The payload zips (python + ffmpeg, ~49 MB) are
     * fetched on first launch and unzipped once, both with progress. Warm launches do no
     * work and land on [EngineState.Ready] without emitting any [EngineState.Preparing]
     * below 1f, so the overlay never flashes.
     */
    sealed interface EngineState {
        /** Real prep work in flight; [progress] is 0..1 across the whole prep. */
        data class Preparing(val progress: Float) : EngineState
        data object Ready : EngineState
        data class Failed(val message: String) : EngineState
    }

    private val _engineState = MutableStateFlow<EngineState>(EngineState.Ready)
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val engineFetcher: EngineFetcher by inject()
    private val updateRepository: UpdateRepository by inject()

    /** Re-run engine prep after a failure (partial files are re-copied by size check). */
    fun retryEngine() = launchEnginePrep()

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@VideoPluckerApplication)
            modules(appModule)
        }
        DownloadNotifications.createChannel(this)
        launchEnginePrep()
        engineScope.launch {
            runCatching { updateRepository.availableUpdate(BuildConfig.VERSION_NAME) }
                .onFailure { Log.w(TAG, "Update check skipped", it) }
        }
    }

    /**
     * Prepares the download engine: fetches payloads, unzips python then ffmpeg, and
     * self-updates yt-dlp. The 0.30/0.70 split mirrors the byte share of each module's
     * unzip (python ~14 MB zip, ffmpeg ~36 MB zip).
     */
    private fun launchEnginePrep() {
        engineScope.launch {
            try {
                val payloads = engineFetcher.ensurePayloads { p ->
                    _engineState.value = EngineState.Preparing(p * FETCH_WEIGHT)
                }
                val baseDir = noBackupFilesDir
                YoutubeDL.init(
                    this@VideoPluckerApplication,
                    payloads.python,
                    payloads.ffmpeg,
                ) { p ->
                    _engineState.value =
                        EngineState.Preparing(FETCH_WEIGHT + p * (PYTHON_WEIGHT * (1 - FETCH_WEIGHT)))
                }
                FFmpeg.init(
                    payloads.ffmpeg,
                    FFmpeg.packageDir(baseDir),
                ) { p ->
                    _engineState.value = EngineState.Preparing(
                        FETCH_WEIGHT + PYTHON_WEIGHT * (1 - FETCH_WEIGHT) +
                            p * FFMPEG_WEIGHT * (1 - FETCH_WEIGHT),
                    )
                }
                // Extractor fixes (VK follower-only) live as a yt-dlp plugin in assets.
                EngineManager.configurePlugins(this@VideoPluckerApplication)
                _engineState.value = EngineState.Ready
                runCatching { YoutubeDL.updateYoutubeDL(this@VideoPluckerApplication) }
                    .onFailure { Log.w(TAG, "yt-dlp self-update skipped", it) }
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                _engineState.value = EngineState.Failed(
                    e.message ?: e.cause?.message ?: "Engine initialization failed",
                )
                Log.e(TAG, "Failed to initialize yt-dlp/ffmpeg", e)
            }
        }
    }

    companion object {
        private const val TAG = "VideoPluckerApp"

        /**
         * Share of the prep bar given to each phase, so the bar advances smoothly instead of
         * jumping as each stage reports its own 0..1. Roughly tracks wall-clock cost:
         * fetch ~49 MB, python unzip ~14 MB, ffmpeg unzip ~36 MB.
         */
        private const val FETCH_WEIGHT = 0.45f
        private const val PYTHON_WEIGHT = 0.20f
        private const val FFMPEG_WEIGHT = 0.35f
    }
}
