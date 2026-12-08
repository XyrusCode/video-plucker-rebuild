package code.xyrus.ytpluckerrebuild.core.data.anime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class AnimeHeavenClient : AnimeExtractor {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> = withContext(Dispatchers.IO) {
        val html = get("$BASE/search.php?s=${enc(query)}")
        val card = Regex("""<a[^>]+class="[^"]*\bc\b[^"]*"[^>]+href="([^"]*anime\.php[^"]*)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val img = Regex("""<img[^>]+src="([^"]+)"""")
        val title = Regex("""class="(?:iepst2|tt|similarname)"[^>]*>([^<]+)<""")
        val seen = mutableSetOf<String>()
        card.findAll(html).mapNotNull { m ->
            val href = abs(m.groupValues[1])
            if (!seen.add(href)) return@mapNotNull null
            val block = m.groupValues[2]
            val t = title.find(block)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
            val poster = img.find(block)?.groupValues?.get(1)?.let { abs(it) }
            AnimeSearchResult(id = href, title = t, poster = poster, kind = "series", site = AnimeSite.ANIME_HEAVEN)
        }.toList()
    }

    override suspend fun detail(id: String, translation: String): SeriesDetail = withContext(Dispatchers.IO) {
        val html = get(id)
        val title = Regex("""<h1[^>]*>([^<]+)</h1>""").find(html)?.groupValues?.get(1)?.trim() ?: "(untitled)"
        val epLink = Regex("""<a[^>]+href="([^"]*(?:episode|gate)\.php[^"]*)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val seen = mutableSetOf<String>()
        val episodes = epLink.findAll(html).mapNotNull { m ->
            val href = abs(m.groupValues[1])
            if (!seen.add(href)) return@mapNotNull null
            val text = m.groupValues[2].replace(Regex("<[^>]+>"), " ").trim()
            val num = extractNum(text) ?: (seen.size).toString()
            Episode(number = num, id = href, title = text.ifBlank { null })
        }.sortedBy { it.number.toDoubleOrNull() ?: Double.MAX_VALUE }.toList()
        SeriesDetail(id = id, title = title, kind = if (episodes.size <= 1) "movie" else "series", seasons = listOf(Season(1, episodes)))
    }

    override suspend fun resolveStreams(episode: Episode, showId: String, translation: String): List<StreamOption> = withContext(Dispatchers.IO) {
        val html = get(episode.id)
        val gate = Regex("""href=['"]([^'"]*gate\.php[^'"]*)['"]""").find(html)?.groupValues?.get(1)?.let { abs(it) }
        val page = if (gate != null) get(gate) else html
        val urls = findMedia(page).ifEmpty { listOf(gate ?: episode.id) }
        urls.map { StreamOption(height = null, url = it, isHls = it.contains(".m3u8"), referer = REFERER, headers = mapOf("User-Agent" to UA)) }
    }

    private fun get(url: String): String {
        val req = Request.Builder().url(url).header("Referer", REFERER).header("User-Agent", UA).get().build()
        client.newCall(req).execute().use { r -> if (!r.isSuccessful) throw Exception("AnimeHeaven HTTP ${r.code}"); return r.body?.string() ?: "" }
    }
    companion object {
        private const val BASE = "https://animeheaven.me"
        private const val REFERER = "$BASE/"
        private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:150.0) Gecko/20100101 Firefox/150.0"
        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        private fun abs(s: String) = when {
            s.startsWith("http") -> s
            s.startsWith("//") -> "https:$s"
            else -> "$BASE/${s.trimStart('/')}"
        }
        private fun extractNum(text: String): String? {
            val m = Regex("""(?i)(?:episode|ep)\s*(\d+(?:\.\d+)?)""").find(text)
            return m?.groupValues?.get(1) ?: Regex("""\d+(?:\.\d+)?""").find(text)?.value
        }
        private fun findMedia(html: String): List<String> =
            Regex("""https?://[^\s"'<>]+?\.(?:mp4|m3u8)[^\s"'<>]*""")
                .findAll(html)
                .map { it.value }
                .distinct()
                .toList()
    }
}
