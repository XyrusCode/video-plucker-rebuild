package code.xyrus.ytpluckerrebuild.core.data.anime

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class AnimePaheClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build(),
) : AnimeExtractor {

    companion object {
        private const val TAG = "AnimePaheClient"
        private const val BASE_URL = "https://animepahe.com"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }

    private val ddg2Cookie: String = UUID.randomUUID().toString().replace("-", "")

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> =
        withContext(Dispatchers.IO) {
            try {
                val url = "$BASE_URL/api?m=search&q=${java.net.URLEncoder.encode(query, "UTF-8")}"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", "$BASE_URL/")
                    .header("X-Requested-With", "XMLHttpRequest")
                    .header("Accept", "application/json, text/javascript, */*; q=0.01")
                    .header("Cookie", "__ddg2_=$ddg2Cookie")
                    .get()
                    .build()

                val response = httpClient.newCall(request).execute()
                val body = response.body?.string() ?: return@withContext emptyList()
                response.close()

                val json = JSONObject(body)
                val dataArray = json.optJSONArray("data") ?: return@withContext emptyList()

                val results = mutableListOf<AnimeSearchResult>()
                for (i in 0 until dataArray.length()) {
                    val item = dataArray.getJSONObject(i)
                    results.add(
                        AnimeSearchResult(
                            id = item.getString("session"),
                            title = item.getString("title"),
                            poster = item.optString("poster", null),
                            kind = item.optString("type", ""),
                            site = AnimeSite.ANIME_PAHE,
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
                val allEpisodes = mutableListOf<Episode>()
                var page = 1
                var hasMore = true

                while (hasMore) {
                    val url = "$BASE_URL/api?m=release&id=$id&sort=episode_asc&page=$page"
                    val request = Request.Builder()
                        .url(url)
                        .header("User-Agent", USER_AGENT)
                        .header("Referer", "$BASE_URL/")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Accept", "application/json, text/javascript, */*; q=0.01")
                        .header("Cookie", "__ddg2_=$ddg2Cookie")
                        .get()
                        .build()

                    val response = httpClient.newCall(request).execute()
                    val body = response.body?.string() ?: break
                    response.close()

                    val json = JSONObject(body)
                    val dataArray = json.optJSONArray("data") ?: break

                    for (i in 0 until dataArray.length()) {
                        val item = dataArray.getJSONObject(i)
                        allEpisodes.add(
                            Episode(
                                number = item.optInt("episode", i + 1).toString(),
                                id = item.getString("session"),
                                title = item.optString("title", null),
                            ),
                        )
                    }

                    hasMore = json.has("next_page_url") && !json.isNull("next_page_url")
                    page++
                }

                SeriesDetail(
                    id = id,
                    title = "Anime",
                    kind = if (allEpisodes.size <= 1) "movie" else "series",
                    seasons = listOf(Season(number = 1, episodes = allEpisodes)),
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
            val url = "$BASE_URL/play/$showId/${episode.id}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .header("Cookie", "__ddg2_=$ddg2Cookie")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val html = response.body?.string() ?: return@withContext emptyList()
            response.close()

            val sources = mutableListOf<StreamOption>()

            // Pattern 1: <button data-src="kwik_url" data-resolution="1080" data-audio="jpn">
            val buttonRegex = Regex(
                """data-src="(https://kwik\.[^"]+)"[^>]*data-fansub="([^"]*)"[^>]*data-resolution="(\d+)"[^>]*data-audio="([^"]*)""",
            )
            buttonRegex.findAll(html).forEach { match ->
                sources.add(
                    StreamOption(
                        height = match.groupValues[3].toIntOrNull(),
                        url = match.groupValues[1],
                        isHls = true,
                        referer = "$BASE_URL/",
                        headers = emptyMap(),
                    ),
                )
            }

            // Pattern 2: JSON sources variable
            if (sources.isEmpty()) {
                val jsonRegex = Regex("""let\s+sources\s*=\s*(\[[\s\S]*?\]);""")
                val jsonMatch = jsonRegex.find(html)
                if (jsonMatch != null) {
                    val sourcesArray = org.json.JSONArray(jsonMatch.groupValues[1])
                    for (i in 0 until sourcesArray.length()) {
                        val source = sourcesArray.getJSONObject(i)
                        sources.add(
                            StreamOption(
                                height = null,
                                url = source.getString("url"),
                                isHls = true,
                                referer = "$BASE_URL/",
                                headers = emptyMap(),
                            ),
                        )
                    }
                }
            }

            sources
        } catch (e: Exception) {
            Log.e(TAG, "Get sources failed", e)
            emptyList()
        }
    }

    suspend fun getM3u8FromKwik(kwikUrl: String): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(kwikUrl)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val html = response.body?.string() ?: return@withContext null
            response.close()

            // Try to find packed JavaScript
            val packedRegex = Regex(
                """eval\(function\(p,a,c,k,e,[dr]\).*?\('(.*?)',(\d+),(\d+),'(.*?)'\.split\('\|'\)""",
                RegexOption.DOT_MATCHES_ALL,
            )
            val packedMatch = packedRegex.find(html)
            if (packedMatch != null) {
                val encodedStr = packedMatch.groupValues[1]
                val base = packedMatch.groupValues[2].toInt()
                val dictionary = packedMatch.groupValues[4].split("|")

                val unpacked = unpackPacker(encodedStr, base, dictionary)
                val m3u8 = extractM3u8(unpacked)
                if (m3u8 != null) return@withContext fixM3u8Url(m3u8)
            }

            // Try direct M3U8 extraction
            val m3u8 = extractM3u8(html)
            if (m3u8 != null) return@withContext fixM3u8Url(m3u8)

            // Try POST token flow
            extractM3u8WithPostToken(html, kwikUrl)

        } catch (e: Exception) {
            Log.e(TAG, "Kwik extraction failed", e)
            null
        }
    }

    private fun extractM3u8(text: String): String? {
        val m3u8Regex = Regex("""source='(https[^']+\.m3u8[^']*)'""")
        val match = m3u8Regex.find(text)
        if (match != null) return match.groupValues[1]

        val m3u8Regex2 = Regex("""(?:let|var|const)\s+(?:url|source|stream)\s*=\s*["']([^"']+\.m3u8[^"']*)["]""")
        val match2 = m3u8Regex2.find(text)
        if (match2 != null) return match2.groupValues[1]

        val m3u8Regex3 = Regex("""https?://[^"'\s<>]+\.m3u8[^\s"'<>]*""")
        val match3 = m3u8Regex3.find(text)
        return match3?.value
    }

    private fun fixM3u8Url(url: String): String {
        return url.replace(".cache.", ".files.")
    }

    private suspend fun extractM3u8WithPostToken(html: String, kwikUrl: String): String? {
        val tokenRegex = Regex("""const\s+_\d*[tT]oken\s*=\s*"([^"]+)""")
        val tokenMatch = tokenRegex.find(html) ?: return null
        val token = tokenMatch.groupValues[1]

        val formRegex = Regex("""<form[^>]+action="([^"]+)""")
        val formMatch = formRegex.find(html) ?: return null
        val formAction = formMatch.groupValues[1]

        val requestBody = okhttp3.FormBody.Builder()
            .add("_token", token)
            .build()

        val request = Request.Builder()
            .url(formAction)
            .header("User-Agent", USER_AGENT)
            .header("Referer", kwikUrl)
            .post(requestBody)
            .build()

        val response = httpClient.newCall(request).execute()
        val body = response.body?.string() ?: return null
        response.close()

        return extractM3u8(body)?.let { fixM3u8Url(it) }
    }

    private fun unpackPacker(encodedStr: String, base: Int, dictionary: List<String>): String {
        val payload = encodedStr
            .replace("\\'", "'")
            .replace("\\\\", "\\")

        val tokenRegex = Regex("""\b\w+\b""")
        return tokenRegex.replace(payload) { match ->
            val word = match.value
            val index = toBaseN(word, base)
            if (index < dictionary.size && dictionary[index].isNotEmpty()) {
                dictionary[index]
            } else {
                word
            }
        }
    }

    private fun toBaseN(str: String, base: Int): Int {
        if (base <= 36) {
            return str.toIntOrNull(base) ?: 0
        }
        val alphabet = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        return str.fold(0) { acc, char ->
            val digit = alphabet.indexOf(char).coerceAtLeast(0)
            acc * base + digit
        }
    }
}
