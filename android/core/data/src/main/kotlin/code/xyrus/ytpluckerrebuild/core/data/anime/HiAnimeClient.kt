package code.xyrus.ytpluckerrebuild.core.data.anime

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class HiAnimeClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build(),
) : AnimeExtractor {

    companion object {
        private const val TAG = "HiAnimeClient"
        private const val BASE_URL = "https://hianime.to"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
        private const val MEGA_CLOUD_KEY_URL = "https://raw.githubusercontent.com/yogesh-hacker/MegacloudKeys/refs/heads/main/keys.json"
    }

    private var megaCloudKey: String? = null

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> =
        withContext(Dispatchers.IO) {
            try {
                val url = "$BASE_URL/search?keyword=${java.net.URLEncoder.encode(query, "UTF-8")}"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", "$BASE_URL/")
                    .get()
                    .build()

                val response = httpClient.newCall(request).execute()
                val html = response.body?.string() ?: return@withContext emptyList()
                response.close()

                val results = mutableListOf<AnimeSearchResult>()
                val items = html.split("<div class=\"flw-item\">")

                for (i in 1 until items.size) {
                    val item = items[i]
                    val slugRegex = Regex("""href="/anime/([^"]+)"""")
                    val slugMatch = slugRegex.find(item) ?: continue
                    val slug = slugMatch.groupValues[1]

                    val titleRegex = Regex("""class="dynamic-name"[^>]*>([^<]+)</a>""")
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
                            site = AnimeSite.HI_ANIME,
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
                // Get anime_id from page
                val animeId = getAnimeId(id) ?: throw Exception("Could not get anime ID")

                // Get episodes
                val episodes = getEpisodes(animeId)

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
            val servers = getServers(episode.id)
            val sources = mutableListOf<StreamOption>()

            for (server in servers) {
                val embedUrl = getSource(server.sourceId) ?: continue
                val m3u8 = getM3u8FromMegaCloud(embedUrl) ?: continue
                sources.add(
                    StreamOption(
                        height = 720,
                        url = m3u8,
                        isHls = true,
                        referer = "$BASE_URL/",
                        headers = emptyMap(),
                    ),
                )
                break // Use first working server
            }

            sources
        } catch (e: Exception) {
            Log.e(TAG, "Get streams failed", e)
            emptyList()
        }
    }

    private suspend fun getAnimeId(slug: String): String? = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/anime/$slug"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val html = response.body?.string() ?: return@withContext null
            response.close()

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
            val url = "$BASE_URL/ajax/v2/episode/list/$animeId"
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
            if (!json.optBoolean("status", false)) return@withContext emptyList()

            val html = json.getString("html")
            val episodes = mutableListOf<Episode>()

            val epRegex = Regex(
                """data-id="(\d+)"[^>]*data-number="(\d+)"[^>]*title="([^"]*)" """,
            )
            epRegex.findAll(html).forEach { match ->
                episodes.add(
                    Episode(
                        number = match.groupValues[2],
                        id = match.groupValues[1],
                        title = match.groupValues[3],
                    ),
                )
            }

            if (episodes.isEmpty()) {
                val aRegex = Regex("""<a[^>]+data-id="(\d+)"[^>]+data-number="(\d+)"""")
                aRegex.findAll(html).forEach { match ->
                    episodes.add(
                        Episode(
                            number = match.groupValues[2],
                            id = match.groupValues[1],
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

    private suspend fun getServers(episodeId: String): List<ServerInfo> = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/ajax/v2/episode/servers?episodeId=$episodeId"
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
            if (!json.optBoolean("status", false)) return@withContext emptyList()

            val html = json.getString("html")
            val servers = mutableListOf<ServerInfo>()

            val serverRegex = Regex(
                """data-type="([^"]+)"[^>]*data-id="(\d+)"[^>]*data-server-id="(\d+)"""",
            )
            serverRegex.findAll(html).forEach { match ->
                servers.add(
                    ServerInfo(
                        type = match.groupValues[1],
                        sourceId = match.groupValues[2],
                        serverId = match.groupValues[3],
                    ),
                )
            }

            servers
        } catch (e: Exception) {
            Log.e(TAG, "Get servers failed", e)
            emptyList()
        }
    }

    private suspend fun getSource(serverSourceId: String): String? = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/ajax/v2/episode/sources?id=$serverSourceId"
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
            json.optString("link", null)
        } catch (e: Exception) {
            Log.e(TAG, "Get source failed", e)
            null
        }
    }

    private suspend fun getM3u8FromMegaCloud(embedUrl: String): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(embedUrl)
                .header("User-Agent", USER_AGENT)
                .header("Referer", "$BASE_URL/")
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val html = response.body?.string() ?: return@withContext null
            response.close()

            val dataIdRegex = Regex("""data-id="([^"]+)"""")
            val dataIdMatch = dataIdRegex.find(html) ?: return@withContext null
            val dataId = dataIdMatch.groupValues[1]

            val nonceRegex = Regex("""\b[a-zA-Z0-9]{48}\b""")
            val nonceMatch = nonceRegex.find(html)
            val nonce = nonceMatch?.value

            val embedOrigin = embedUrl.substringBefore("/embed")
            val sourcesUrl = if (nonce != null) {
                "$embedOrigin/embed-2/v3/e-1/getSources?id=$dataId&_k=$nonce"
            } else {
                "$embedOrigin/embed-2/v3/e-1/getSources?id=$dataId"
            }

            val sourcesRequest = Request.Builder()
                .url(sourcesUrl)
                .header("User-Agent", USER_AGENT)
                .header("Referer", embedUrl)
                .header("Accept", "application/json")
                .get()
                .build()

            val sourcesResponse = httpClient.newCall(sourcesRequest).execute()
            val sourcesBody = sourcesResponse.body?.string() ?: return@withContext null
            sourcesResponse.close()

            val sourcesJson = JSONObject(sourcesBody)
            val sources = sourcesJson.get("sources")

            if (sources is org.json.JSONArray && sources.length() > 0) {
                return@withContext sources.getJSONObject(0).getString("file")
            } else if (sources is String) {
                val key = getMegaCloudKey() ?: return@withContext null
                val decrypted = decryptMegaCloud(key, sources)
                val decryptedJson = JSONObject(decrypted)
                val decryptedSources = decryptedJson.getJSONArray("sources")
                return@withContext decryptedSources.getJSONObject(0).getString("file")
            }

            null
        } catch (e: Exception) {
            Log.e(TAG, "MegaCloud extraction failed", e)
            null
        }
    }

    private suspend fun getMegaCloudKey(): String? {
        if (megaCloudKey != null) return megaCloudKey

        return try {
            val request = Request.Builder()
                .url(MEGA_CLOUD_KEY_URL)
                .get()
                .build()

            val response = httpClient.newCall(request).execute()
            val body = response.body?.string() ?: return null
            response.close()

            val json = JSONObject(body)
            megaCloudKey = json.optString("mega", null)
            megaCloudKey
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch MegaCloud key", e)
            null
        }
    }

    private fun decryptMegaCloud(key: String, encryptedBase64: String): String {
        val decoded = Base64.decode(encryptedBase64, Base64.DEFAULT)
        val salt = decoded.sliceArray(0..15)
        val ciphertext = decoded.sliceArray(16 until decoded.size)

        var tempKey = byteArrayOf()
        val keyAndIv = ByteArray(48)
        var offset = 0
        while (offset < 48) {
            val md5 = MessageDigest.getInstance("MD5")
            md5.update(tempKey)
            md5.update(key.toByteArray())
            md5.update(salt)
            tempKey = md5.digest()
            System.arraycopy(tempKey, 0, keyAndIv, offset, minOf(16, 48 - offset))
            offset += 16
        }

        val aesKey = keyAndIv.sliceArray(0..31)
        val aesIv = keyAndIv.sliceArray(32..47)

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), IvParameterSpec(aesIv))
        val decrypted = cipher.doFinal(ciphertext)

        return String(decrypted)
    }
}

data class ServerInfo(
    val type: String,
    val sourceId: String,
    val serverId: String,
)
