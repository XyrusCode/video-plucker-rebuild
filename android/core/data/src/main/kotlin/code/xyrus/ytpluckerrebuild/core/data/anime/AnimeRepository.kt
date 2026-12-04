package code.xyrus.ytpluckerrebuild.core.data.anime

interface AnimeRepository {
    fun sources(): List<AnimeSite>
    suspend fun search(site: AnimeSite, query: String, translation: String = "sub"): List<AnimeSearchResult>
    suspend fun detail(site: AnimeSite, id: String, translation: String = "sub"): SeriesDetail
    suspend fun resolveStreams(site: AnimeSite, episode: Episode, showId: String, translation: String = "sub"): List<StreamOption>
}

class DefaultAnimeRepository(
    private val extractors: Map<AnimeSite, AnimeExtractor> = defaultExtractors(),
) : AnimeRepository {

    override fun sources(): List<AnimeSite> = AnimeSite.entries

    private fun extractor(site: AnimeSite): AnimeExtractor =
        extractors[site] ?: error("Unknown site: $site")

    override suspend fun search(site: AnimeSite, query: String, translation: String): List<AnimeSearchResult> =
        extractor(site).search(query, translation)

    override suspend fun detail(site: AnimeSite, id: String, translation: String): SeriesDetail =
        extractor(site).detail(id, translation)

    override suspend fun resolveStreams(
        site: AnimeSite,
        episode: Episode,
        showId: String,
        translation: String,
    ): List<StreamOption> = extractor(site).resolveStreams(episode, showId, translation)

    companion object {
        fun defaultExtractors(): Map<AnimeSite, AnimeExtractor> = mapOf(
            AnimeSite.ANIME_PAHE to AnimePaheClient(),
            AnimeSite.ANIKOTO to AnikotoClient(),
            AnimeSite.HI_ANIME to HiAnimeClient(),
            AnimeSite.HIANIME_FM to HiAnimeFmClient(),
            AnimeSite.ANIME_KAI to AnimeKaiClient(),
            AnimeSite.LUCIFER_DONGHUA to LuciferDonghuaClient(),
            AnimeSite.ANIME_HEAVEN to AnimeHeavenClient(),
            AnimeSite.ANIME_CUBE to AnimeCubeClient(),
            AnimeSite.ANIMEXIN to AnimeXinClient(),
            AnimeSite.ALL_ANIME to AllAnimeClient(),
        )
    }
}
