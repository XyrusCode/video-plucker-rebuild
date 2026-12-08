package code.xyrus.ytpluckerrebuild.core.data.bookmarks

import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import code.xyrus.ytpluckerrebuild.core.domain.repository.BookmarkSnapshot
import code.xyrus.ytpluckerrebuild.core.domain.repository.BookmarksRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Reads saved videos straight from each site's own web endpoints, using the cookies already
 * stored for that site.
 *
 * No new dependency and no new permission: these are the same hosts the in-app browser already
 * talks to.
 */
class BookmarksRepositoryImpl(
    private val preferences: AppPreferences,
    private val client: OkHttpClient = defaultClient(),
) : BookmarksRepository {

    override suspend fun fetch(
        sites: Set<BookmarkSite>,
        youtubeListId: String,
    ): BookmarkSnapshot = withContext(Dispatchers.IO) {
        // Sites are independent, so they're read concurrently — the tab waits one round-trip's
        // latency instead of one per site. coroutineScope keeps a thrown failure from cancelling
        // siblings; each read is wrapped in runCatching anyway.
        coroutineScope {
            val results = BookmarkSite.entries
                .filter { it in sites }
                .map { site -> site to async { runCatching { fetchSite(site, youtubeListId) } } }
                .map { (site, deferred) -> site to deferred.await() }

            val items = mutableListOf<BookmarkItem>()
            val failures = mutableMapOf<BookmarkSite, String>()
            val truncated = mutableSetOf<BookmarkSite>()
            for ((site, result) in results) {
                result
                    .onSuccess { (fetched, wasTruncated) ->
                        items += fetched
                        if (wasTruncated) truncated += site
                    }
                    .onFailure { failures[site] = it.message ?: "Could not load $site" }
            }
            BookmarkSnapshot(items = items, failures = failures, truncated = truncated)
        }
    }

    private fun fetchSite(site: BookmarkSite, youtubeListId: String): FetchedList = when (site) {
        BookmarkSite.YOUTUBE -> fetchYouTubePlaylist(youtubeListId)
        BookmarkSite.TIKTOK -> FetchedList(fetchTikTok())
        BookmarkSite.TWITTER -> FetchedList(fetchTwitter())
        BookmarkSite.VK -> fetchVk()
    }

    override suspend fun youtubeLists(): Result<List<BookmarkList>> = withContext(Dispatchers.IO) {
        runCatching {
            val cookies = requireCookies(BookmarkSite.YOUTUBE)
            val sapiSid = youtubeSapiSid(cookies)
            val builtIn = listOf(
                BookmarkList(YOUTUBE_WATCH_LATER, "Watch Later", builtIn = true),
                BookmarkList(YOUTUBE_LIKED, "Liked videos", builtIn = true),
            )
            // Best effort: a failure here still leaves Watch Later and Liked usable.
            val own = runCatching {
                val body = innerTubePost(
                    path = "/browse",
                    payload = JSONObject().put("browseId", YOUTUBE_PLAYLISTS_BROWSE_ID),
                    cookies = cookies,
                    sapiSid = sapiSid,
                    referer = "https://www.youtube.com/feed/playlists",
                )
                BookmarksParser.parseYouTubePlaylists(body)
            }.getOrDefault(emptyList())
            builtIn + own
        }
    }

    // -----------------------------------------------------------------------------------
    // Twitter / X
    // -----------------------------------------------------------------------------------

    private fun fetchTwitter(): List<BookmarkItem> {
        val cookies = requireCookies(BookmarkSite.TWITTER)
        val ct0 = cookies["ct0"] ?: throw notSignedIn(BookmarkSite.TWITTER)
        if (cookies["auth_token"].isNullOrBlank()) throw notSignedIn(BookmarkSite.TWITTER)

        // The bookmark timeline has no "videos only" switch of its own, so the search timeline
        // is queried with a `filter:videos` raw query — the request the bookmarks page makes when
        // that filter chip is on.
        val variables = JSONObject().apply {
            put("rawQuery", "filter:videos")
            put("count", 50)
            put("withDownvotePerspective", false)
        }
        val url = "https://x.com/i/api/graphql/$TWITTER_BOOKMARK_SEARCH/BookmarkSearchTimeline"
            .toHttpUrl()
            .newBuilder()
            .addQueryParameter("variables", variables.toString())
            .addQueryParameter("features", twitterFeatures().toString())
            .build()
            .toString()

        val body = getText(url, twitterHeaders(cookies, ct0))
        checkNoGraphqlErrors(body, BookmarkSite.TWITTER)
        return BookmarksParser.parseTwitterBookmarks(body)
    }

    private fun twitterFeatures(): JSONObject = JSONObject().apply {
        put("graphql_timeline_v2_bookmark_timeline", true)
        put("responsive_web_graphql_exclude_directive_enabled", true)
        put("responsive_web_graphql_timeline_navigation_enabled", true)
        put("tweetypie_unmention_optimization_enabled", true)
        put("responsive_web_edit_tweet_api_enabled", true)
        put("graphql_is_translatable_rweb_tweet_is_translatable_enabled", true)
        put("view_counts_everywhere_api_enabled", true)
        put("longform_notifs_consumption_enabled", true)
        put("responsive_web_twitter_article_tweet_consumption_enabled", true)
        put("tweet_awards_web_tipping_enabled", false)
        put("freedom_of_speech_not_reached_appeal_enabled", true)
        put("standardized_nudges_misinfo", true)
        put("tweet_with_visibility_results_prefer_gql_limited_actions_policy_enabled", true)
        put("rweb_video_timestamps_enabled", true)
        put("longform_notifs_rich_text_read_enabled", true)
        put("responsive_web_enhance_cards_enabled", false)
    }

    private fun twitterHeaders(cookies: Map<String, String>, ct0: String) = mapOf(
        "authorization" to "Bearer $X_BEARER_TOKEN",
        "x-csrf-token" to ct0,
        "x-twitter-active-user" to "yes",
        "x-twitter-auth-type" to "OAuth2Session",
        "x-twitter-client-language" to "en",
        "user-agent" to DESKTOP_USER_AGENT,
        "cookie" to cookieHeader(cookies),
        "referer" to "https://x.com/i/bookmarks",
    )

    private fun checkNoGraphqlErrors(body: String, site: BookmarkSite) {
        val errors = runCatching { JSONObject(body).optJSONArray("errors") }.getOrNull()
        if (errors == null || errors.length() == 0) return
        val message = errors.optJSONObject(0)?.optString("message")?.takeIf { it.isNotBlank() }
        throw IllegalStateException("${site.label}: ${message ?: "request rejected"}")
    }

    // -----------------------------------------------------------------------------------
    // TikTok
    // -----------------------------------------------------------------------------------

    /** Saved items if there are any, otherwise Liked ones. */
    private fun fetchTikTok(): List<BookmarkItem> {
        val cookies = requireCookies(BookmarkSite.TIKTOK)
        val secUid = cookies["sec_user_id"] ?: fetchTikTokSecUid(cookies)
            ?: throw notSignedIn(BookmarkSite.TIKTOK)

        val saved = fetchTikTokItemList(listEndpoint(LIST_COLLECT), LIST_COLLECT, cookies, secUid)
        if (saved.isNotEmpty()) return saved
        return fetchTikTokItemList(listEndpoint(LIST_FAVORITE), LIST_FAVORITE, cookies, secUid)
    }

    private fun fetchTikTokSecUid(cookies: Map<String, String>): String? = runCatching {
        val body = getText(
            url = "https://www.tiktok.com/passport/web/account/info/?aid=1988",
            headers = tiktokHeaders(cookies),
        )
        JSONObject(body).optJSONObject("data")?.optString("sec_user_id")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun fetchTikTokItemList(
        endpoint: String,
        listKey: String,
        cookies: Map<String, String>,
        secUid: String,
    ): List<BookmarkItem> {
        val url = endpoint.toHttpUrl().newBuilder()
            .addQueryParameter("aid", "1988")
            .addQueryParameter("app_language", "en")
            .addQueryParameter("app_name", "tiktok_web")
            .addQueryParameter("count", "30")
            .addQueryParameter("cursor", "0")
            .addQueryParameter("secUid", secUid)
            .addQueryParameter("coverFormat", "2")
            .build()
            .toString()

        return BookmarksParser.parseTikTokItemList(getText(url, tiktokHeaders(cookies)), listKey)
    }

    private fun listEndpoint(listKey: String): String =
        if (listKey == LIST_FAVORITE) TIKTOK_FAVORITE_LIST else TIKTOK_COLLECT_LIST

    private fun tiktokHeaders(cookies: Map<String, String>) = mapOf(
        "user-agent" to DESKTOP_USER_AGENT,
        "cookie" to cookieHeader(cookies),
        "referer" to "https://www.tiktok.com/",
    )

    // -----------------------------------------------------------------------------------
    // VK
    // -----------------------------------------------------------------------------------

    /**
     * Reads the saved-video list through VK's API.
     *
     * The Watch Later page cannot be scraped: m.vk.com/watch-later answers a signed-in client
     * with a login form and no video anchors. The session cookie is exchanged for a web access
     * token on vkvideo.ru, then fave.get pages the list on api.vk.com (api.vkvideo.ru rejects the
     * method). VK and vkvideo share one login, so either session cookie is accepted.
     */
    private fun fetchVk(): FetchedList {
        val cookies = requireCookies(BookmarkSite.VK)
        if (cookies["remixsid"].isNullOrBlank() && cookies["remixdsid"].isNullOrBlank()) {
            throw notSignedIn(BookmarkSite.VK)
        }

        val token = fetchVkAccessToken(cookies)
        val collector = VkFaveCollector()
        var keepGoing = true
        while (keepGoing) {
            val body = getText(
                url = vkFaveUrl(token, collector.nextOffset),
                headers = mapOf("user-agent" to DESKTOP_USER_AGENT),
                // VK bounces rather than answers when it thinks the client is a bot.
                blockedRedirect = VK_RATE_LIMITED,
            )
            val page = VkFaveApi.parsePage(body)
            if (page.errorCode != null || page.errorMessage != null) {
                throw vkApiError(page.errorCode, page.errorMessage)
            }
            keepGoing = collector.accept(page)
        }
        return FetchedList(collector.items, truncated = collector.truncated)
    }

    /**
     * Exchanges the VK session cookie for the web access token the API calls use.
     *
     * The token is a credential: it is returned to the caller and never logged or put into an
     * error message.
     */
    private fun fetchVkAccessToken(cookies: Map<String, String>): String {
        val body = request(blockedRedirect = VK_RATE_LIMITED) {
            Request.Builder()
                .url(VK_WEB_TOKEN_URL)
                .header("user-agent", DESKTOP_USER_AGENT)
                .header("cookie", cookieHeader(cookies))
                .header("referer", "https://vkvideo.ru/")
                .post(
                    FormBody.Builder()
                        .add("version", "1")
                        .add("app_id", VK_WEB_APP_ID)
                        .build(),
                )
                .build()
        }
        VkFaveApi.parseWebToken(body)?.let { return it }
        if (isVkChallenge(body)) throw IllegalStateException("${BookmarkSite.VK.label}: $VK_CHALLENGE")
        throw notSignedIn(BookmarkSite.VK)
    }

    private fun vkFaveUrl(token: String, offset: Int): String =
        VK_FAVE_URL.toHttpUrl().newBuilder()
            .addQueryParameter(VK_ACCESS_TOKEN, token)
            .addQueryParameter("item_type", "video")
            .addQueryParameter("count", VkFaveApi.PAGE_SIZE.toString())
            .addQueryParameter("offset", offset.toString())
            .addQueryParameter("v", VK_API_VERSION)
            .build()
            .toString()

    /** VK API error codes that have a message of their own; the rest surface VK's text. */
    private fun vkApiError(code: Int?, message: String?): IllegalStateException = when (code) {
        VK_ERROR_TOO_MANY -> IllegalStateException(VK_RATE_LIMITED)
        VK_ERROR_CAPTCHA -> IllegalStateException("${BookmarkSite.VK.label}: $VK_CHALLENGE")
        VK_ERROR_AUTH -> notSignedIn(BookmarkSite.VK)
        else -> IllegalStateException("${BookmarkSite.VK.label}: ${message ?: "request failed"}")
    }

    // -----------------------------------------------------------------------------------
    // YouTube (INNERTUBE)
    // -----------------------------------------------------------------------------------

    /**
     * Reads a YouTube list, following continuations up to [YOUTUBE_MAX_PAGES].
     *
     * A long Watch Later list runs to thousands of items and the tab only needs enough to
     * browse and pluck from, so the read is capped and the cap is reported back rather than
     * letting the list look complete when it isn't.
     */
    private fun fetchYouTubePlaylist(listId: String): FetchedList {
        val cookies = requireCookies(BookmarkSite.YOUTUBE)
        val sapiSid = youtubeSapiSid(cookies)

        val items = mutableListOf<BookmarkItem>()
        val seen = mutableSetOf<String>()
        var continuation: String? = null
        var page = 0
        do {
            // A continuation request carries the token *instead of* a browseId — YouTube
            // rejects the two together.
            val next = continuation
            val payload = if (next == null) {
                JSONObject().put("browseId", "VL$listId")
            } else {
                JSONObject().put("continuation", next)
            }
            val body = innerTubePost(
                path = "/browse",
                payload = payload,
                cookies = cookies,
                sapiSid = sapiSid,
                referer = "https://www.youtube.com/playlist?list=$listId",
            )
            BookmarksParser.innertubeError(body)?.let {
                throw IllegalStateException("YouTube: $it")
            }
            val parsed = BookmarksParser.parseYouTubePlaylistPage(body, listId)
            parsed.videos.forEach { if (seen.add(it.id)) items += it }
            continuation = parsed.continuation
            page++
        } while (continuation != null && page < YOUTUBE_MAX_PAGES)

        return FetchedList(items, truncated = continuation != null)
    }

    /**
     * SAPISIDHASH = "SAPISIDHASH {timestamp}_{sha1(timestamp + ' ' + SAPISID + ' ' + origin)}",
     * the auth header YouTube's own JS sends.
     */
    private fun innerTubePost(
        path: String,
        payload: JSONObject,
        cookies: Map<String, String>,
        sapiSid: String,
        referer: String,
    ): String = request {
        Request.Builder()
            .url("https://www.youtube.com/youtubei/v1$path")
            .header("Authorization", sapisidHash(sapiSid))
            .header("X-Goog-AuthUser", "0")
            .header("X-Origin", YOUTUBE_ORIGIN)
            .header("X-YouTube-Client-Name", "1")
            .header("X-YouTube-Client-Version", INNERTUBE_CLIENT_VERSION)
            .header("Origin", YOUTUBE_ORIGIN)
            .header("Content-Type", "application/json")
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("cookie", cookieHeader(cookies))
            .header("referer", referer)
            .post(
                JSONObject().apply {
                    put(
                        "context",
                        JSONObject().apply {
                            put(
                                "client",
                                JSONObject().apply {
                                    put("clientName", "WEB")
                                    put("clientVersion", INNERTUBE_CLIENT_VERSION)
                                    put("hl", "en")
                                    put("gl", "US")
                                },
                            )
                        },
                    )
                    payload.keys().forEach { key ->
                        when (val value = payload.opt(key)) {
                            is JSONObject -> put(key, value)
                            is JSONArray -> put(key, value)
                            null -> Unit
                            else -> put(key, value.toString())
                        }
                    }
                }.toString().toRequestBody(JSON),
            )
            .build()
    }

    private fun sapisidHash(sapiSid: String): String {
        val timestamp = System.currentTimeMillis() / 1000L
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$timestamp $sapiSid $YOUTUBE_ORIGIN".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestamp}_$digest"
    }

    /**
     * The cookie that authenticates INNERTUBE calls.
     *
     * It is HttpOnly, so an in-app Browser-tab login never captures it — only an imported
     * cookies.txt carries it, and without it every call is treated as signed out.
     */
    private fun youtubeSapiSid(cookies: Map<String, String>): String =
        cookies["SAPISID"]
            ?: cookies["__Secure-3PAPISID"]
            ?: cookies["__Secure-1PAPISID"]
            ?: throw IllegalStateException(
                "YouTube needs an imported cookies.txt (Settings → Cookies). SAPISID is HttpOnly, " +
                    "so a Browser-tab login can't be used here.",
            )

    // -----------------------------------------------------------------------------------
    // Cookies & HTTP
    // -----------------------------------------------------------------------------------

    private fun requireCookies(site: BookmarkSite): Map<String, String> {
        val cookies = resolveCookieMap(site)
        if (cookies.isEmpty()) throw notSignedIn(site)
        return cookies
    }

    /**
     * Cookies for [site]: the browser-captured string first, then an imported cookies.txt.
     *
     * The file is applied second on purpose — it was exported from a real browser, so it
     * carries the HttpOnly session cookies (`SAPISID`, `auth_token`, `remixsid`) that
     * `CookieManager` can't see, and those must win.
     */
    private fun resolveCookieMap(site: BookmarkSite): Map<String, String> {
        val cookies = mutableMapOf<String, String>()
        preferences.getCookies(site.key)
            ?.takeIf { it.isNotBlank() }
            ?.let { parseCookieString(it, cookies) }
        preferences.getCookieFilePath(site.key)
            ?.let { path -> File(path).takeIf { it.isFile } }
            ?.let { parseNetscapeCookies(it, cookies) }
        return cookies
    }

    private fun parseNetscapeCookies(file: File, out: MutableMap<String, String>) {
        runCatching {
            file.forEachLine { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachLine
                val fields = trimmed.split("\t")
                if (fields.size >= 7) {
                    val name = fields[5].trim()
                    if (name.isNotEmpty()) out[name] = fields[6].trim()
                }
            }
        }
    }

    private fun parseCookieString(raw: String, out: MutableMap<String, String>) {
        raw.split(";").forEach { part ->
            val separator = part.indexOf('=')
            if (separator > 0) {
                val name = part.substring(0, separator).trim()
                if (name.isNotEmpty()) out[name] = part.substring(separator + 1).trim()
            }
        }
    }

    private fun cookieHeader(cookies: Map<String, String>): String =
        cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }

    private fun getText(
        url: String,
        headers: Map<String, String>,
        blockedRedirect: String? = null,
    ): String = request(blockedRedirect) {
        Request.Builder().url(url).applyHeaders(headers).build()
    }

    /** OkHttp's `headers(...)` only takes a built [okhttp3.Headers], so apply them one by one. */
    private fun Request.Builder.applyHeaders(headers: Map<String, String>): Request.Builder = apply {
        headers.forEach { (name, value) -> header(name, value) }
    }

    /**
     * Runs [build], returns the body, and fails loudly on any non-2xx status.
     *
     * [blockedRedirect] replaces the status message for a 3xx, because redirects are off (see
     * [defaultClient]) and a redirect here is the site refusing to answer rather than a page
     * that moved.
     */
    private fun request(blockedRedirect: String? = null, build: () -> Request): String =
        client.newCall(build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    if (response.isRedirect && blockedRedirect != null) blockedRedirect
                    else "HTTP ${response.code} from the site",
                )
            }
            body
        }

    private fun notSignedIn(site: BookmarkSite) = IllegalStateException(
        "Not signed in to ${site.label}. Log in via the Browser tab, or import that site's cookies.txt.",
    )

    /** Items from one site, plus whether the read stopped early. */
    private data class FetchedList(val items: List<BookmarkItem>, val truncated: Boolean = false)

    companion object {
        /**
         * One client for all four reads, deliberately unable to hammer a site.
         *
         * Redirects are off because a single read must stay a single request. VK answers a client
         * it does not like with a redirect chain that never settles, and OkHttp followed all 20 of
         * its MAX_FOLLOW_UPS back to back with no delay: one tab entry became 21 requests, which
         * is what tripped VK's flood control and produced the useless "Too many follow-up
         * requests: 21" instead of an answer. Off, the chain stops at hop one, a 3xx arrives as a
         * readable error, and there is no second hop for a session cookie to leak over (OkHttp
         * strips `Authorization` across hosts but keeps `cookie`, so a followed redirect would
         * hand the full `remixsid` to whatever host VK picked).
         *
         * Transparent retries are off for the same reason: quietly re-sending a request to an
         * endpoint that has already said no amplifies the flood instead of answering it.
         */
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .build()

        const val YOUTUBE_WATCH_LATER = "WL"
        const val YOUTUBE_LIKED = "LL"

        /** List keys travelling on [BookmarkItem.listKey] so removal targets the same list. */
        const val LIST_COLLECT = "collect"
        const val LIST_FAVORITE = "favorite"

        private const val YOUTUBE_MAX_PAGES = 5
        private const val YOUTUBE_PLAYLISTS_BROWSE_ID = "FEmy_playlists"
        private const val YOUTUBE_ORIGIN = "https://www.youtube.com"

        /** INNERTUBE tolerates an older WEB client version for browse calls. */
        private const val INNERTUBE_CLIENT_VERSION = "2.20240101.01.00"

        // X: operation names are durable; the query ids rotate with the web bundle.
        private const val TWITTER_BOOKMARK_SEARCH = "vqbH512y_Emfr0P4rXJ0Lw"

        /** The public web-app bearer token every browser sends. Not a secret. */
        private const val X_BEARER_TOKEN =
            "AAAAAAAAAAAAAAAAAAAAANRILgAAAAAAnNwIzUejRCOuH5E6I8xnZz4puTs%3D" +
                "1Zv7ttfk8LF81IUq16cHjhLTvJu4FA33AGWWjCpTnA"

        private const val TIKTOK_COLLECT_LIST = "https://www.tiktok.com/api/user/collect/item_list/"
        private const val TIKTOK_FAVORITE_LIST = "https://www.tiktok.com/api/favorite/item_list/"

        private const val VK_RATE_LIMITED =
            "VK is rate limiting requests. Wait a minute, then refresh."

        internal const val VK_CHALLENGE =
            "VK is asking to confirm you are not a robot. Wait a minute, then refresh."

        // VK Saved: the session cookie buys a web token on vkvideo.ru, and fave.get runs on
        // api.vk.com (api.vkvideo.ru answers "Unknown method passed").
        private const val VK_WEB_TOKEN_URL = "https://vkvideo.ru/al_video.php?act=web_token"
        private const val VK_WEB_APP_ID = "52461373"
        private const val VK_FAVE_URL = "https://api.vk.com/method/fave.get"

        /** A recent VK API version; fave.get does not depend on a specific one. */
        private const val VK_API_VERSION = "5.199"
        private const val VK_ACCESS_TOKEN = "access_token"
        private const val VK_ERROR_TOO_MANY = 6
        private const val VK_ERROR_CAPTCHA = 14
        private const val VK_ERROR_AUTH = 5

        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/120.0.0.0 Safari/537.36"

        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

/**
 * Markers of VK's bot check, which it serves with a plain 200.
 *
 * `showcaptcha` and `captcha` are VK's own asset and script names rather than prose, so they
 * survive a copy change; the last two catch the wording in English and Russian. The localisation
 * VK picks is not a contract, which is why the identifier-shaped markers lead. None of them
 * appear in ordinary token JSON, which is what keeps a successful exchange from reading as a
 * challenge.
 */
private val VK_CHALLENGE_MARKERS = listOf(
    "showcaptcha",
    "captcha",
    "confirm you are not a robot",
    "not a robot",
    "Подтвердите, что вы не робот",
)

/**
 * True when [body] is VK's bot check rather than the token response.
 *
 * Without this a challenge page reads as a missing token, so a rate-limited read reported
 * itself as "Not signed in" in the Saved tab. Kept narrow on purpose: a marker that also turns
 * up in a real response would replace a false "signed out" with a false "challenge".
 */
internal fun isVkChallenge(body: String): Boolean =
    VK_CHALLENGE_MARKERS.any { body.contains(it, ignoreCase = true) }
