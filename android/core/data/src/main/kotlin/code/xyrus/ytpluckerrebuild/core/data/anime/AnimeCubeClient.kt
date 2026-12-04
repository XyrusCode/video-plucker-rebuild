package code.xyrus.ytpluckerrebuild.core.data.anime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class AnimeCubeClient : AnimeExtractor {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> = withContext(Dispatchers.IO) {
        val html = get("$BASE/search?q=${enc(query)}")
        val seen = mutableSetOf<String>()
        val out = mutableListOf<AnimeSearchResult>()
        val a = Regex("""<a[^>]+href="([^"]+)"[^>]*(?:title="([^"]*)")?[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        for (m in a.findAll(html)) {
            val href = abs(m.groupValues[1])
            if (!href.contains("/watch/") && !href.contains("/series/") && !href.contains("/donghua/")) continue
            if (!seen.add(href)) continue
            val t = m.groupValues[2].ifBlank { m.groupValues[3].replace(Regex("<[^>]+>"), " ").trim() }.trim()
            if (t.length < 2) continue
            val poster = Regex("""<img[^>]+(?:data-src|src)="([^"]+)"""").find(m.groupValues[3])?.groupValues?.get(1)?.let { abs(it) }
            out.add(AnimeSearchResult(href, t, poster, "series", AnimeSite.ANIME_CUBE))
        }
        out
    }

    override suspend fun detail(id: String, translation: String): SeriesDetail = withContext(Dispatchers.IO) {
        val html = get(id)
        val title = Regex("""<h1[^>]*>([^<]+)</h1>""").find(html)?.groupValues?.get(1)?.trim() ?: "(untitled)"
        val seen = mutableSetOf<String>()
        val episodes = mutableListOf<Episode>()
        val a = Regex("""<a[^>]+href="([^"]*(?:/watch/|episode)[^"]*)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        for (m in a.findAll(html)) {
            val href = abs(m.groupValues[1])
            if (!seen.add(href)) continue
            val text = m.groupValues[2].replace(Regex("<[^>]+>"), " ").trim()
            val num = extractNum(text) ?: (episodes.size + 1).toString()
            episodes.add(Episode(num, href, text.ifBlank { null }))
        }
        episodes.sortBy { it.number.toDoubleOrNull() ?: Double.MAX_VALUE }
        if (episodes.isEmpty()) throw Exception("AnimeCube: no episodes found (site structure may have changed)")
        SeriesDetail(id, title, if (episodes.size <= 1) "movie" else "series", listOf(Season(1, episodes)))
    }

    override suspend fun resolveStreams(episode: Episode, showId: String, translation: String): List<StreamOption> = withContext(Dispatchers.IO) {
        val html = get(episode.id)
        val urls = findMedia(html)
        if (urls.isEmpty()) throw Exception("AnimeCube: no stream URL found (site structure may have changed)")
        urls.map { StreamOption(null, it, it.contains(".m3u8"), REFERER, mapOf("User-Agent" to UA)) }
    }

    private fun get(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Referer", REFERER)
            .header("User-Agent", UA)
            .get()
            .build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw Exception("AnimeCube HTTP ${r.code}")
            return r.body?.string() ?: ""
        }
    }
    companion object {
        private const val BASE = "https://animecube.live"
        private const val REFERER = "$BASE/"
        private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:150.0) Gecko/20100101 Firefox/150.0"
        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        private fun abs(s: String) = when {
            s.startsWith("http") -> s
            s.startsWith("//") -> "https:$s"
            s.startsWith("/") -> "$BASE$s"
            else -> "$BASE/$s"
        }
        private fun extractNum(text: String): String? = Regex("""(?i)(?:episode|ep)\s*(\d+(?:\.\d+)?)""").find(text)?.groupValues?.get(1)
        private fun findMedia(html: String): List<String> =
            Regex("""https?://[^\s"'<>]+?\.(?:mp4|m3u8)[^\s"'<>]*""")
                .findAll(html)
                .map { it.value }
                .distinct()
                .toList()
    }
}
