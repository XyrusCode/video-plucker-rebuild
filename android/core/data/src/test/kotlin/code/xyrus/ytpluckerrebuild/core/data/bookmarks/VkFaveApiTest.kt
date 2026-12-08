package code.xyrus.ytpluckerrebuild.core.data.bookmarks

import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the VK API shapes the Saved reader depends on: the web-token envelope, fave.get pages,
 * and the de-duplication / paging bounds. Every fixture is synthetic; no cookie or token here
 * is real.
 */
class VkFaveApiTest {

    // -----------------------------------------------------------------------------------
    // Web token
    // -----------------------------------------------------------------------------------

    @Test
    fun `web token is read from the top level`() {
        assertEquals(FAKE_TOKEN, VkFaveApi.parseWebToken("""{ "access_token": "$FAKE_TOKEN" }"""))
    }

    @Test
    fun `web token is read from nested data and payload`() {
        assertEquals(FAKE_TOKEN, VkFaveApi.parseWebToken("""{ "data": { "access_token": "$FAKE_TOKEN" } }"""))
        assertEquals(FAKE_TOKEN, VkFaveApi.parseWebToken("""{ "payload": { "access_token": "$FAKE_TOKEN" } }"""))
        assertEquals(FAKE_TOKEN, VkFaveApi.parseWebToken("""{ "data": { "payload": { "access_token": "$FAKE_TOKEN" } } }"""))
    }

    @Test
    fun `web token parsing tolerates junk and missing tokens`() {
        assertNull(VkFaveApi.parseWebToken("<html>not json</html>"))
        assertNull(VkFaveApi.parseWebToken("{}"))
        assertNull(VkFaveApi.parseWebToken("""{ "access_token": "   " }"""))
        assertNull(VkFaveApi.parseWebToken("""{ "error": { "error_code": 5 } }"""))
    }

    // -----------------------------------------------------------------------------------
    // fave.get pages
    // -----------------------------------------------------------------------------------

    @Test
    fun `fave page maps videos and the total count`() {
        val page = VkFaveApi.parsePage(
            """
            {
              "response": {
                "count": 321,
                "items": [
                  {
                    "type": "video",
                    "video": {
                      "id": 456239571,
                      "owner_id": -230165351,
                      "title": "Awesome Animation Episode 1",
                      "image": [
                        { "url": "https://sun9-1.userapi.com/160.jpg", "width": 160 },
                        { "url": "https://sun9-1.userapi.com/320.jpg", "width": 320 },
                        { "url": "https://sun9-1.userapi.com/640.jpg", "width": 640 }
                      ]
                    }
                  },
                  {
                    "id": 7,
                    "owner_id": 42,
                    "title": "",
                    "photo_320": "https://sun9-2.userapi.com/cover.jpg"
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        assertEquals(321, page.totalCount)
        assertEquals(2, page.receivedCount)
        assertEquals(2, page.videos.size)
        val first = page.videos[0]
        assertEquals("-230165351_456239571", first.id)
        assertEquals(BookmarkSite.VK, first.site)
        assertEquals("https://vk.com/video-230165351_456239571", first.url)
        assertEquals("Awesome Animation Episode 1", first.title)
        assertEquals("https://sun9-1.userapi.com/320.jpg", first.thumbnailUrl)
        assertEquals("VK video 42_7", page.videos[1].title)
        assertEquals("https://sun9-2.userapi.com/cover.jpg", page.videos[1].thumbnailUrl)
    }

    @Test
    fun `fave page drops items without an owner or id but still advances the offset`() {
        val page = VkFaveApi.parsePage(
            """{ "response": { "count": 3, "items": [ { "id": 0, "owner_id": 1 }, { "id": 2, "owner_id": 0 }, { "id": 3, "owner_id": 4 } ] } }""",
        )

        assertEquals(1, page.videos.size)
        assertEquals("4_3", page.videos[0].id)
        assertEquals(3, page.receivedCount)
    }

    @Test
    fun `fave page reads an error envelope`() {
        val page = VkFaveApi.parsePage(
            """{ "error": { "error_code": 6, "error_msg": "Too many requests per second" } }""",
        )

        assertEquals(6, page.errorCode)
        assertEquals("Too many requests per second", page.errorMessage)
        assertTrue(page.videos.isEmpty())
    }

    @Test
    fun `fave page tolerates junk`() {
        val page = VkFaveApi.parsePage("not json")

        assertNull(page.totalCount)
        assertNull(page.errorCode)
        assertTrue(page.videos.isEmpty())
    }

    // -----------------------------------------------------------------------------------
    // Paging and de-duplication
    // -----------------------------------------------------------------------------------

    @Test
    fun `collector de-duplicates across pages and keeps the first position`() {
        val collector = VkFaveCollector()

        assertTrue(collector.accept(pageOf(listOf(video("1_1"), video("1_2")), count = 6)))
        assertTrue(collector.accept(pageOf(listOf(video("1_2"), video("1_3")), count = 6)))
        assertFalse(collector.accept(pageOf(listOf(video("1_3"), video("1_4")), count = 6)))

        assertEquals(listOf("1_1", "1_2", "1_3", "1_4"), collector.items.map { it.id })
        // The offset follows the raw item count, duplicates included.
        assertEquals(6, collector.nextOffset)
        assertFalse(collector.truncated)
    }

    @Test
    fun `collector drops duplicate object ids from parsed pages`() {
        val collector = VkFaveCollector()
        val first = VkFaveApi.parsePage(
            """{ "response": { "count": 3, "items": [ { "id": 1, "owner_id": 1 }, { "id": 2, "owner_id": 1 } ] } }""",
        )
        val second = VkFaveApi.parsePage(
            """{ "response": { "count": 3, "items": [ { "id": 2, "owner_id": 1 }, { "id": 3, "owner_id": 1 } ] } }""",
        )

        assertTrue(collector.accept(first))
        assertFalse(collector.accept(second))

        assertEquals(listOf("1_1", "1_2", "1_3"), collector.items.map { it.id })
    }

    @Test
    fun `collector stops on an empty page`() {
        val collector = VkFaveCollector()

        assertFalse(collector.accept(VkFaveApi.Page()))

        assertTrue(collector.items.isEmpty())
        assertFalse(collector.truncated)
    }

    @Test
    fun `collector stops at vk's count without reporting truncation`() {
        val collector = VkFaveCollector()

        assertFalse(collector.accept(pageOf(listOf(video("1_1"), video("1_2")), count = 2)))

        assertEquals(2, collector.items.size)
        assertFalse(collector.truncated)
    }

    @Test
    fun `collector stops at the item cap and reports truncation`() {
        val collector = VkFaveCollector(maxItems = 3)

        assertFalse(collector.accept(pageOf((1..3).map { video("1_$it") }, count = 100)))

        assertEquals(3, collector.items.size)
        assertTrue(collector.truncated)
    }

    @Test
    fun `collector stops at the page cap and reports truncation`() {
        val collector = VkFaveCollector(maxPages = 2)

        assertTrue(collector.accept(pageOf(listOf(video("1_1")), count = 100)))
        assertFalse(collector.accept(pageOf(listOf(video("1_2")), count = 100)))

        assertEquals(2, collector.items.size)
        assertTrue(collector.truncated)
    }

    @Test
    fun `collector stops on a short page when vk gives no count`() {
        val collector = VkFaveCollector()

        assertFalse(collector.accept(pageOf(listOf(video("1_1")))))

        assertEquals(1, collector.items.size)
        assertFalse(collector.truncated)
    }

    private fun video(id: String): BookmarkItem = BookmarkItem(
        id = id,
        site = BookmarkSite.VK,
        url = "https://vk.com/video$id",
        title = id,
    )

    private fun pageOf(videos: List<BookmarkItem>, count: Int? = null): VkFaveApi.Page = VkFaveApi.Page(
        videos = videos,
        receivedCount = videos.size,
        totalCount = count,
    )

    private companion object {
        const val FAKE_TOKEN = "synthetic-token-value"
    }
}
