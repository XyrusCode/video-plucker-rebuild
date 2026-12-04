package code.xyrus.ytpluckerrebuild.feature.history

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import code.xyrus.ytpluckerrebuild.core.data.history.DownloadHistory
import code.xyrus.ytpluckerrebuild.core.data.history.HistoryEntry
import code.xyrus.ytpluckerrebuild.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HistoryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        DownloadHistory.clear(app)
    }

    @Test
    fun refreshLoadsLoggedEntriesNewestFirst() = runTest {
        DownloadHistory.record(app, entry(id = "h1", title = "First", downloadedAt = 100L))
        DownloadHistory.record(app, entry(id = "h2", title = "Second", downloadedAt = 200L))

        val vm = HistoryViewModel(app, mainDispatcherRule.testDispatcher)
        advanceUntilIdle()

        assertEquals(listOf("h2", "h1"), vm.state.value.items.map { it.entry.id })
        assertEquals(false, vm.state.value.loading)
    }

    @Test
    fun removeDropsEntryFromStateAndStore() = runTest {
        DownloadHistory.record(app, entry(id = "h1", title = "First"))
        DownloadHistory.record(app, entry(id = "h2", title = "Second"))
        val vm = HistoryViewModel(app, mainDispatcherRule.testDispatcher)
        advanceUntilIdle()

        vm.onEvent(HistoryEvent.Remove("h1"))
        advanceUntilIdle()

        assertEquals(listOf("h2"), vm.state.value.items.map { it.entry.id })
        assertEquals(listOf("h2"), DownloadHistory.current(app).map { it.id })
    }

    @Test
    fun clearEmptiesStateAndStore() = runTest {
        DownloadHistory.record(app, entry(id = "h1", title = "First"))
        val vm = HistoryViewModel(app, mainDispatcherRule.testDispatcher)
        advanceUntilIdle()

        vm.onEvent(HistoryEvent.Clear)
        advanceUntilIdle()

        assertTrue(vm.state.value.items.isEmpty())
        assertTrue(DownloadHistory.current(app).isEmpty())
    }

    @Test
    fun pluckAgainEmitsPrefillEffect() = runTest {
        val item = HistoryItem(
            entry = entry(id = "h1", title = "Video", url = "https://example.com/v", quality = "1080"),
            file = null,
        )
        val vm = HistoryViewModel(app, mainDispatcherRule.testDispatcher)
        advanceUntilIdle()

        val effects = mutableListOf<HistoryEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effect.collect { effects += it }
        }

        vm.onEvent(HistoryEvent.PluckAgain(item))
        advanceUntilIdle()

        assertEquals(
            listOf(HistoryEffect.PrefillPluck(url = "https://example.com/v", qualityId = "1080")),
            effects,
        )
        job.cancel()
    }

    @Test
    fun openSourceUrlEmitsOpenUrlEffect() = runTest {
        val vm = HistoryViewModel(app, mainDispatcherRule.testDispatcher)
        advanceUntilIdle()

        val effects = mutableListOf<HistoryEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effect.collect { effects += it }
        }

        vm.onEvent(HistoryEvent.OpenSourceUrl("https://example.com/watch"))
        advanceUntilIdle()

        assertEquals(listOf(HistoryEffect.OpenUrl("https://example.com/watch")), effects)
        job.cancel()
    }

    private fun entry(
        id: String,
        title: String,
        url: String? = "https://example.com/$id",
        quality: String = "best",
        downloadedAt: Long = 1_700_000_000_000L,
    ): HistoryEntry = HistoryEntry(
        id = id,
        url = url,
        videoId = id,
        title = title,
        platform = "YouTube",
        quality = quality,
        playlistMode = false,
        status = HistoryEntry.STATUS_COMPLETED,
        failureKind = null,
        fileName = null,
        sizeBytes = null,
        downloadedAt = downloadedAt,
    )
}
