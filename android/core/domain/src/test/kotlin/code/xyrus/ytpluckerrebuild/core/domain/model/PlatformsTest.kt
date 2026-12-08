package code.xyrus.ytpluckerrebuild.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
class PlatformsTest {

    @Test
    fun `recognises youtube video pages`() {
        assertEquals("YouTube", platformForVideoUrl("https://m.youtube.com/watch?v=dQw4w9WgXcQ")?.name)
        assertEquals("YouTube", platformForVideoUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ")?.name)
        assertEquals("YouTube", platformForVideoUrl("https://youtu.be/dQw4w9WgXcQ")?.name)
    }

    @Test
    fun `recognises youtube shorts`() {
        assertEquals("YouTube", platformForVideoUrl("https://www.youtube.com/shorts/abc123XYZ")?.name)
    }

    @Test
    fun `recognises x status pages`() {
        assertEquals("X / Twitter", platformForVideoUrl("https://x.com/someone/status/1234567890")?.name)
        assertEquals("X / Twitter", platformForVideoUrl("https://twitter.com/someone/status/1234567890")?.name)
    }

    @Test
    fun `recognises tiktok video urls in every form`() {
        assertEquals("TikTok", platformForVideoUrl("https://www.tiktok.com/@user.name/video/7123456789")?.name)
        assertEquals("TikTok", platformForVideoUrl("https://m.tiktok.com/@user/video/7123456789")?.name)
        assertEquals("TikTok", platformForVideoUrl("https://vm.tiktok.com/ZM123abc")?.name)
        assertEquals("TikTok", platformForVideoUrl("https://vt.tiktok.com/ZM123abc")?.name)
        assertEquals("TikTok", platformForVideoUrl("https://www.tiktok.com/t/ZM123abc")?.name)
        assertEquals("TikTok", platformForVideoUrl("https://www.tiktok.com/embed/7123456789")?.name)
    }

    /**
     * The hosts each site's own card opens, its login page, and its pages actually live on.
     * The old inline matcher only accepted a host ending in the cookie domain, so YouTube's
     * own card (`m.youtube.com`) reported "No cookie profile matches this site".
     */
    @Test
    fun `every youtube host maps to the youtube cookie profile`() {
        assertEquals("YouTube", platformForHost("m.youtube.com")?.name)
        assertEquals("YouTube", platformForHost("www.youtube.com")?.name)
        assertEquals("YouTube", platformForHost("youtube.com")?.name)
        assertEquals("YouTube", platformForHost("music.youtube.com")?.name)
    }

    @Test
    fun `x hosts map to one profile across every domain it serves`() {
        assertEquals("X / Twitter", platformForHost("x.com")?.name)
        assertEquals("X / Twitter", platformForHost("twitter.com")?.name)
        assertEquals("X / Twitter", platformForHost("mobile.twitter.com")?.name)
    }

    @Test
    fun `vk cookie domains all resolve to vk`() {
        assertEquals("VK", platformForHost("vk.com")?.name)
        assertEquals("VK", platformForHost("vk.ru")?.name)
    }

    @Test
    fun `tiktok hosts resolve with or without a leading label`() {
        assertEquals("TikTok", platformForHost("m.tiktok.com")?.name)
        assertEquals("TikTok", platformForHost("tiktok.com")?.name)
    }

    @Test
    fun `subdomains of a site resolve to it`() {
        assertEquals("Reddit", platformForHost("old.reddit.com")?.name)
    }

    /** A suffix match has to land on a label boundary or any site can be impersonated. */
    @Test
    fun `hosts that only end in a site name are rejected`() {
        assertNull(platformForHost("youtube.com.evil.com"))
        assertNull(platformForHost("notyoutube.com"))
        assertNull(platformForHost(""))
    }

    @Test
    fun `non-video pages are not downloadable`() {
        assertNull(platformForVideoUrl("https://example.com"))
        assertNull(platformForVideoUrl("https://www.youtube.com"))
        assertNull(platformForVideoUrl("https://www.tiktok.com/@someuser"))
    }

    /** Photo posts are now downloadable with Image quality — the FAB must appear. */
    @Test
    fun `tiktok photo posts are recognised as downloadable`() {
        assertEquals("TikTok", platformForVideoUrl("https://www.tiktok.com/@user/photo/7123456789")?.name)
    }

    @Test
    fun `tiktok hosts are normalised to www for the extractor`() {
        val expected = "https://www.tiktok.com/@user/video/7123456789"
        assertEquals(expected, normalizeForEngine("https://m.tiktok.com/@user/video/7123456789"))
        assertEquals(expected, normalizeForEngine("https://tiktok.com/@user/video/7123456789"))
        assertEquals(expected, normalizeForEngine(expected))
    }

    @Test
    fun `normalising leaves short links and other sites alone`() {
        val vm = "https://vm.tiktok.com/ZM123abc"
        assertEquals(vm, normalizeForEngine(vm))
        val yt = "https://m.youtube.com/watch?v=dQw4w9WgXcQ"
        assertEquals(yt, normalizeForEngine(yt))
    }

    @Test
    fun `tiktok video query params are stripped from normalized url`() {
        assertEquals(
            "https://www.tiktok.com/@user/video/7123456789",
            normalizeForEngine("https://www.tiktok.com/@user/video/7123456789?is_copy_url=1&sender_device=pc"),
        )
    }

    @Test
    fun `tiktok host and query params are both normalised`() {
        assertEquals(
            "https://www.tiktok.com/@user/video/7123456789",
            normalizeForEngine("https://m.tiktok.com/@user/video/7123456789?is_copy_url=1&_r=1"),
        )
    }

    @Test
    fun `tiktok short links keep query params`() {
        val vm = "https://vm.tiktok.com/ZM123abc?foo=bar"
        assertEquals(vm, normalizeForEngine(vm))
    }

    @Test
    fun `tiktok url without query params is unchanged by stripping`() {
        val clean = "https://www.tiktok.com/@user/video/7123456789"
        assertEquals(clean, normalizeForEngine(clean))
    }

    @Test
    fun `non-tiktok urls are not affected by param stripping`() {
        val yt = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        assertEquals(yt, normalizeForEngine(yt))
    }

    @Test
    fun `photo posts are no longer blocked`() {
        assertNull(unsupportedContentReason("https://www.tiktok.com/@user/photo/7123456789"))
        assertNull(unsupportedContentReason("https://www.tiktok.com/@user/video/7123456789"))
        assertNull(unsupportedContentReason("https://example.com"))
    }

    @Test
    fun `extractor keys map to display names`() {
        assertEquals("YouTube", platformForExtractorKey("Youtube")?.name)
        assertEquals("YouTube", platformForExtractorKey("youtube:tab")?.name)
        assertEquals("X / Twitter", platformForExtractorKey("Twitter")?.name)
        assertEquals("X / Twitter", platformForExtractorKey("x")?.name)
        assertEquals("TikTok", platformForExtractorKey("TikTok")?.name)
    }

    /** "x" must only ever match exactly — as a substring it is inside almost every key. */
    @Test
    fun `single-character keys never substring-match`() {
        assertNull(platformForExtractorKey("Xhamster"))
        assertNull(platformForExtractorKey("vimeo"))
    }

    @Test
    fun `web schemes are recognised and others are not`() {
        assertTrue(isWebUrl("https://www.tiktok.com/@u/video/1"))
        assertTrue(isWebUrl("http://example.com"))
        assertFalse(isWebUrl("snssdk1340://aweme/detail/123"))
        assertFalse(isWebUrl("intent://scan/#Intent;scheme=zxing;end"))
    }

    /** The exact deep-link that dead-ended the WebView with ERR_UNKNOWN_URL_SCHEME. */
    @Test
    fun `tiktok app link yields the real web url`() {
        val deepLink = "snssdk1340://aweme/detail/7634514435054308628?" +
            "insert_feed=1&params_url=https%3A%2F%2Fwww.tiktok.com%2F%40user%2Fvideo%2F7634514435054308628"
        assertEquals(
            "https://www.tiktok.com/@user/video/7634514435054308628",
            webFallbackFromAppLink(deepLink),
        )
    }

    /** intent:// delimits its extras with semicolons, not & — and `;end` must not leak in. */
    @Test
    fun `intent links yield their browser fallback`() {
        val intentLink = "intent://www.tiktok.com/@u/video/1#Intent;scheme=https;" +
            "S.browser_fallback_url=https%3A%2F%2Fwww.tiktok.com%2F%40u%2Fvideo%2F1;end"
        assertEquals("https://www.tiktok.com/@u/video/1", webFallbackFromAppLink(intentLink))
    }

    @Test
    fun `app links without a fallback yield null`() {
        assertNull(webFallbackFromAppLink("snssdk1340://aweme/detail/7634514435054308628"))
        assertNull(webFallbackFromAppLink("https://www.tiktok.com/@u/video/1"))
    }

    /** A fallback pointing at another app scheme must not be handed back to the WebView. */
    @Test
    fun `non-web fallbacks are rejected`() {
        assertNull(webFallbackFromAppLink("intent://x#Intent;S.browser_fallback_url=market%3A%2F%2Fdetails;end"))
    }
}
