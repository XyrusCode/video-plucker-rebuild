package code.xyrus.ytpluckerrebuild.feature.anime

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeRepository
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSearchResult
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSite
import code.xyrus.ytpluckerrebuild.core.data.anime.Episode
import code.xyrus.ytpluckerrebuild.core.data.anime.Season
import code.xyrus.ytpluckerrebuild.core.data.anime.SeriesDetail
import code.xyrus.ytpluckerrebuild.core.data.anime.StreamOption
import code.xyrus.ytpluckerrebuild.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AnimeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun searchLoadsResultsForSelectedSource() = runTest {
        val repo = FakeAnimeRepository(
            searchResults = listOf(result(id = "s1", title = "Naruto")),
        )
        val vm = AnimeViewModel(app, repo, mainDispatcherRule.testDispatcher)

        vm.onEvent(AnimeEvent.QueryChanged("naruto"))
        vm.onEvent(AnimeEvent.Search)
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.isSearching)
        assertNull(state.searchError)
        assertEquals(listOf("s1"), state.results.map { it.id })
        assertEquals("naruto", repo.lastQuery)
        assertEquals(AnimeSite.ANIME_PAHE, repo.lastSearchSite)
    }

    @Test
    fun selectAnimeLoadsEpisodes() = runTest {
        val detail = SeriesDetail(
            id = "s1",
            title = "Naruto",
            kind = "series",
            seasons = listOf(
                Season(
                    number = 1,
                    episodes = listOf(
                        Episode(number = "1", id = "ep1", title = "Enter Naruto"),
                        Episode(number = "2", id = "ep2", title = "The Test"),
                    ),
                ),
            ),
        )
        val repo = FakeAnimeRepository(detail = detail)
        val vm = AnimeViewModel(app, repo, mainDispatcherRule.testDispatcher)

        vm.onEvent(AnimeEvent.SelectAnime(result(id = "s1", title = "Naruto")))
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.isLoadingDetail)
        assertEquals(2, state.episodes.size)
        assertEquals("ep1", state.episodes.first().id)
    }

    @Test
    fun downloadEpisodeResolvesStreamAndDispatches() = runTest {
        val detail = SeriesDetail(
            id = "s1",
            title = "Naruto",
            kind = "series",
            seasons = listOf(
                Season(
                    number = 1,
                    episodes = listOf(Episode(number = "1", id = "ep1", title = "Enter Naruto")),
                ),
            ),
        )
        val repo = FakeAnimeRepository(
            detail = detail,
            streams = listOf(
                StreamOption(
                    height = 720,
                    url = "https://cdn.example.com/ep1.m3u8",
                    isHls = true,
                    referer = "https://example.com",
                    headers = mapOf("Referer" to "https://example.com"),
                ),
            ),
        )
        val vm = AnimeViewModel(app, repo, mainDispatcherRule.testDispatcher)
        val effects = mutableListOf<AnimeEffect>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.effect.collect { effects += it }
        }

        vm.onEvent(AnimeEvent.SelectAnime(result(id = "s1", title = "Naruto")))
        advanceUntilIdle()
        vm.onEvent(AnimeEvent.DownloadEpisode(0))
        advanceUntilIdle()

        val state = vm.state.value
        assertNull(state.resolvingEpisodeIndex)
        assertNull(state.actionError)
        assertEquals(1, repo.resolveCalls)
        assertTrue(effects.any { it is AnimeEffect.ShowMessage && it.message.contains("Downloading Naruto - Ep 1") })
        job.cancel()
    }

    @Test
    fun allAnimeSourceCannotBeSelected() = runTest {
        val vm = AnimeViewModel(app, FakeAnimeRepository(), mainDispatcherRule.testDispatcher)

        vm.onEvent(AnimeEvent.SelectSource(AnimeSite.ALL_ANIME))

        assertEquals(AnimeSite.ANIME_PAHE, vm.state.value.selectedSource)
    }

    @Test
    fun searchErrorIsSurfaced() = runTest {
        val repo = FakeAnimeRepository(searchError = IllegalStateException("boom"))
        val vm = AnimeViewModel(app, repo, mainDispatcherRule.testDispatcher)

        vm.onEvent(AnimeEvent.QueryChanged("naruto"))
        vm.onEvent(AnimeEvent.Search)
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.isSearching)
        assertEquals("boom", state.searchError)
        assertTrue(state.results.isEmpty())
    }

    private fun result(id: String, title: String): AnimeSearchResult = AnimeSearchResult(
        id = id,
        title = title,
        poster = null,
        kind = "tv",
        site = AnimeSite.ANIME_PAHE,
    )
}

private class FakeAnimeRepository(
    private val searchResults: List<AnimeSearchResult> = emptyList(),
    private val detail: SeriesDetail = SeriesDetail(id = "", title = "", kind = "series", seasons = emptyList()),
    private val streams: List<StreamOption> = emptyList(),
    private val searchError: Throwable? = null,
) : AnimeRepository {
    var lastSearchSite: AnimeSite? = null
    var lastQuery: String? = null
    var resolveCalls: Int = 0

    override fun sources(): List<AnimeSite> = AnimeSite.entries

    override suspend fun search(site: AnimeSite, query: String, translation: String): List<AnimeSearchResult> {
        lastSearchSite = site
        lastQuery = query
        searchError?.let { throw it }
        return searchResults
    }

    override suspend fun detail(site: AnimeSite, id: String, translation: String): SeriesDetail = detail

    override suspend fun resolveStreams(
        site: AnimeSite,
        episode: Episode,
        showId: String,
        translation: String,
    ): List<StreamOption> {
        resolveCalls++
        return streams
    }
}
