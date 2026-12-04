package code.xyrus.ytpluckerrebuild.core.data.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the classification of the error strings yt-dlp actually emits when the network
 * interface goes away mid-transfer.
 *
 * The strings below are verbatim yt-dlp output. Regression guard for the 6.8.0 bug: a Wi-Fi
 * dropout was classified as a stale engine, which triggered a pointless multi-megabyte
 * yt-dlp self-update and then failed the job anyway.
 */
class FailureClassifierTest {

    @Test
    fun `flags the canonical no-route error as a network failure`() {
        assertTrue(
            isNetworkError(
                "ERROR: unable to download video data: " +
                    "<urlopen error [Errno 101] Network is unreachable>",
            ),
        )
    }

    @Test
    fun `flags errno 101 as a network failure`() {
        assertTrue(isNetworkError("<urlopen error [Errno 101] Network is unreachable>"))
    }

    @Test
    fun `flags errno 110 connection timed out as a network failure`() {
        assertTrue(isNetworkError("<urlopen error [Errno 110] Connection timed out>"))
    }

    @Test
    fun `flags errno 113 no route to host as a network failure`() {
        assertTrue(isNetworkError("<urlopen error [Errno 113] No route to host>"))
    }

    @Test
    fun `flags dns resolution failure as a network failure`() {
        assertTrue(
            isNetworkError(
                "Unable to download webpage: " +
                    "<urlopen error [Errno -3] Temporary failure in name resolution>",
            ),
        )
        assertTrue(isNetworkError("<urlopen error [Errno -2] Name or service not known>"))
    }

    @Test
    fun `flags connection reset and aborted pipes as network failures`() {
        assertTrue(isNetworkError("socket.error: [Errno 104] Connection reset by peer"))
        assertTrue(isNetworkError("Connection aborted"))
        assertTrue(isNetworkError("Broken pipe"))
    }

    @Test
    fun `flags read timeouts as network failures`() {
        assertTrue(isNetworkError("The read operation timed out"))
        assertTrue(isNetworkError("Read timed out. (read 1024)"))
    }

    @Test
    fun `flags a truncated response as a network failure`() {
        assertTrue(isNetworkError("Incomplete data received"))
    }

    @Test
    fun `flags server-side http errors as network failures`() {
        assertTrue(isNetworkError("HTTP Error 503: Service Unavailable"))
        assertTrue(isNetworkError("HTTP Error 500: Internal Server Error"))
        assertTrue(isNetworkError("HTTP Error 502: Bad Gateway"))
        assertTrue(isNetworkError("HTTP Error 504: Gateway Timeout"))
    }

    @Test
    fun `flags an unreachable download webpage as a network failure`() {
        assertTrue(isNetworkError("Unable to download webpage: <urlopen error unknown>"))
    }

    // --- Not network failures -------------------------------------------------------------

    @Test
    fun `does not flag a login gate as a network failure`() {
        assertFalse(isNetworkError("Sign in to confirm you're not a bot"))
        assertFalse(isNetworkError("This video is only available to registered users"))
    }

    @Test
    fun `does not flag a certificate problem as a network failure`() {
        // Retrying a TLS trust failure just burns the budget; it needs a cookie or engine fix.
        assertFalse(isNetworkError("SSL: CERTIFICATE_VERIFY_FAILED"))
    }

    @Test
    fun `does not flag an unsupported url as a network failure`() {
        assertFalse(isNetworkError("Unsupported URL: https://example.com/photo/1"))
    }

    @Test
    fun `does not flag a null message as a network failure`() {
        assertFalse(isNetworkError(null))
    }

    @Test
    fun `a network error is not simultaneously a stale engine error`() {
        // The bug: these two lists overlapped, so a network dropout satisfied the stale-engine
        // branch and burned an engine self-update before failing.
        val message = "ERROR: unable to download video data: " +
            "<urlopen error [Errno 101] Network is unreachable>"
        assertTrue(isNetworkError(message))
        assertFalse(isStaleEngineError(message))
    }
}
