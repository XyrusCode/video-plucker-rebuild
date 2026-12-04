package code.xyrus.ytpluckerrebuild.core.data.anime

enum class AnimeSite(val label: String, val id: String) {
    ANIME_PAHE("AnimePahe", "animepahe"),
    ANIKOTO("Anikoto", "anikoto"),
    HI_ANIME("HiAnime", "hianime"),
    HIANIME_FM("HiAnime (FM)", "hianime_fm"),
    ANIME_KAI("AnimeKai", "animekai"),
    LUCIFER_DONGHUA("LuciferDonghua", "luciferdonghua"),
    ANIME_HEAVEN("AnimeHeaven", "animeheaven"),
    ANIME_CUBE("AnimeCube", "animecube"),
    ANIMEXIN("AnimeXin", "animexin"),
    ALLANIME("AllAnime (broken)", "allanime"),
}

data class AnimeSearchResult(
    val id: String,
    val title: String,
    val poster: String?,
    val kind: String,
    val site: AnimeSite,
)

data class Episode(
    val number: String,
    val id: String,
    val title: String?,
)

data class Season(val number: Int, val episodes: List<Episode>)

data class SeriesDetail(
    val id: String,
    val title: String,
    val kind: String,
    val seasons: List<Season>,
)

data class StreamOption(
    val height: Int?,
    val url: String,
    val isHls: Boolean,
    val referer: String?,
    val headers: Map<String, String>,
)

interface AnimeExtractor {
    suspend fun search(query: String, translation: String): List<AnimeSearchResult>
    suspend fun detail(id: String, translation: String): SeriesDetail
    suspend fun resolveStreams(episode: Episode, showId: String, translation: String): List<StreamOption>
}
