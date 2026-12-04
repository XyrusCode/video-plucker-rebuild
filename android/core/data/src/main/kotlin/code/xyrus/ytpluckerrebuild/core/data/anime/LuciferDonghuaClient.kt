package code.xyrus.ytpluckerrebuild.core.data.anime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class LuciferDonghuaClient : AnimeExtractor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun search(query: String, translation: String): List<AnimeSearchResult> =
        withContext(Dispatchers.IO) {
            val url = "$BASE/?s=${urlencode(query)}"
            val html = get(url)

            val cardPattern = Regex("""<article\s+class="bs"[^>]*>(.*?)</article>""", RegexOption.DOT_MATCHES_ALL)
            val linkPattern = Regex("""<a\s+href="([^"]+)"[^>]*title="([^"]*)"[^>]*>""")
            val imgPattern = Regex("""<img\s+[^>]*src="([^"]+)"[^>]*>""")
            val typePattern = Regex("""<span\s+class="typez">([^<]*)</span>""")

            cardPattern.findAll(html).mapNotNull { cardMatch ->
                val card = cardMatch.groupValues[1]
                val link = linkPattern.find(card) ?: return@mapNotNull null
                val href = link.groupValues[1]
                val title = link.groupValues[2]
                if (title.isBlank()) return@mapNotNull null

                val poster = imgPattern.find(card)?.groupValues?.get(1)?.let { stripPhoton(it) }
                val typeTxt = typePattern.find(card)?.groupValues?.get(1)?.trim() ?: ""
                val kind = if (typeTxt.equals("movie", ignoreCase = true) || title.contains("[Movie]")) {
                    "movie"
                } else {
                    "series"
                }

                AnimeSearchResult(
                    id = href,
                    title = title,
                    poster = poster,
                    kind = kind,
                    site = AnimeSite.LUCIFER_DONGHUA,
                )
            }.toList()
        }

    override suspend fun detail(id: String, translation: String): SeriesDetail =
        withContext(Dispatchers.IO) {
            // id is the /anime/<slug>/ page URL
            val html = get(id)

            val titlePattern = Regex("""<h1\s+class="entry-title"[^>]*>([^<]+)</h1>""")
            val title = titlePattern.find(html)?.groupValues?.get(1)?.trim() ?: "(untitled)"

            val epPattern = Regex("""<div\s+class="eplister"[^>]*>.*?</div>""", RegexOption.DOT_MATCHES_ALL)
            val epBlock = epPattern.find(html)?.value ?: ""

            val liPattern = Regex("""<li[^>]*>.*?<a\s+href="([^"]+)"[^>]*>.*?</a>.*?</li>""", RegexOption.DOT_MATCHES_ALL)
            val numPattern = Regex("""<span\s+class="epl-num">([^<]*)</span>""")
            val ttlPattern = Regex("""<span\s+class="epl-title">([^<]*)</span>""")

            val episodes = liPattern.findAll(epBlock).mapNotNull { liMatch ->
                val liHtml = liMatch.value
                val href = Regex("""href="([^"]+)""").find(liHtml)?.groupValues?.get(1) ?: return@mapNotNull null
                val num = numPattern.find(liHtml)?.groupValues?.get(1)?.trim() ?: return@mapNotNull null
                val number = cleanEpnum(num)
                if (number.isBlank()) return@mapNotNull null
                val epTitle = ttlPattern.find(liHtml)?.groupValues?.get(1)?.trim()
                Episode(number = number, id = href, title = epTitle)
            }.sortedBy { it.number.toDoubleOrNull() ?: Double.MAX_VALUE }.toList()

            val kind = if (episodes.size <= 1) "movie" else "series"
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
        // episode.id is the episode page URL
        val html = get(episode.id)

        // Read server dropdown options
        val optionPattern = Regex("""<option\s+value="([^"]+)"[^>]*>([^<]*)</option>""")
        val selectPattern = Regex("""<select\s+class="mirror"[^>]*>(.*?)</select>""", RegexOption.DOT_MATCHES_ALL)
        val selectBlock = selectPattern.find(html)?.value ?: ""

        val servers = optionPattern.findAll(selectBlock)
            .map { it.groupValues[1] to it.groupValues[2].uppercase() }
            .filter { it.first.isNotBlank() }
            .sortedBy { hostRank(it.second) }
            .toList()

        // Try servers best-first, find iframe in #pembed
        var iframe: String? = null
        for ((rank, value) in servers) {
            if (hostRank(rank) == U8_MAX) continue
            try {
                val pageHtml = get(value)
                val src = pembedIframe(pageHtml)
                if (src != null) {
                    iframe = src
                    break
                }
            } catch (_: Exception) {
                continue
            }
        }

        // Fall back to iframe on base page
        if (iframe == null) {
            iframe = pembedIframe(html)
        }

        if (iframe == null) {
            throw Exception("No playable server for this episode")
        }

        val url = normalizeEmbed(iframe)
        listOf(
            StreamOption(
                height = null,
                url = url,
                isHls = false,
                referer = REFERER,
                headers = mapOf("User-Agent" to USER_AGENT),
            ),
        )
    }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Referer", REFERER)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            throw Exception("LuciferDonghua HTTP ${response.code}")
        }
        return response.body?.string() ?: throw Exception("Empty response")
    }

    companion object {
        private const val BASE = "https://luciferdonghua.in"
        private const val REFERER = "$BASE/"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:150.0) Gecko/20100101 Firefox/150.0"
        private const val U8_MAX = 255

        private fun hostRank(label: String): Int = when {
            label.contains("RUMBLE") -> 0
            label.contains("OK.RU") || label.contains("OKRU") -> 1
            label.contains("DAILYMOTION") -> 2
            label.contains("VID HIDE") || label.contains("VIDHIDE") -> 3
            label.contains("STREAM SB") || label.contains("STREAMSB") -> U8_MAX
            else -> 4
        }

        private fun pembedIframe(html: String): String? {
            // Try iframe in #pembed first
            val iframePattern = Regex("""<div\s+id="pembed"[^>]*>\s*<iframe[^>]+src="([^"]+)"""", RegexOption.IGNORE_CASE)
            val src = iframePattern.find(html)?.groupValues?.get(1)
            if (!src.isNullOrBlank()) return src

            // Fallback: script tag with data-video attribute (Dailymotion player)
            // The tag looks like: <script src="...dailymotion...js" data-video="VIDEO_ID"></script>
            val scriptPattern = Regex("""<script[^>]+src="[^"]*dailymotion[^"]*"[^>]+data-video="([^"]+)"[^>]*>""", RegexOption.IGNORE_CASE)
            val videoId = scriptPattern.find(html)?.groupValues?.get(1)
            if (!videoId.isNullOrBlank()) {
                return "https://www.dailymotion.com/video/$videoId"
            }

            // Also try meta embedUrl
            val embedUrlPattern = Regex("""<meta[^>]+itemprop="embedUrl"[^>]+content="([^"]*dailymotion[^"]*)"""", RegexOption.IGNORE_CASE)
            val embedUrl = embedUrlPattern.find(html)?.groupValues?.get(1)
            if (!embedUrl.isNullOrBlank()) {
                return embedUrl
            }

            return null
        }

        private fun normalizeEmbed(src: String): String {
            val url = if (src.startsWith("//")) "https:$src" else src
            if (url.contains("dailymotion.com")) {
                val vid = urlParam(url, "video")
                if (vid != null) return "https://www.dailymotion.com/video/$vid"
            }
            return url
        }

        private fun urlParam(url: String, key: String): String? {
            val query = url.split('?').getOrNull(1) ?: return null
            for (pair in query.split('&')) {
                val parts = pair.split('=', limit = 2)
                if (parts[0] == key && parts.size > 1) {
                    return parts[1].split('&', '#').first()
                }
            }
            return null
        }

        private fun cleanEpnum(raw: String): String =
            raw.trim().takeWhile { it.isDigit() || it == '.' }

        private fun stripPhoton(src: String): String =
            src.split('?').first()

        private fun urlencode(s: String): String =
            URLEncoder.encode(s, "UTF-8")
    }
}
