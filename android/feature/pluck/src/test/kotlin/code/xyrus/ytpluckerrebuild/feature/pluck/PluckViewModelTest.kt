package code.xyrus.ytpluckerrebuild.feature.pluck

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import code.xyrus.ytpluckerrebuild.core.data.download.QueueStore
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.DownloadRepository
import code.xyrus.ytpluckerrebuild.core.domain.PendingShare
import code.xyrus.ytpluckerrebuild.core.domain.ShareRepository
import code.xyrus.ytpluckerrebuild.core.domain.SharedContent
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.VideoMeta
import code.xyrus.ytpluckerrebuild.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PluckViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        QueueStore.save(app, emptyList())
    }

    @Test
    fun initialStateUsesSavedDefaultQuality() = runTest {
        val preferences = AppPreferences(app)
        preferences.setDefaultQuality(Quality.P1080.id)

        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        assertEquals(Quality.P1080, vm.state.value.quality)
    }

    @Test
    fun urlChangedUpdatesStateAndClearsError() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onEvent(PluckEvent.UrlChanged("https://x.com/video/1"))

        assertEquals("https://x.com/video/1", vm.state.value.url)
        assertNull(vm.state.value.error)
    }

    @Test
    fun qualitySelectedUpdatesStateAndPersistsDefault() = runTest {
        val preferences = AppPreferences(app)
        val vm = createViewModel(preferences = preferences)
        advanceUntilIdle()

        vm.onEvent(PluckEvent.QualitySelected(Quality.P720))

        assertEquals(Quality.P720, vm.state.value.quality)
        assertEquals(Quality.P720.id, preferences.defaultQuality.value)
    }

    @Test
    fun analyzeWithBlankUrlDoesNothing() = runTest {
        val repo = FakeDownloadRepository()
        val vm = createViewModel(repository = repo)
        advanceUntilIdle()

        vm.onEvent(PluckEvent.Analyze)
        advanceUntilIdle()

        assertEquals(0, repo.probeCalls)
        assertEquals(AnalysisPhase.Idle, vm.state.value.phase)
    }

    @Test
    fun analyzeSuccessPopulatesMeta() = runTest {
        val repo = FakeDownloadRepository(
            probeResult = Result.success(
                VideoMeta(
                    title = "Test video",
                    thumbnailUrl = "https://img.test/thumb.jpg",
                    durationSeconds = 90,
                    uploader = "tester",
                    source = "Youtube",
                    availableHeights = listOf(720, 1080),
                    id = "abc123",
                ),
            ),
        )
        val vm = createViewModel(repository = repo)
        advanceUntilIdle()

        vm.onEvent(PluckEvent.UrlChanged("https://www.youtube.com/watch?v=abc123"))
        vm.onEvent(PluckEvent.Analyze)
        advanceUntilIdle()

        assertEquals(AnalysisPhase.Ready, vm.state.value.phase)
        assertEquals("Test video", vm.state.value.meta?.title)
        assertNull(vm.state.value.error)
    }

    @Test
    fun analyzeFailureMapsLoginGateToFriendlyMessage() = runTest {
        val repo = FakeDownloadRepository(
            probeResult = Result.failure(RuntimeException("HTTP Error 401: Unauthorized")),
        )
        val vm = createViewModel(repository = repo)
        advanceUntilIdle()

        vm.onEvent(PluckEvent.UrlChanged("https://x.com/user/status/1"))
        vm.onEvent(PluckEvent.Analyze)
        advanceUntilIdle()

        assertEquals(AnalysisPhase.Failure, vm.state.value.phase)
        assertTrue(vm.state.value.error?.contains("X / Twitter") == true)
    }

    @Test
    fun startDownloadWithEmptyUrlSetsError() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onEvent(PluckEvent.StartDownload)

        assertEquals("Enter a URL first", vm.state.value.error)
    }

    @Test
    fun addToQueueClearsForm() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onEvent(PluckEvent.UrlChanged("https://www.youtube.com/watch?v=abc123"))
        vm.onEvent(PluckEvent.AddToQueue)
        advanceUntilIdle()

        assertEquals("", vm.state.value.url)
        assertEquals(AnalysisPhase.Idle, vm.state.value.phase)
        assertTrue(vm.state.value.queued.any { it.url == "https://www.youtube.com/watch?v=abc123" })
    }

    @Test
    fun sharedUrlPrefillsAndAnalyzes() = runTest {
        val repo = FakeDownloadRepository(
            probeResult = Result.success(
                VideoMeta(
                    title = "Shared",
                    thumbnailUrl = null,
                    durationSeconds = null,
                    uploader = null,
                    source = "Youtube",
                    availableHeights = emptyList(),
                    id = "vid1",
                ),
            ),
        )
        val share = FakeShareRepository()
        val vm = createViewModel(repository = repo, shareRepository = share)
        advanceUntilIdle()

        share.offer(SharedContent(text = "Check this https://www.youtube.com/watch?v=vid1"))
        advanceUntilIdle()

        assertEquals("https://www.youtube.com/watch?v=vid1", vm.state.value.url)
        assertEquals(AnalysisPhase.Ready, vm.state.value.phase)
        assertEquals("Shared", vm.state.value.meta?.title)
        assertEquals(1, repo.probeCalls)
        assertNull(share.pending.value)
    }

    @Test
    fun batchAnalyzePopulatesEveryItem() = runTest {
        val repo = FakeDownloadRepository(
            probeResult = Result.success(
                VideoMeta(
                    title = "Batch video",
                    thumbnailUrl = null,
                    durationSeconds = 30,
                    uploader = null,
                    source = "Youtube",
                    availableHeights = listOf(720),
                    id = "batch1",
                ),
            ),
        )
        val vm = createViewModel(repository = repo)
        advanceUntilIdle()

        vm.onEvent(PluckEvent.SelectInputMode(InputMode.Batch))
        vm.onEvent(
            PluckEvent.BatchInputChanged(
                "https://www.youtube.com/watch?v=abc123\nhttps://x.com/user/status/2",
            ),
        )
        vm.onEvent(PluckEvent.AnalyzeBatch)
        advanceUntilIdle()

        assertEquals(2, vm.state.value.batchItems.size)
        assertTrue(vm.state.value.batchItems.all { it.phase == AnalysisPhase.Ready })
        assertEquals(2, repo.probeCalls)
    }

    @Test
    fun removingABatchItemKeepsTheInput() = runTest {
        val repo = FakeDownloadRepository(
            probeResult = Result.success(
                VideoMeta(
                    title = "Batch video",
                    thumbnailUrl = null,
                    durationSeconds = null,
                    uploader = null,
                    source = "Youtube",
                    availableHeights = emptyList(),
                    id = "batch1",
                ),
            ),
        )
        val vm = createViewModel(repository = repo)
        advanceUntilIdle()
        vm.onEvent(PluckEvent.SelectInputMode(InputMode.Batch))
        vm.onEvent(PluckEvent.BatchInputChanged("https://www.youtube.com/watch?v=abc123"))
        vm.onEvent(PluckEvent.AnalyzeBatch)
        advanceUntilIdle()

        vm.onEvent(PluckEvent.RemoveBatchItem(vm.state.value.batchItems.first().id))

        assertTrue(vm.state.value.batchItems.isEmpty())
        assertTrue(vm.state.value.batchInput.isNotBlank())
    }

    private fun createViewModel(
        repository: FakeDownloadRepository = FakeDownloadRepository(),
        preferences: AppPreferences = AppPreferences(app),
        shareRepository: FakeShareRepository = FakeShareRepository(),
    ): PluckViewModel = PluckViewModel(
        app = app,
        repository = repository,
        preferences = preferences,
        shareRepository = shareRepository,
        ioDispatcher = mainDispatcherRule.testDispatcher,
    )
}

private class FakeDownloadRepository(
    private val probeResult: Result<VideoMeta> = Result.failure(IllegalStateException("no probe result")),
) : DownloadRepository {
    private val _progress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    override val progress: StateFlow<Map<String, DownloadProgress>> = _progress.asStateFlow()

    var probeCalls: Int = 0

    override suspend fun probe(url: String, cookiesPath: String?): VideoMeta {
        probeCalls++
        return probeResult.getOrThrow()
    }

    override fun publish(progress: DownloadProgress) {
        _progress.value = _progress.value + (progress.jobId to progress)
    }

    override fun clear(jobId: String) {
        _progress.value = _progress.value - jobId
    }
}

private class FakeShareRepository : ShareRepository {
    private val _pending = MutableStateFlow<PendingShare?>(null)
    override val pending: StateFlow<PendingShare?> = _pending.asStateFlow()

    override suspend fun offer(content: SharedContent) {
        _pending.value = PendingShare(id = 1L, content = content)
    }

    override suspend fun assign(sessionId: String, serverId: String?) = Unit

    override suspend fun take(sessionId: String): SharedContent? = null

    override suspend fun discard() {
        _pending.value = null
    }
}
