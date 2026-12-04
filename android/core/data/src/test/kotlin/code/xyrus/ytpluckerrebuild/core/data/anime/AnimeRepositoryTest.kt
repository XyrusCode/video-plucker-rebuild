package code.xyrus.ytpluckerrebuild.core.data.anime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimeRepositoryTest {

    @Test
    fun defaultRepositoryExposesAllSourcesIncludingDisabledAllAnime() {
        val repo = DefaultAnimeRepository(emptyMap())

        val sources = repo.sources()

        assertEquals(AnimeSite.entries, sources)
        assertTrue(sources.contains(AnimeSite.ALL_ANIME))
        assertEquals("AllAnime (broken)", AnimeSite.ALL_ANIME.label)
        assertFalse(AnimeSite.ALL_ANIME == AnimeSite.ANIME_PAHE)
    }

    @Test
    fun allAnimeIsPresentButMarkedBrokenByLabel() {
        val allAnime = AnimeSite.entries.first { it.id == "allanime" }

        assertEquals(AnimeSite.ALL_ANIME, allAnime)
        assertTrue(allAnime.label.contains("broken", ignoreCase = true))
    }
}
