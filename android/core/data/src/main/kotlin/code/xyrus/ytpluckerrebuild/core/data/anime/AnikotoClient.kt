package code.xyrus.ytpluckerrebuild.core.data.anime

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Anikoto API + MegaPlay extractor.
 * Uses AniList for search, Anikoto/MegaPlay for streams.
 *
 * Flow:
 * 1. Search via AniList GraphQL
 * 2. Get episodes from anikotoapi.site (or fall back to MegaPlay)
 * 3. Resolve streams via MegaPlay embed → getSources
 */
class AnikotoClient : AnimeExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> =
        withContext(Dispatchers.IO) {
            // Search via AniList GraphQL
            val body = JSONObject().apply {
                put("query", SEARCH_GQL)
                put(
                    "variables",
                    JSONObject().apply {
                        put("search", query)
                        put("limit", 10)
                    },
                )
            }

            val request = Request.Builder()
                .url(ANILIST_API)
                .header("Content-Type", "application/json")
                .header("User-Agent", USER_AGENT)
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                throw Exception("AniList search failed: ${response.code}")
            }

            val json = JSONObject(response.body?.string() ?: throw Exception("Empty response"))
            val media = json.getJSONObject("data")
                .getJSONObject("Page")
                .getJSONArray("media")

            (0 until media.length()).mapNotNull { i ->
                val item = media.getJSONObject(i)
                val id = item.getInt("id")
                val title = item.getJSONObject("title")
                    .optString("romaji", "")
                    .ifEmpty { item.getJSONObject("title").optString("english", "") }
                    .ifEmpty { item.getJSONObject("title").optString("native", "") }
                if (title.isEmpty()) return@mapNotNull null

                val cover = item.optJSONObject("coverImage")?.optString("large")
                val banner = item.optString("bannerImage")
                val episodes = item.optInt("episodes", 0)
                val malId = item.optInt("idMal", 0)

                // Create Anikoto ID
                val anikotoId = encodeAnikotoId(id, malId, 0, title, episodes)

                AnimeSearchResult(
                    id = anikotoId,
                    title = title,
                    poster = cover ?: banner,
                    kind = if (episodes <= 1) "movie" else "series",
                    site = AnimeSite.ANIKOTO,
                )
            }.toList()
        }

    override suspend fun detail(id: String, translation: String): SeriesDetail =
        withContext(Dispatchers.IO) {
            // Decode Anikoto ID
            val decoded = decodeAnikotoId(id)
            val anilistId = decoded["anilistId"] ?: throw Exception("Invalid Anikoto ID")
            val title = decoded["title"] ?: "(untitled)"
            val totalEpisodes = decoded["episodes"] as? Int ?: 0

            // Try Anikoto API first
            var episodes: List<Episode>? = null
            try {
                val url = "$ANIKOTO_API/series/$anilistId"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                val response = client.newCall(request).execute()
                if (response.isSuccessful) {
                    val json = JSONObject(response.body?.string() ?: throw Exception("Empty"))
                    val epArray = json.optJSONArray("episodes")
                    if (epArray != null && epArray.length() > 0) {
                        episodes = (0 until epArray.length()).mapNotNull { i ->
                            val ep = epArray.getJSONObject(i)
                            val epNum = ep.optString("number", "")
                            val epId = ep.optString("id", "")
                            if (epNum.isEmpty() || epId.isEmpty()) return@mapNotNull null
                            Episode(number = epNum, id = epId, title = null)
                        }.sortedBy { it.number.toDoubleOrNull() ?: Double.MAX_VALUE }
                    }
                }
            } catch (_: Exception) {
                // Fall through to MegaPlay
            }

            // Fall back to synthetic episodes using AniList episode count
            if (episodes.isNullOrEmpty() && totalEpisodes > 0) {
                episodes = (1..totalEpisodes).map { ep ->
                    // MegaPlay uses AniList ID + episode number as the embed ID
                    val embedId = "$anilistId-$ep"
                    Episode(number = ep.toString(), id = embedId, title = null)
                }
            }

            if (episodes.isNullOrEmpty()) {
                throw Exception("No episodes found for this anime")
            }

            val kind = if (episodes.size <= 1) "movie" else "series"
            SeriesDetail(
                id = id,
                title = title.toString(),
                kind = kind,
                seasons = listOf(Season(number = 1, episodes = episodes)),
            )
        }

    override suspend fun resolveStreams(
        episode: Episode,
        showId: String,
        translation: String,
    ): List<StreamOption> = withContext(Dispatchers.IO) {
        // episode.id could be:
        // 1. Anikoto episode ID (from anikotoapi.site)
        // 2. Synthetic "anilistId-episodeNum" format (fallback)

        val decoded = decodeAnikotoId(showId)
        val anilistId = decoded["anilistId"] ?: 0

        val options = mutableListOf<StreamOption>()

        // Try Anikoto API stream first
        try {
            val anikotoStream = resolveAnikotoStream(episode.id, translation)
            if (anikotoStream != null) {
                options.add(anikotoStream)
            }
        } catch (_: Exception) {
            // Fall through to MegaPlay
        }

        // Fall back to MegaPlay embed
        if (options.isEmpty()) {
            val megaStream = resolveMegaPlayStream(anilistId as? Int ?: 0, episode.number, translation)
            if (megaStream != null) {
                options.add(megaStream)
            }
        }

        if (options.isEmpty()) {
            throw Exception("No streams found for this episode")
        }

        options
    }

    private fun resolveAnikotoStream(episodeId: String, translation: String): StreamOption? {
        // Fetch sources from Anikoto API
        val url = "$ANIKOTO_API/episode/$episodeId"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) return null

        val json = JSONObject(response.body?.string() ?: return null)
        val sources = json.optJSONObject("sources") ?: return null
        val fileUrl = sources.optString("file", "") ?: return null
        if (fileUrl.isEmpty()) return null

        return StreamOption(
            height = null,
            url = fileUrl,
            isHls = fileUrl.contains(".m3u8"),
            referer = MEGAPLAY_BASE,
            headers = mapOf(
                "Referer" to MEGAPLAY_BASE,
                "Origin" to MEGAPLAY_BASE,
            ),
        )
    }

    private fun resolveMegaPlayStream(anilistId: Int, episodeNumber: String, translation: String): StreamOption? {
        // Build MegaPlay embed URL
        val embedUrl = "$MEGAPLAY_BASE/stream/ani/$anilistId/$episodeNumber/$translation"

        // Fetch embed page to get data-id
        val embedRequest = Request.Builder()
            .url(embedUrl)
            .header("Referer", MEGAPLAY_BASE)
            .header("Origin", MEGAPLAY_BASE)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val embedResponse = client.newCall(embedRequest).execute()
        if (!embedResponse.isSuccessful) return null

        val embedHtml = embedResponse.body?.string() ?: return null
        val dataId = extractDataId(embedHtml) ?: return null

        // Fetch sources from MegaPlay
        val sourcesUrl = "$MEGAPLAY_BASE/stream/getSources?id=$dataId"
        val sourcesRequest = Request.Builder()
            .url(sourcesUrl)
            .header("Referer", MEGAPLAY_BASE)
            .header("Origin", MEGAPLAY_BASE)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val sourcesResponse = client.newCall(sourcesRequest).execute()
        if (!sourcesResponse.isSuccessful) return null

        val sourcesJson = JSONObject(sourcesResponse.body?.string() ?: return null)
        val sources = sourcesJson.optJSONObject("sources") ?: return null
        val fileUrl = sources.optString("file", "") ?: return null
        if (fileUrl.isEmpty()) return null

        return StreamOption(
            height = null,
            url = fileUrl,
            isHls = fileUrl.contains(".m3u8"),
            referer = MEGAPLAY_BASE,
            headers = mapOf(
                "Referer" to MEGAPLAY_BASE,
                "Origin" to MEGAPLAY_BASE,
            ),
        )
    }

    companion object {
        private const val ANILIST_API = "https://graphql.anilist.co"
        private const val ANIKOTO_API = "https://anikotoapi.site"
        private const val MEGAPLAY_BASE = "https://megaplay.buzz"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:150.0) Gecko/20100101 Firefox/150.0"

        private const val SEARCH_GQL = """
query(${'$'}search: String, ${'$'}limit: Int) {
    Page(page: 1, perPage: ${'$'}limit) {
        media(search: ${'$'}search, type: ANIME) {
            id
            idMal
            title { romaji english native }
            coverImage { large }
            bannerImage
            episodes
            nextAiringEpisode { episode }
        }
    }
}
"""

        private fun extractDataId(html: String): String? {
            val pattern = Regex("""data-id=["'](\d+)["']""")
            return pattern.find(html)?.groupValues?.get(1)
        }

        private fun encodeAnikotoId(anilistId: Int, malId: Int, anikotoId: Int, title: String, episodes: Int): String {
            val json = JSONObject().apply {
                put("anilistId", anilistId)
                put("malId", malId)
                put("anikotoId", anikotoId)
                put("title", title)
                put("episodes", episodes)
            }
            return Base64.encodeToString(json.toString().toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)
        }

        private fun decodeAnikotoId(id: String): Map<String, Any> {
            return try {
                val bytes = Base64.decode(id, Base64.URL_SAFE or Base64.NO_WRAP)
                val json = JSONObject(String(bytes))
                mapOf(
                    "anilistId" to json.optInt("anilistId", 0),
                    "malId" to json.optInt("malId", 0),
                    "anikotoId" to json.optInt("anikotoId", 0),
                    "title" to json.optString("title", ""),
                    "episodes" to json.optInt("episodes", 0),
                )
            } catch (e: Exception) {
                mapOf("title" to id, "anilistId" to 0)
            }
        }
    }
}
