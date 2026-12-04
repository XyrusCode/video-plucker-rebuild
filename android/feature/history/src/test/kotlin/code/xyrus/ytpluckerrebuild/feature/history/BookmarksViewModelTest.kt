package code.xyrus.ytpluckerrebuild.feature.history

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import code.xyrus.ytpluckerrebuild.core.domain.repository.BookmarkSnapshot
import code.xyrus.ytpluckerrebuild.core.domain.repository.BookmarksRepository
import code.xyrus.ytpluckerrebuild.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BookmarksViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private lateinit var preferences: AppPreferences

    @Before
    fun setUp() {
        preferences = AppPreferences(app)
        // Ensure a clean slate for cookie/login state used by connectedSites().
        BookmarkSite.entries.forEach { site ->
            preferences.clearCookies(site.key)
            preferences.clearCookieFilePath(site.key)
        }
    }

    @Test
    fun refreshWithNoConnectedSitesShowsNoCredentials() = runTest {
        val repo = FakeBookmarksRepository()
        val vm = BookmarksViewModel(app, preferences, repo, mainDispatcherRule.testDispatcher)

        vm.onEvent(BookmarksEvent.Refresh)
        advanceUntilIdle()

        assertTrue(vm.state.value.noCredentials)
        assertTrue(vm.state.value.items.isEmpty())
        assertEquals(0, repo.fetchCalls)
    }

    @Test
    fun refreshLoadsConnectedSiteItems() = runTest {
        preferences.setCookies("youtube", "SAPISID=abc")
        val items = listOf(bookmark(id = "v1", site = BookmarkSite.YOUTUBE, title = "One"))
        val repo = FakeBookmarksRepository(snapshot = BookmarkSnapshot(items = items))
        val vm = BookmarksViewModel(app, preferences, repo, mainDispatcherRule.testDispatcher)

        vm.onEvent(BookmarksEvent.Refresh)
        advanceUntilIdle()

        assertFalse(vm.state.value.loading)
        assertEquals(listOf("v1"), vm.state.value.items.map { it.id })
        assertEquals(1, repo.fetchCalls)
    }

    @Test
    fun selectFilterShowsOnlyMatchingSite() = runTest {
        preferences.setCookies("youtube", "SAPISID=abc")
        preferences.setCookies("twitter", "auth_token=x; ct0=y")
        val items = listOf(
            bookmark(id = "v1", site = BookmarkSite.YOUTUBE, title = "YT"),
            bookmark(id = "t1", site = BookmarkSite.TWITTER, title = "X"),
        )
        val repo = FakeBookmarksRepository(snapshot = BookmarkSnapshot(items = items))
        val vm = BookmarksViewModel(app, preferences, repo, mainDispatcherRule.testDispatcher)
        vm.onEvent(BookmarksEvent.Refresh)
        advanceUntilIdle()

        vm.onEvent(BookmarksEvent.SelectFilter(BookmarkFilter.TWITTER))

        assertEquals(BookmarkFilter.TWITTER, vm.state.value.filter)
        assertEquals(listOf("t1"), vm.state.value.items.map { it.id })
    }

    @Test
    fun queueAddsNotice() = runTest {
        val repo = FakeBookmarksRepository()
        val vm = BookmarksViewModel(app, preferences, repo, mainDispatcherRule.testDispatcher)

        vm.onEvent(BookmarksEvent.Queue(bookmark(id = "v1", site = BookmarkSite.YOUTUBE, title = "A video")))

        assertEquals("Queued \"A video\"", vm.state.value.notice)
    }

    private fun bookmark(
        id: String,
        site: BookmarkSite,
        title: String,
    ): BookmarkItem = BookmarkItem(
        id = id,
        site = site,
        url = "https://example.com/$id",
        title = title,
    )

    private class FakeBookmarksRepository(
        private val snapshot: BookmarkSnapshot = BookmarkSnapshot(),
        private val youtubeLists: Result<List<BookmarkList>> = Result.success(emptyList()),
    ) : BookmarksRepository {
        var fetchCalls: Int = 0

        override suspend fun fetch(sites: Set<BookmarkSite>, youtubeListId: String): BookmarkSnapshot {
            fetchCalls++
            return snapshot
        }

        override suspend fun youtubeLists(): Result<List<BookmarkList>> = youtubeLists
    }
}
