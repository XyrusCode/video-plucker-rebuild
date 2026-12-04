package code.xyrus.ytpluckerrebuild.core.data.bookmarks

import org.json.JSONArray
import org.json.JSONObject
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import java.util.regex.Pattern

/**
 * Turns each site's response into [BookmarkItem]s.
 *
 * Pure functions over strings so every shape can be pinned down in unit tests — the network
 * layer stays in [BookmarksRepositoryImpl]. Every parser returns an empty list rather than
 * throwing when the payload doesn't match; the caller decides whether "nothing matched" is an
 * error.
 */
object BookmarksParser {

    // -----------------------------------------------------------------------------------
    // Twitter / X
    // -----------------------------------------------------------------------------------

    /** X stores bookmarks behind an auth-only GraphQL timeline. */
    fun parseTwitterBookmarks(jsonStr: String): List<BookmarkItem> {
        val items = mutableListOf<BookmarkItem>()
        runCatching {
            val instructions = JSONObject(jsonStr).twitterBookmarkInstructions()
                ?: return emptyList()

            for (i in 0 until instructions.length()) {
                val inst = instructions.optJSONObject(i) ?: continue
                val entries = inst.optJSONArray("entries") ?: continue
                for (j in 0 until entries.length()) {
                    val entry = entries.optJSONObject(j) ?: continue
                    val entryId = entry.optString("entryId")
                    if (!entryId.startsWith("tweet-")) continue

                    val result = entry.toTweetResult() ?: continue
                    val legacy = result.optJSONObject("legacy") ?: continue
                    val tweetId = legacy.optString("id_str").ifBlank { entryId.removePrefix("tweet-") }

                    val entities = legacy.optJSONObject("extended_entities")
                        ?: legacy.optJSONObject("entities")
                    val thumbnail = entities?.optJSONArray("media")
                        ?.optJSONObject(0)
                        ?.optString("media_url_https")
                        ?.takeIf { it.isNotBlank() && !it.contains("t.co") }

                    items.add(
                        BookmarkItem(
                            id = tweetId,
                            site = BookmarkSite.TWITTER,
                            url = "https://x.com/i/status/$tweetId",
                            title = legacy.optString("full_text").ifBlank { "X post" },
                            author = result.optAuthorLabel(),
                            thumbnailUrl = thumbnail,
                        )
                    )
                }
            }
        }
        return items
    }

    /**
     * The bookmark timeline's instructions, from whichever of X's two response shapes arrived:
     * the plain `Bookmarks` operation nests under `bookmark_timeline`, while the
     * `BookmarkSearchTimeline` operation used for `filter:videos` nests under
     * `search_by_raw_query.bookmarks_search_timeline`.
     */
    private fun JSONObject.twitterBookmarkInstructions(): JSONArray? {
        val data = optJSONObject("data") ?: return null
        val timeline = data.optJSONObject("bookmark_timeline")
            ?: data.optJSONObject("search_by_raw_query")?.optJSONObject("bookmarks_search_timeline")
            ?: return null
        return timeline.optJSONObject("timeline")?.optJSONArray("instructions")
    }

    private fun JSONObject.toTweetResult(): JSONObject? {
        val result = optJSONObject("content")
            ?.optJSONObject("itemContent")
            ?.optJSONObject("tweet_results")
            ?.optJSONObject("result")
            ?: return null
        // Unhydrated tweets arrive wrapped in a { tweet: ... } / { tweetWithVisibilityResults: ... } box.
        return result.optJSONObject("tweet")
            ?: result.optJSONObject("tweetWithVisibilityResults")?.optJSONObject("tweet")
            ?: result
    }

    private fun JSONObject.optAuthorLabel(): String? {
        val user = optJSONObject("core")
            ?.optJSONObject("user_results")
            ?.optJSONObject("result")
            ?: return null
        val legacy = user.optJSONObject("legacy")
        val name = legacy?.optString("name")?.takeIf { it.isNotBlank() }
        val handle = legacy?.optString("screen_name")?.takeIf { it.isNotBlank() }
            ?: user.optString("rest_id").takeIf { it.isNotBlank() }
        return when {
            name != null && handle != null -> "$name (@$handle)"
            name != null -> name
            handle != null -> "@$handle"
            else -> null
        }
    }

    // -----------------------------------------------------------------------------------
    // TikTok
    // -----------------------------------------------------------------------------------

    /**
     * @param listKey Which TikTok list this came from — "collect" (Saved) or "favorite"
     *   (Liked). Removal has to target the same list the item was read from.
     */
    fun parseTikTokItemList(jsonStr: String, listKey: String): List<BookmarkItem> {
        val items = mutableListOf<BookmarkItem>()
        runCatching {
            val arr = JSONObject(jsonStr).optJSONArray("itemList") ?: return emptyList()
            for (i in 0 until arr.length()) {
                val it = arr.optJSONObject(i) ?: continue
                val id = it.optString("id")
                if (id.isBlank()) continue

                val author = it.optJSONObject("author")
                val uniqueId = author?.optString("uniqueId").orEmpty()
                val nickname = author?.optString("nickname")?.takeIf { it.isNotBlank() }
                val authorLabel = when {
                    nickname != null && uniqueId.isNotBlank() -> "$nickname (@$uniqueId)"
                    uniqueId.isNotBlank() -> "@$uniqueId"
                    else -> nickname
                }

                val video = it.optJSONObject("video")
                val duration = video?.optInt("duration", 0) ?: 0
                val cover = video?.optString("cover")?.takeIf { it.isNotBlank() }

                items.add(
                    BookmarkItem(
                        id = id,
                        site = BookmarkSite.TIKTOK,
                        url = if (uniqueId.isNotBlank()) {
                            "https://www.tiktok.com/@$uniqueId/video/$id"
                        } else {
                            "https://www.tiktok.com/video/$id"
                        },
                        title = it.optString("desc").ifBlank { "TikTok video" },
                        author = authorLabel,
                        thumbnailUrl = cover,
                        durationSeconds = duration.takeIf { it > 0 },
                        listKey = listKey,
                    )
                )
            }
        }
        return items
    }

    // -----------------------------------------------------------------------------------
    // VK
    // -----------------------------------------------------------------------------------

    /**
     * VK's mobile favourites page has no JSON endpoint, so the video cards are lifted out of
     * the HTML. Best effort by nature: if VK changes the markup this returns an empty list,
     * which the UI reports as "nothing found" rather than pretending it loaded.
     */
    /**
     * VK's mobile favourites page has no JSON endpoint, so the video cards are lifted out of
     * the HTML. Best effort by nature: if VK changes the markup this returns an empty list,
     * which the UI reports as "nothing found" rather than pretending it loaded.
     *
     * Group 1 is the anchor's own attributes (VK puts the title there, not on the image), group 2
     * is the object id including its sign (`-123_456` is a clip), group 3 the attributes after
     * href, group 4 the card body.
     */
    fun parseVkFaveHtml(html: String): List<BookmarkItem> {
        val items = mutableListOf<BookmarkItem>()
        val link = Pattern.compile(
            """<a([^>]*?)href=["']/(?:video|clip|videos)?(-?\d+_\d+)["']([^>]*)>([\s\S]{0,800}?)</a>""",
            Pattern.CASE_INSENSITIVE,
        )
        val seen = mutableSetOf<String>()
        val m = link.matcher(html)
        while (m.find()) {
            val id = m.group(2) ?: continue
            if (!seen.add(id)) continue

            val attributes = "${m.group(1).orEmpty()} ${m.group(3).orEmpty()}"
            val body = m.group(4).orEmpty()

            items.add(
                BookmarkItem(
                    id = id,
                    site = BookmarkSite.VK,
                    // VK serves both videos and clips from the /video<id> form.
                    url = "https://vk.com/video$id",
                    title = attribute(attributes, "title")
                        ?: attribute(body, "alt")
                        ?: "VK video $id",
                    thumbnailUrl = attribute(body, "src")?.takeIf { it.startsWith("http") },
                )
            )
        }
        return items
    }

    private fun attribute(html: String, name: String): String? =
        Pattern.compile("""$name=["']([^"']+)["']""", Pattern.CASE_INSENSITIVE)
            .matcher(html)
            .let { if (it.find()) it.group(1)?.takeIf { value -> value.isNotBlank() } else null }

    // -----------------------------------------------------------------------------------
    // YouTube (INNERTUBE)
    // -----------------------------------------------------------------------------------

    /**
     * One page of an INNERTUBE `/browse` playlist response.
     *
     * @param continuation token for the next page, or null when the list is exhausted.
     */
    data class YouTubePage(
        val videos: List<BookmarkItem> = emptyList(),
        val continuation: String? = null,
    )

    /**
     * Reads playlist entries out of an INNERTUBE `/browse` response.
     *
     * Walked generically rather than by hardcoded path: Watch Later comes back under
     * `singleColumnBrowseResultsRenderer` while a normal playlist uses `twoColumn…`, and YouTube
     * has moved entries between `sectionList` / `itemSection` / plain `playlistVideoListRenderer`
     * wrappers before. Only the `contents` subtree and continuation actions are searched, so
     * header microdata can't leak in as videos.
     *
     * @param listId Playlist being read, kept on each item so removal targets the same list.
     */
    fun parseYouTubePlaylistPage(jsonStr: String, listId: String): YouTubePage {
        val items = mutableListOf<BookmarkItem>()
        var continuation: String? = null
        runCatching {
            val json = JSONObject(jsonStr)
            val seen = mutableSetOf<String>()

            val collectVideos: (String, JSONObject) -> Unit = { key, value ->
                if (key == "playlistVideoRenderer") {
                    val videoId = value.optString("videoId")
                    if (videoId.isNotBlank() && seen.add(videoId)) {
                        items.add(value.toBookmarkItem(listId))
                    }
                }
            }
            walkRenderers(json.opt("contents"), collectVideos)
            walkRenderers(json.opt("onResponseReceivedActions"), collectVideos)

            // The next-page token lives wherever YouTube put it this time, so look once at the
            // whole response instead of guessing the container.
            walkRenderers(json) { key, value ->
                if (key == "continuationItemRenderer" && continuation == null) {
                    continuation = value.optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token")
                        ?.takeIf { it.isNotBlank() }
                }
            }
        }
        return YouTubePage(items, continuation)
    }

    private fun JSONObject.toBookmarkItem(listId: String): BookmarkItem {
        val videoId = optString("videoId")
        val title = optJSONObject("title")?.firstRun()
            ?: optJSONObject("headline")?.firstRun()
            ?: "YouTube video"
        val channel = optJSONObject("shortBylineText")?.firstRun()
            ?: optJSONObject("longBylineText")?.firstRun()

        var thumbnail: String? = null
        optJSONObject("thumbnail")?.optJSONArray("thumbnails")?.let { arr ->
            for (i in 0 until arr.length()) {
                thumbnail = arr.optJSONObject(i)?.optString("url") ?: thumbnail
            }
        }

        // setVideoId identifies this playlist *entry* rather than the video, which is what keeps
        // two copies of the same video in one list distinguishable.
        val entryId = optString("setVideoId").takeIf { it.isNotBlank() }

        return BookmarkItem(
            id = entryId ?: videoId,
            site = BookmarkSite.YOUTUBE,
            url = "https://www.youtube.com/watch?v=$videoId",
            title = title,
            author = channel,
            thumbnailUrl = thumbnail,
            durationSeconds = optString("lengthSeconds").toIntOrNull(),
            listKey = listId,
        )
    }

    /** Reads the signed-in account's own playlists out of a `FEmy_playlists` browse response. */
    fun parseYouTubePlaylists(jsonStr: String): List<BookmarkList> {
        val lists = mutableListOf<BookmarkList>()
        val seen = mutableSetOf<String>()
        runCatching {
            walkRenderers(JSONObject(jsonStr).optJSONObject("contents")) { key, value ->
                when (key) {
                    "playlistRenderer" -> {
                        val id = value.optString("playlistId")
                        val label = value.optJSONObject("title")?.text()
                        if (id.isNotBlank() && seen.add(id)) lists.add(BookmarkList(id, label ?: "Playlist $id"))
                    }
                    // Newer responses model the same card as a generic lockup, whose title lives
                    // at metadata.lockupMetadataViewModel.title.content (a plain string).
                    "lockupViewModel" -> {
                        val id = value.optString("contentId")
                        if (id.startsWith("PL") && seen.add(id)) {
                            val title = value.optJSONObject("metadata")
                                ?.optJSONObject("lockupMetadataViewModel")
                                ?.optJSONObject("title")
                            val label = title?.optString("content")?.takeIf { it.isNotBlank() }
                                ?: title?.firstRun()
                            lists.add(BookmarkList(id, label ?: "Playlist $id"))
                        }
                    }
                }
            }
        }
        return lists
    }

    /**
     * The first error YouTube reports in an INNERTUBE response, or null when it accepted the
     * request. Mutation endpoints answer HTTP 200 with an `error` object rather than a failure
     * status, so without this a refused edit would look like a success.
     */
    fun innertubeError(jsonStr: String): String? = runCatching {
        val error = JSONObject(jsonStr).optJSONObject("error") ?: return@runCatching null
        val alerts = error.optJSONArray("alerts")
        val detail = (0 until (alerts?.length() ?: 0))
            .mapNotNull { alerts?.optJSONObject(it)?.optString("message") }
            .firstOrNull { it.isNotBlank() }
        val code = error.optInt("code", 0)
        detail ?: if (code != 0) "YouTube error $code" else null
    }.getOrNull()

    // -----------------------------------------------------------------------------------
    // Renderer walking
    // -----------------------------------------------------------------------------------

    /** Applies [onRenderer] to every `*Renderer` / `*ViewModel` object in the subtree. */
    private fun walkRenderers(root: Any?, onRenderer: (key: String, value: JSONObject) -> Unit) {
        when (root) {
            is JSONObject -> {
                root.keys().forEach { key ->
                    val value = root.opt(key)
                    if (value is JSONObject && (key.endsWith("Renderer") || key.endsWith("ViewModel"))) {
                        onRenderer(key, value)
                    }
                    walkRenderers(value, onRenderer)
                }
            }
            is JSONArray -> {
                for (i in 0 until root.length()) walkRenderers(root.opt(i), onRenderer)
            }
        }
    }

    /** First text of a `{"runs":[{"text":...}]}` or `{"simpleText":...}` object. */
    private fun JSONObject.firstRun(): String? =
        optJSONArray("runs")?.optJSONObject(0)?.optString("text")?.takeIf { it.isNotBlank() }
            ?: optString("simpleText").takeIf { it.isNotBlank() }

    private fun JSONObject.text(): String? =
        optJSONObject("simpleText")?.optString("text")?.takeIf { it.isNotBlank() }
            ?: firstRun()
}
