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
        assertTrue(sources.contains(AnimeSite.ALLANIME))
        assertEquals("AllAnime (broken)", AnimeSite.ALLANIME.label)
        assertFalse(AnimeSite.ALLANIME == AnimeSite.ANIME_PAHE)
    }

    @Test
    fun allAnimeIsPresentButMarkedBrokenByLabel() {
        val allAnime = AnimeSite.entries.first { it.id == "allanime" }

        assertEquals(AnimeSite.ALLANIME, allAnime)
        assertTrue(allAnime.label.contains("broken", ignoreCase = true))
    }
}
