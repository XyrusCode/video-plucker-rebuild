package code.xyrus.ytpluckerrebuild.core.data.anime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class HiAnimeFmClient : AnimeExtractor {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> = withContext(Dispatchers.IO) {
        val html = get("$BASE/search?keyword=${enc(query)}")
        val item = Regex("""<div[^>]+class="[^"]*flw-item[^"]*"[^>]*>(.*?)</div>\s*</div>""", RegexOption.DOT_MATCHES_ALL)
        val link = Regex(
            """<a[^>]+class="[^"]*(?:dynamic-name|film-name)[^"]*"[^>]*href="([^"]+)"[^>]*(?:title="([^"]*)")?[^>]*>(.*?)</a>""",
            RegexOption.DOT_MATCHES_ALL,
        )
        val img = Regex("""data-src="([^"]+)"|src="([^"]+)"(?:[^>]+class="[^"]*film-poster-img)""")
        item.findAll(html).mapNotNull { m ->
            val block = m.value
            val l = link.find(block) ?: return@mapNotNull null
            val href = l.groupValues[1].trimStart('/')
            val t = l.groupValues[2].ifBlank { l.groupValues[3].replace(Regex("<[^>]+>"), "").trim() }.trim()
            if (t.isBlank()) return@mapNotNull null
            val poster = Regex("""(?:data-src|src)="([^"]+)""").find(block)?.groupValues?.get(1)
            AnimeSearchResult(id = href, title = t, poster = poster, kind = "series", site = AnimeSite.HIANIME_FM)
        }.toList()
    }

    override suspend fun detail(id: String, translation: String): SeriesDetail = withContext(Dispatchers.IO) {
        val slug = id.substringAfterLast('/').substringBefore('?')
        val numId = slug.substringAfterLast('-')
        val json = JSONObject(get("$BASE/ajax/v2/episode/list/$numId"))
        val ehtml = json.optString("html", "")
        val ep = Regex("""<a[^>]+class="[^"]*ep-item[^"]*"[^>]*data-id="([^"]+)"[^>]*data-number="([^"]*)"[^>]*(?:title="([^"]*)")?""")
        val episodes = ep.findAll(ehtml).map { m ->
            val number = m.groupValues[2].ifBlank { "0" }
            Episode(number = number, id = m.groupValues[1], title = m.groupValues[3].ifBlank { "Episode $number" })
        }.sortedBy { it.number.toDoubleOrNull() ?: Double.MAX_VALUE }.toList()
        val pageTitle = runCatching {
            val ph = get("$BASE/$id")
            Regex("""<h2[^>]*class="[^"]*film-name[^"]*"[^>]*>.*?<a[^>]*>([^<]+)</a>""", RegexOption.DOT_MATCHES_ALL).find(ph)?.groupValues?.get(1)?.trim()
        }.getOrNull() ?: slug.replace('-', ' ')
        SeriesDetail(id = id, title = pageTitle, kind = if (episodes.size <= 1) "movie" else "series", seasons = listOf(Season(1, episodes)))
    }

    override suspend fun resolveStreams(episode: Episode, showId: String, translation: String): List<StreamOption> = withContext(Dispatchers.IO) {
        val serversJson = JSONObject(get("$BASE/ajax/v2/episode/servers?episodeId=${episode.id}"))
        val shtml = serversJson.optString("html", "")
        val server = Regex("""<div[^>]+class="[^"]*server-item[^"]*"[^>]*data-type="([^"]+)"[^>]*data-id="([^"]+)"""")
        val pref = if (translation == "dub") "dub" else "sub"
        val servers = server.findAll(shtml).map { it.groupValues[1] to it.groupValues[2] }.toList()
        val sid = servers.firstOrNull { it.first == pref }?.second ?: servers.firstOrNull()?.second ?: throw Exception("No HiAnime server found")
        val src = JSONObject(get("$BASE/ajax/v2/episode/sources?id=$sid"))
        val link = src.optString("link", "")
        val direct = mutableListOf<StreamOption>()
        val srcArr = src.optJSONArray("sources")
        if (srcArr != null) {
            for (i in 0 until srcArr.length()) {
                val u = srcArr.optJSONObject(i)?.optString("file") ?: continue
                if (u.isNotBlank()) direct.add(StreamOption(null, u, u.contains(".m3u8"), REFERER, mapOf("User-Agent" to UA)))
            }
        }
        if (direct.isNotEmpty()) direct else listOf(StreamOption(null, link, link.contains(".m3u8"), REFERER, mapOf("User-Agent" to UA)))
    }

    private fun get(url: String): String {
        val req = Request.Builder().url(url).header("Referer", REFERER).header("User-Agent", UA).get().build()
        client.newCall(req).execute().use { r -> if (!r.isSuccessful) throw Exception("HiAnime HTTP ${r.code}"); return r.body?.string() ?: "" }
    }
    companion object {
        private const val BASE = "https://hianime.fm"
        private const val REFERER = "$BASE/"
        private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:150.0) Gecko/20100101 Firefox/150.0"
        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    }
}
