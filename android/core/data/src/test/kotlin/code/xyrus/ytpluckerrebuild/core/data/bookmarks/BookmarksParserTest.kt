package code.xyrus.ytpluckerrebuild.core.data.bookmarks

import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the response shapes each site actually returns, so a markup or field change shows up here
 * rather than as an empty Bookmarks tab on a device.
 */
class BookmarksParserTest {

    // -----------------------------------------------------------------------------------
    // Twitter / X
    // -----------------------------------------------------------------------------------

    @Test
    fun `x bookmark search timeline maps tweet entries`() {
        val items = BookmarksParser.parseTwitterBookmarks(
            """
            {
              "data": {
                "search_by_raw_query": {
                  "bookmarks_search_timeline": {
                    "timeline": {
                      "instructions": [
                        {
                          "type": "TimelineAddEntries",
                          "entries": [
                            {
                              "entryId": "tweet-2103111151299297617",
                              "content": {
                                "itemContent": {
                                  "tweet_results": {
                                    "result": {
                                      "legacy": {
                                        "id_str": "2103111151299297617",
                                        "full_text": "trying not to stress about it",
                                        "extended_entities": {
                                          "media": [
                                            { "media_url_https": "https://pbs.twimg.com/thumb.jpg" }
                                          ]
                                        }
                                      },
                                      "core": {
                                        "user_results": {
                                          "result": {
                                            "legacy": { "name": "Jane Doe", "screen_name": "janedoe" }
                                          }
                                        }
                                      }
                                    }
                                  }
                                }
                              }
                            }
                          ]
                        }
                      ]
                    }
                  }
                }
              }
            }
            """.trimIndent(),
        )

        assertEquals(1, items.size)
        val item = items[0]
        assertEquals("2103111151299297617", item.id)
        assertEquals(BookmarkSite.TWITTER, item.site)
        assertEquals("https://x.com/i/status/2103111151299297617", item.url)
        assertEquals("trying not to stress about it", item.title)
        assertEquals("Jane Doe (@janedoe)", item.author)
        assertEquals("https://pbs.twimg.com/thumb.jpg", item.thumbnailUrl)
    }

    @Test
    fun `x unwraps tweets nested under tweetWithVisibilityResults`() {
        val items = BookmarksParser.parseTwitterBookmarks(
            """
            {
              "data": {
                "bookmark_timeline": {
                  "timeline": {
                    "instructions": [
                      {
                        "entries": [
                          {
                            "entryId": "tweet-42",
                            "content": {
                              "itemContent": {
                                "tweet_results": {
                                  "result": {
                                    "tweetWithVisibilityResults": {
                                      "tweet": {
                                        "legacy": { "id_str": "42", "full_text": "nested" },
                                        "core": {
                                          "user_results": {
                                            "result": { "legacy": { "screen_name": "someone" } }
                                          }
                                        }
                                      }
                                    }
                                  }
                                }
                              }
                            }
                          }
                        ]
                      }
                    ]
                  }
                }
              }
            }
            """.trimIndent(),
        )

        assertEquals(1, items.size)
        assertEquals("42", items[0].id)
        assertEquals("nested", items[0].title)
        // Only a handle came back, so it is shown the way X writes it.
        assertEquals("@someone", items[0].author)
    }

    // -----------------------------------------------------------------------------------
    // TikTok
    // -----------------------------------------------------------------------------------

    @Test
    fun `tiktok item list maps videos and records the source list`() {
        val items = BookmarksParser.parseTikTokItemList(
            """
            {
              "statusCode": 0,
              "itemList": [
                {
                  "id": "7691046603003530529",
                  "desc": "let's get this right yk. #fyp #funny",
                  "author": { "uniqueId": "comedycentral", "nickname": "Comedy Central" },
                  "video": {
                    "duration": 11,
                    "cover": "https://p16-common-sign.tiktokcdn.com/cover.jpg"
                  }
                }
              ]
            }
            """.trimIndent(),
            listKey = "collect",
        )

        assertEquals(1, items.size)
        val item = items[0]
        assertEquals("7691046603003530529", item.id)
        assertEquals(BookmarkSite.TIKTOK, item.site)
        assertEquals("https://www.tiktok.com/@comedycentral/video/7691046603003530529", item.url)
        assertEquals("let's get this right yk. #fyp #funny", item.title)
        assertEquals("Comedy Central (@comedycentral)", item.author)
        assertEquals(11, item.durationSeconds)
        assertEquals("https://p16-common-sign.tiktokcdn.com/cover.jpg", item.thumbnailUrl)
        assertEquals("collect", item.listKey)
    }

    @Test
    fun `tiktok items without an id are skipped rather than listed blank`() {
        val items = BookmarksParser.parseTikTokItemList(
            """{ "itemList": [ { "desc": "no id" }, { "id": "7", "desc": "kept" } ] }""",
            listKey = "favorite",
        )

        assertEquals(1, items.size)
        assertEquals("7", items[0].id)
        assertEquals("favorite", items[0].listKey)
    }

    // -----------------------------------------------------------------------------------
    // VK
    // -----------------------------------------------------------------------------------

    @Test
    fun `vk fave html maps video links once each`() {
        val items = BookmarksParser.parseVkFaveHtml(
            """
            <div class="video_box">
                <a href="/video-230165351_456239571" title="Awesome Animation Episode 1">
                    <img src="https://sun9-1.userapi.com/cover.jpg" />
                </a>
                <a href="/video-230165351_456239571" title="duplicate link"></a>
            </div>
            """.trimIndent(),
        )

        assertEquals(1, items.size)
        val item = items[0]
        // A negative owner id is how VK writes a clip, and the id keeps that sign.
        assertEquals("-230165351_456239571", item.id)
        assertEquals(BookmarkSite.VK, item.site)
        assertEquals("https://vk.com/video-230165351_456239571", item.url)
        assertEquals("Awesome Animation Episode 1", item.title)
        assertEquals("https://sun9-1.userapi.com/cover.jpg", item.thumbnailUrl)
    }

    @Test
    fun `vk clip links keep their owner id and fall back to the image alt for a title`() {
        val items = BookmarksParser.parseVkFaveHtml(
            """
            <a class="thumb" href="/clip456239_789"><img src="/cover.jpg" alt="Clip title"></a>
            <a href="/video123_456"></a>
            """.trimIndent(),
        )

        assertEquals(2, items.size)
        assertEquals("456239_789", items[0].id)
        assertEquals("Clip title", items[0].title)
        // Relative covers are not usable as image URLs, so they are dropped rather than passed on.
        assertNull(items[0].thumbnailUrl)
        assertEquals("123_456", items[1].id)
        assertEquals("VK video 123_456", items[1].title)
    }

    // -----------------------------------------------------------------------------------
    // YouTube
    // -----------------------------------------------------------------------------------

    @Test
    fun `youtube watch later page maps videos and exposes the continuation token`() {
        val page = BookmarksParser.parseYouTubePlaylistPage(
            WATCH_LATER_RESPONSE,
            listId = "WL",
        )

        assertEquals(2, page.videos.size)
        val first = page.videos[0]
        assertEquals("set-video-1", first.id)
        assertEquals(BookmarkSite.YOUTUBE, first.site)
        assertEquals("https://www.youtube.com/watch?v=vid001", first.url)
        assertEquals("First saved video", first.title)
        assertEquals("Some Channel", first.author)
        assertEquals("https://i.ytimg.com/vi/vid001/hq720.jpg", first.thumbnailUrl)
        assertEquals(212, first.durationSeconds)
        assertEquals("WL", first.listKey)
        assertEquals("token-page-2", page.continuation)
    }

    @Test
    fun `youtube continuation page appends without a token of its own`() {
        val page = BookmarksParser.parseYouTubePlaylistPage(
            """
            {
              "onResponseReceivedActions": [
                {
                  "appendContinuationItemsAction": {
                    "continuationItems": [
                      {
                        "playlistVideoRenderer": {
                          "videoId": "vid003",
                          "title": { "runs": [ { "text": "Third video" } ] },
                          "setVideoId": "set-video-3"
                        }
                      }
                    ]
                  }
                }
              ]
            }
            """.trimIndent(),
            listId = "WL",
        )

        assertEquals(1, page.videos.size)
        assertEquals("set-video-3", page.videos[0].id)
        assertNull(page.continuation)
    }

    @Test
    fun `youtube playlist video falls back to the video id when there is no set id`() {
        val page = BookmarksParser.parseYouTubePlaylistPage(
            """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [ { "tabRenderer": { "content": { "sectionListRenderer": {
                    "contents": [ { "itemSectionRenderer": { "contents": [ {
                      "playlistVideoListRenderer": { "contents": [
                        { "playlistVideoRenderer": { "videoId": "vid009", "title": { "simpleText": "No set id" } } }
                      ] } } ] } } ] } } } } ] }
                }
              }
            }
            """.trimIndent(),
            listId = "LL",
        )

        assertEquals(1, page.videos.size)
        assertEquals("vid009", page.videos[0].id)
        assertEquals("LL", page.videos[0].listKey)
    }

    @Test
    fun `youtube playlist listing reads playlist cards`() {
        val lists = BookmarksParser.parseYouTubePlaylists(
            """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [ { "tabRenderer": { "content": { "sectionListRenderer": {
                    "contents": [ { "itemSectionRenderer": { "contents": [ {
                      "gridRenderer": { "contents": [
                        {
                          "playlistRenderer": {
                            "playlistId": "PLabc123",
                            "title": { "simpleText": "Recipes" }
                          }
                        },
                        { "playlistRenderer": { "playlistId": "PLabc123", "title": { "simpleText": "dup" } } },
                        {
                          "lockupViewModel": {
                            "contentId": "PLdef456",
                            "metadata": {
                              "lockupMetadataViewModel": {
                                "title": { "content": "Mixes" }
                              }
                            }
                          }
                        }
                      ] }
                    } ] } } ] } } } } ] }
                }
              }
            }
            """.trimIndent(),
        )

        assertEquals(2, lists.size)
        assertEquals("PLabc123", lists[0].id)
        assertEquals("Recipes", lists[0].label)
        assertEquals("PLdef456", lists[1].id)
        assertEquals("Mixes", lists[1].label)
    }

    @Test
    fun `innertube error alerts are surfaced so a refused edit is not read as success`() {
        val refused = BookmarksParser.innertubeError(
            """
            {
              "actions": [],
              "error": {
                "code": 400,
                "alerts": [ { "type": "ERROR", "message": "Playlist is not editable" } ]
              }
            }
            """.trimIndent(),
        )
        assertEquals("Playlist is not editable", refused)

        // A plain response carrying an actions array means the edit was accepted.
        assertNull(BookmarksParser.innertubeError("""{ "actions": [ { "addVideoToPlaylist": {} } ] }"""))
    }

    @Test
    fun `parsers return empty on junk instead of throwing`() {
        assertTrue(BookmarksParser.parseTwitterBookmarks("not json").isEmpty())
        assertTrue(BookmarksParser.parseTikTokItemList("{}", listKey = "collect").isEmpty())
        assertTrue(BookmarksParser.parseVkFaveHtml("<html>nothing</html>").isEmpty())
        assertTrue(BookmarksParser.parseYouTubePlaylistPage("{}", listId = "WL").videos.isEmpty())
        assertTrue(BookmarksParser.parseYouTubePlaylists("{}").isEmpty())
    }

    private companion object {
        /** Watch Later arrives single-column, not under twoColumnBrowseResultsRenderer. */
        val WATCH_LATER_RESPONSE = """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [ { "tabRenderer": { "content": { "sectionListRenderer": {
                    "contents": [ { "itemSectionRenderer": { "contents": [ {
                      "playlistVideoListRenderer": { "contents": [
                        {
                          "playlistVideoRenderer": {
                            "videoId": "vid001",
                            "setVideoId": "set-video-1",
                            "title": { "runs": [ { "text": "First saved video" } ] },
                            "shortBylineText": { "runs": [ { "text": "Some Channel" } ] },
                            "lengthSeconds": "212",
                            "thumbnail": {
                              "thumbnails": [
                                { "url": "https://i.ytimg.com/vi/vid001/default.jpg" },
                                { "url": "https://i.ytimg.com/vi/vid001/hq720.jpg" }
                              ]
                            }
                          }
                        },
                        { "playlistVideoRenderer": { "videoId": "vid002", "title": { "runs": [ { "text": "Second" } ] } } },
                        {
                          "continuationItemRenderer": {
                            "continuationEndpoint": {
                              "continuationCommand": { "token": "token-page-2" }
                            }
                          }
                        }
                      ] }
                    } ] } } ] } } } } ] }
                }
              }
            }
        """.trimIndent()
    }
}
