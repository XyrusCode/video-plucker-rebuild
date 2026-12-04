package code.xyrus.ytpluckerrebuild.core.data.anime

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AnimeKaiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build(),
) : AnimeExtractor {

    companion object {
        private const val TAG = "AnimeKaiClient"
        private const val BASE_URL = "https://animekai.to"
        private const val ENC_DEC_API = "https://enc-dec.app/api"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/137.0.0.0 Safari/537.36"
    }

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> =
        withContext(Dispatchers.IO) {
            try {
                val url = "$BASE_URL/ajax/anime/search?keyword=${java.net.URLEncoder.encode(query, "UTF-8")}"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", "$BASE_URL/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .get()
                    .build()

                val response = httpClient.newCall(request).execute()
                val body = response.body?.string() ?: return@withContext emptyList()
                response.close()

                val json = JSONObject(body)
                val result = json.optJSONObject("result") ?: return@withContext emptyList()
                val html = result.optString("html", "")

                val results = mutableListOf<AnimeSearchResult>()
                val items = html.split("<a class=\"aitem\"")

                for (i in 1 until items.size) {
                    val item = items[i]
                    val slugRegex = Regex("""href="/watch/([^"]+)"""")
                    val slugMatch = slugRegex.find(item) ?: continue
                    val slug = slugMatch.groupValues[1]

                    val titleRegex = Regex("""class="title"[^>]*>([^<]+)</h6>""")
                    val titleMatch = titleRegex.find(item)
                    val title = titleMatch?.groupValues?.get(1)?.trim() ?: slug

                    val posterRegex = Regex("""src="(https://[^"]+)" """)
                    val posterMatch = posterRegex.find(item)
                    val poster = posterMatch?.groupValues?.get(1)

                    results.add(
                        AnimeSearchResult(
                            id = slug,
                            title = title,
                            poster = poster,
                            kind = "",
                            site = AnimeSite.ANIME_KAI,
                        ),
                    )
                }
                results
            } catch (e: Exception) {
                Log.e(TAG, "Search failed", e)
                emptyList()
            }
        }

    override suspend fun detail(id: String, translation: String): SeriesDetail =
        withContext(Dispatchers.IO) {
            try {
                val aniId = getAnimeId(id) ?: throw Exception("Could not get anime ID")
                val episodes = getEpisodes(aniId)

                SeriesDetail(
                    id = id,
                    title = id.replace("-", " ").replaceFirstChar { it.uppercase() },
                    kind = if (episodes.size <= 1) "movie" else "series",
                    seasons = listOf(Season(number = 1, episodes = episodes)),
                )
            } catch (e: Exception) {
                Log.e(TAG, "Get detail failed", e)
                SeriesDetail(id = id, title = "Unknown", kind = "series", seasons = emptyList())
            }
        }

    override suspend fun resolveStreams(
        episode: Episode,
        showId: String,
        translation: String,
    ): List<StreamOption> = withContext(Dispatchers.IO) {
        try {
            val links = getLinkIds(episode.id)
            val sources = mutableListOf<StreamOption>()

            for (link in links) {
                val embedUrl = getEmbedUrl(link.linkId) ?: continue
                val m3u8 = getM3u8FromMegaUp(embedUrl) ?: continue
                sources.add(
                    StreamOption(
                        height = 720,
                        url = m3u8,
                        isHls = true,
                        referer = "$BASE_URL/",
                        headers = emptyMap(),
                    ),
                )
                break
            }

            sources
        } catch (e: Exception) {
            Log.e(TAG, "Get streams failed", e)
            emptyList()
        }
    }

    private suspend fun getAnimeId(slug: String): String? = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/watch/$slug"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val html = response.body?.string() ?: return@withContext null
            response.close()

            val rateBoxRegex = Regex("""class="rate-box"[^>]*data-id="(\d+)"""")
            val rateBoxMatch = rateBoxRegex.find(html)
            if (rateBoxMatch != null) return@withContext rateBoxMatch.groupValues[1]

            val syncDataRegex = Regex("""<script id="syncData" type="application/json">([\s\S]*?)</script>""")
            val syncDataMatch = syncDataRegex.find(html) ?: return@withContext null
            val syncData = JSONObject(syncDataMatch.groupValues[1])
            syncData.optString("anime_id", null)
        } catch (e: Exception) {
            Log.e(TAG, "Get anime ID failed", e)
            null
        }
    }

    private suspend fun getEpisodes(animeId: String): List<Episode> = withContext(Dispatchers.IO) {
        try {
            val encryptedId = encryptToken(animeId) ?: return@withContext emptyList()

            val url = "$BASE_URL/ajax/episodes/list?ani_id=$animeId&_=$encryptedId"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .header("X-Requested-With", "XMLHttpRequest")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return@withContext emptyList()
            response.close()

            val json = JSONObject(body)
            val html = json.optString("result", "")

            val episodes = mutableListOf<Episode>()

            val epRegex = Regex(
                """<a[^>]+num="(\d+)"[^>]+token="([^"]+)"[^>]+data-number="(\d+)" """,
            )
            epRegex.findAll(html).forEach { match ->
                episodes.add(
                    Episode(
                        number = match.groupValues[3],
                        id = match.groupValues[2],
                        title = "Episode ${match.groupValues[1]}",
                    ),
                )
            }

            if (episodes.isEmpty()) {
                val aRegex = Regex("""href="[^"]*#ep=(\d+)"[^>]*num="(\d+)"[^>]*token="([^"]+)"""")
                aRegex.findAll(html).forEach { match ->
                    episodes.add(
                        Episode(
                            number = match.groupValues[1],
                            id = match.groupValues[3],
                            title = "Episode ${match.groupValues[2]}",
                        ),
                    )
                }
            }

            episodes
        } catch (e: Exception) {
            Log.e(TAG, "Get episodes failed", e)
            emptyList()
        }
    }

    private suspend fun getLinkIds(episodeToken: String): List<LinkInfo> = withContext(Dispatchers.IO) {
        try {
            val encryptedToken = encryptToken(episodeToken) ?: return@withContext emptyList()

            val url = "$BASE_URL/ajax/links/list?token=$episodeToken&_=$encryptedToken"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .header("X-Requested-With", "XMLHttpRequest")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return@withContext emptyList()
            response.close()

            val json = JSONObject(body)
            val html = json.optString("result", "")

            val links = mutableListOf<LinkInfo>()

            val serverRegex = Regex(
                """data-sid="(\d+)"[^>]*data-eid="(\d+)"[^>]*data-lid="([^"]+)"""",
            )
            serverRegex.findAll(html).forEach { match ->
                links.add(
                    LinkInfo(
                        serverId = match.groupValues[1],
                        episodeId = match.groupValues[2],
                        linkId = match.groupValues[3],
                    ),
                )
            }

            links
        } catch (e: Exception) {
            Log.e(TAG, "Get link IDs failed", e)
            emptyList()
        }
    }

    private suspend fun getEmbedUrl(linkId: String): String? = withContext(Dispatchers.IO) {
        try {
            val encryptedId = encryptToken(linkId) ?: return@withContext null

            val url = "$BASE_URL/ajax/links/view?id=$linkId&_=$encryptedId"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .header("X-Requested-With", "XMLHttpRequest")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return@withContext null
            response.close()

            val json = JSONObject(body)
            val encrypted = json.optString("result", "")

            decryptKai(encrypted)
        } catch (e: Exception) {
            Log.e(TAG, "Get embed URL failed", e)
            null
        }
    }

    private suspend fun getM3u8FromMegaUp(embedUrl: String): String? = withContext(Dispatchers.IO) {
        try {
            val videoId = embedUrl.trimEnd('/').substringAfterLast('/')
            val embedOrigin = embedUrl.substringBefore("/e/").substringBefore("/media/")

            val mediaUrl = "$embedOrigin/media/$videoId"
            val mediaRequest = Request.Builder()
                .url(mediaUrl)
                .header("User-Agent", USER_AGENT)
                .header("Referer", embedUrl)
                .get()
                .build()

            val mediaResponse = httpClient.newCall(mediaRequest).execute()
            val mediaBody = mediaResponse.body?.string() ?: return@withContext null
            mediaResponse.close()

            val mediaJson = JSONObject(mediaBody)
            val encryptedMedia = mediaJson.optString("result", "")

            val decrypted = decryptMega(encryptedMedia) ?: return@withContext null
            val sourcesJson = JSONObject(decrypted)
            val sources = sourcesJson.getJSONArray("sources")
            sources.getJSONObject(0).getString("file")
        } catch (e: Exception) {
            Log.e(TAG, "MegaUp extraction failed", e)
            null
        }
    }

    private suspend fun encryptToken(text: String): String? {
        return try {
            val url = "$ENC_DEC_API/enc-kai?text=${java.net.URLEncoder.encode(text, "UTF-8")}"
            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return null
            response.close()

            val json = JSONObject(body)
            json.optString("result", null)
        } catch (e: Exception) {
            Log.e(TAG, "Encrypt token failed", e)
            null
        }
    }

    private suspend fun decryptKai(encrypted: String): String? {
        return try {
            val jsonBody = """{"text":"$encrypted"}"""
            val requestBody = jsonBody.toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("$ENC_DEC_API/dec-kai")
                .header("User-Agent", USER_AGENT)
                .post(requestBody)
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return null
            response.close()

            val json = JSONObject(body)
            val result = json.optString("result", "")
            val resultJson = JSONObject(result)
            resultJson.optString("url", null)
        } catch (e: Exception) {
            Log.e(TAG, "Decrypt Kai failed", e)
            null
        }
    }

    private suspend fun decryptMega(encrypted: String): String? {
        return try {
            val jsonBody = """{"text":"$encrypted","agent":"$USER_AGENT"}"""
            val requestBody = jsonBody.toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("$ENC_DEC_API/dec-mega")
                .header("User-Agent", USER_AGENT)
                .post(requestBody)
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return null
            response.close()

            val json = JSONObject(body)
            json.optString("result", null)
        } catch (e: Exception) {
            Log.e(TAG, "Decrypt Mega failed", e)
            null
        }
    }
}

data class LinkInfo(
    val serverId: String,
    val episodeId: String,
    val linkId: String,
)
