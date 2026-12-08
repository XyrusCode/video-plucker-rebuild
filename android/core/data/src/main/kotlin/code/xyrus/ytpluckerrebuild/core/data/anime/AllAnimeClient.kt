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
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class AllAnimeClient : AnimeExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put(
                    "variables",
                    JSONObject().apply {
                        put(
                            "search",
                            JSONObject().apply {
                                put("allowAdult", false)
                                put("allowUnknown", false)
                                put("query", query)
                            },
                        )
                        put("limit", 40)
                        put("page", 1)
                        put("translationType", translation)
                        put("countryOrigin", "ALL")
                    },
                )
                put("query", SEARCH_GQL)
            }
            val text = post(body)
            val json = JSONObject(text)
            val edges = json.getJSONObject("data")
                .getJSONObject("shows")
                .getJSONArray("edges")

            (0 until edges.length()).mapNotNull { i ->
                val edge = edges.getJSONObject(i)
                val id = edge.optString("_id", "") ?: return@mapNotNull null
                if (id.isEmpty()) return@mapNotNull null
                val title = edge.optString("name", "") ?: return@mapNotNull null
                val subCount = edge.optJSONObject("availableEpisodes")
                    ?.optInt("sub", 0) ?: 0
                val kind = if (subCount <= 1) "movie" else "series"
                val poster = edge.optString("thumbnail", null)
                val year = edge.optJSONObject("airedStart")?.optInt("year")
                AnimeSearchResult(
                    id = id,
                    title = title,
                    poster = poster,
                    kind = kind,
                    site = AnimeSite.ALLANIME,
                )
            }
        }

    override suspend fun detail(id: String, translation: String): SeriesDetail =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put(
                    "variables",
                    JSONObject().apply {
                        put("showId", id)
                    },
                )
                put("query", EPISODES_GQL)
            }
            val text = post(body)
            val json = JSONObject(text)
            val show = json.getJSONObject("data").getJSONObject("show")
            val title = show.optString("name", "(untitled)")

            val epsObj = show.optJSONObject("availableEpisodesDetail")
            val epsArray = epsObj?.optJSONArray(translation) ?: JSONArray()
            val eps = (0 until epsArray.length())
                .mapNotNull { epsArray.optString(it, null) }
                .sortedBy { it.toDoubleOrNull() ?: Double.MAX_VALUE }

            val kind = if (eps.size <= 1) "movie" else "series"
            val episodes = eps.map { number ->
                Episode(number = number, id = number, title = null)
            }

            SeriesDetail(
                id = id,
                title = title,
                kind = kind,
                seasons = listOf(Season(number = 1, episodes = episodes)),
            )
        }

    override suspend fun resolveStreams(
        episode: Episode,
        showId: String,
        translation: String,
    ): List<StreamOption> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put(
                "variables",
                JSONObject().apply {
                    put("showId", showId)
                    put("translationType", translation)
                    put("episodeString", episode.number)
                },
            )
            put("query", SOURCES_GQL)
        }
        val text = post(body)

        // Check for encrypted tobeparsed blob
        val tobeparsed = findTobeparsed(text)
        val sourcesJson = if (tobeparsed != null) {
            allanimeTobeparsed(tobeparsed) ?: text
        } else {
            text
        }

        val json = JSONObject(sourcesJson)
        val sources = mutableListOf<Pair<String, String>>()
        collectSources(json, sources)

        if (sources.isEmpty()) {
            throw Exception("No sources for this episode")
        }

        // Keep only known providers, sorted by preference. If none match, try all sources.
        val preferred = sources.filter { (_, name) ->
            PROVIDER_PREFERENCE.contains(name)
        }.sortedBy { (_, name) ->
            PROVIDER_PREFERENCE.indexOf(name).let { if (it == -1) Int.MAX_VALUE else it }
        }
        val candidates = if (preferred.isNotEmpty()) preferred else sources

        val options = mutableListOf<StreamOption>()
        for ((sourceUrl, _) in candidates.take(4)) {
            val decoded = allanimeSource(sourceUrl) ?: continue
            try {
                options.addAll(fetchClock(decoded))
            } catch (_: Exception) {
                continue
            }
            if (options.any { it.height != null }) break
        }

        if (options.isEmpty()) {
            throw Exception("No playable stream found for this episode")
        }

        options.sortByDescending { it.height ?: 0 }
        options.distinctBy { it.url }
    }

    private fun post(body: JSONObject): String {
        val request = Request.Builder()
            .url(API)
            .header("Referer", REFERER)
            .header("Origin", REFERER)
            .header("Content-Type", "application/json")
            .header("User-Agent", USER_AGENT)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw Exception("AllAnime HTTP ${response.code}")
        }
        return response.body?.string() ?: throw Exception("Empty response")
    }

    private fun fetchClock(decodedPath: String): List<StreamOption> {
        val path = if (decodedPath.startsWith("http")) {
            decodedPath
        } else {
            "$CLOCK_BASE${decodedPath.replace("/clock", "/clock.json", ignoreCase = true)}"
        }

        val request = Request.Builder()
            .url(path)
            .header("Referer", REFERER)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw Exception("Clock HTTP ${response.code}")
        }

        val body = JSONObject(response.body?.string() ?: throw Exception("Empty clock response"))
        val links = body.getJSONArray("links")

        return (0 until links.length()).mapNotNull { i ->
            val link = links.getJSONObject(i)
            val url = link.optString("link", "") ?: return@mapNotNull null
            if (url.contains('{')) return@mapNotNull null

            val isHls = link.optBoolean("hls", url.contains(".m3u8"))
            val heightStr = link.optString("resolutionStr", "")
            val height = heightStr.takeWhile { it.isDigit() }.toIntOrNull()

            StreamOption(
                height = height,
                url = url,
                isHls = isHls,
                referer = REFERER,
                headers = mapOf("User-Agent" to USER_AGENT),
            )
        }
    }

    companion object {
        private const val API = "https://api.allanime.day/api"
        private const val CLOCK_BASE = "https://allanime.day"
        private const val REFERER = "https://youtu-chan.com"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:150.0) Gecko/20100101 Firefox/150.0"
        private const val XOR_KEY: Byte = 0x38

        private val PROVIDER_PREFERENCE = listOf(
            "Default", "Sak", "S-mp4", "Luf-mp4", "Kir", "Yt-mp4", "Vid-mp4", "Ok",
        )

        private const val SEARCH_GQL =
            "query( ${'$'}search: SearchInput ${'$'}limit: Int ${'$'}page: Int " +
                "${'$'}translationType: VaildTranslationTypeEnumType " +
                "${'$'}countryOrigin: VaildCountryOriginEnumType ) { " +
                "shows( search: ${'$'}search limit: ${'$'}limit " +
                "page: ${'$'}page translationType: ${'$'}translationType " +
                "countryOrigin: ${'$'}countryOrigin ) { " +
                "edges { _id name thumbnail availableEpisodes airedStart __typename } } }"
        private const val EPISODES_GQL =
            "query (${'$'}showId: String!) { show( _id: ${'$'}showId ) { " +
                "_id name thumbnail availableEpisodesDetail } }"
        private const val SOURCES_GQL =
            "query (${'$'}showId: String!, ${'$'}translationType: VaildTranslationTypeEnumType!, " +
                "${'$'}episodeString: String!) { episode( showId: ${'$'}showId " +
                "translationType: ${'$'}translationType " +
                "episodeString: ${'$'}episodeString ) { episodeString sourceUrls } }"

        /**
         * Decode AllAnime XOR-obfuscated source URL.
         * Input starting with "--" is hex XOR'd byte-by-byte with 0x38.
         * Plain "http" URLs pass through unchanged.
         */
        fun allanimeSource(sourceUrl: String): String? {
            val hex = sourceUrl.removePrefix("--").takeIf { sourceUrl.startsWith("--") }
                ?: return if (sourceUrl.startsWith("http")) sourceUrl else null

            if (hex.length % 2 != 0) return null
            val sb = StringBuilder(hex.length / 2)
            var i = 0
            while (i < hex.length) {
                val byte = hex.substring(i, i + 2).toIntOrNull(16) ?: return null
                sb.append((byte xor XOR_KEY.toInt()).toChar())
                i += 2
            }
            return sb.toString()
        }

        /**
         * Decrypt AES-256-CTR encrypted tobeparsed blob.
         * Key = SHA-256("Xot36i3lK3:v1").
         * Format: [1 skip byte][12-byte IV][ciphertext][16-byte GCM tag].
         * CTR counter = IV || 0x00000002.
         */
        fun allanimeTobeparsed(blobB64: String): String? {
            return try {
                val raw = Base64.decode(blobB64.trim(), Base64.DEFAULT)
                if (raw.size < 1 + 12 + 16 + 1) return null

                // Key = SHA-256("Xot36i3lK3:v1")
                val keyDigest = MessageDigest.getInstance("SHA-256")
                    .digest("Xot36i3lK3:v1".toByteArray(Charsets.UTF_8))

                // IV = raw[1..12] (12 bytes) + counter = 0x00000002
                val iv = ByteArray(16)
                System.arraycopy(raw, 1, iv, 0, 12)
                iv[12] = 0
                iv[13] = 0
                iv[14] = 0
                iv[15] = 2

                // Ciphertext = raw[13 .. len-16]
                val ciphertext = raw.copyOfRange(13, raw.size - 16)

                val cipher = Cipher.getInstance("AES/CTR/NoPadding")
                val keySpec = SecretKeySpec(keyDigest, "AES")
                val ivSpec = IvParameterSpec(iv)
                cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
                String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }

        private fun findTobeparsed(text: String): String? {
            val key = "\"tobeparsed\":\""
            val start = text.indexOf(key) ?: return null
            val valueStart = start + key.length
            val end = text.indexOf('"', valueStart)
            if (end == -1) return null
            return text.substring(valueStart, end)
        }

        private fun collectSources(v: Any?, out: MutableList<Pair<String, String>>) {
            when (v) {
                is JSONObject -> {
                    val su = v.optString("sourceUrl", null)
                    if (su != null) {
                        val name = v.optString("sourceName", "")
                        out.add(su to name)
                    }
                    v.keys().forEach { key ->
                        collectSources(v.opt(key), out)
                    }
                }
                is JSONArray -> {
                    for (i in 0 until v.length()) {
                        collectSources(v.opt(i), out)
                    }
                }
            }
        }
    }
}
