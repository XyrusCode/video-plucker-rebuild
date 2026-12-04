package code.xyrus.ytpluckerrebuild.core.data.service

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the retry state machine that decides what happens after a yt-dlp run throws.
 *
 * Two invariants matter most and are easy to regress:
 *  - a stale-engine failure must not consume the network retry budget (an engine self-update
 *    is free when there is no network to fetch it over, but must not eat one of the three
 *    attempts a user gets for a flapping connection)
 *  - forward progress resets the budget, so a phone that downloads for hours across a
 *    flapping network never exhausts it
 */
class RetryPolicyTest {

    private fun decide(
        isOnline: Boolean = true,
        isStaleEngine: Boolean = false,
        isNetworkError: Boolean = false,
        attemptCount: Int = 0,
        autoResumeEnabled: Boolean = true,
    ) = nextAction(
        isOnline = isOnline,
        isStaleEngine = isStaleEngine,
        isNetworkError = isNetworkError,
        attemptCount = attemptCount,
        maxAttempts = MAX_AUTO_ATTEMPTS,
        autoResumeEnabled = autoResumeEnabled,
    )

    @Test
    fun `network failure while online retries immediately`() {
        assertEquals(JobAction.RETRY, decide(isNetworkError = true))
    }

    @Test
    fun `network failure while offline waits for connectivity`() {
        assertEquals(
            JobAction.WAIT_FOR_NETWORK,
            decide(isOnline = false, isNetworkError = true),
        )
    }

    @Test
    fun `pauses once the attempt budget is exhausted`() {
        assertEquals(
            JobAction.PAUSE,
            decide(isNetworkError = true, attemptCount = MAX_AUTO_ATTEMPTS),
        )
    }

    @Test
    fun `pauses on the last permitted attempt boundary`() {
        // Three attempts means 0, 1, 2 may retry; 3 is spent.
        assertEquals(JobAction.RETRY, decide(isNetworkError = true, attemptCount = MAX_AUTO_ATTEMPTS - 1))
        assertEquals(JobAction.PAUSE, decide(isNetworkError = true, attemptCount = MAX_AUTO_ATTEMPTS))
    }

    @Test
    fun `exhausted budget pauses even while offline`() {
        assertEquals(
            JobAction.PAUSE,
            decide(isOnline = false, isNetworkError = true, attemptCount = MAX_AUTO_ATTEMPTS),
        )
    }

    @Test
    fun `stale engine triggers an engine update without consuming the budget`() {
        assertEquals(
            JobAction.UPDATE_ENGINE_AND_RETRY,
            decide(isStaleEngine = true, attemptCount = MAX_AUTO_ATTEMPTS),
        )
    }

    @Test
    fun `stale engine while offline is treated as a network failure`() {
        // There is no network to download a fresh engine over, so holding beats a self-update
        // that is guaranteed to fail.
        assertEquals(
            JobAction.WAIT_FOR_NETWORK,
            decide(isOnline = false, isStaleEngine = true),
        )
    }

    @Test
    fun `a non-network non-stale failure fails immediately`() {
        assertEquals(JobAction.FAIL, decide())
        assertEquals(
            JobAction.FAIL,
            decide(isNetworkError = false, isStaleEngine = false, isOnline = false),
        )
    }

    @Test
    fun `disabling auto resume makes network failures fail fast`() {
        assertEquals(
            JobAction.FAIL,
            decide(isNetworkError = true, autoResumeEnabled = false),
        )
        assertEquals(
            JobAction.FAIL,
            decide(isOnline = false, isNetworkError = true, autoResumeEnabled = false),
        )
    }

    @Test
    fun `stale engine still self-heals when auto resume is disabled`() {
        assertEquals(
            JobAction.UPDATE_ENGINE_AND_RETRY,
            decide(isStaleEngine = true, autoResumeEnabled = false),
        )
    }

    // --- Attempt counter ------------------------------------------------------------------

    @Test
    fun `forward progress resets the attempt counter`() {
        assertEquals(0, nextAttemptCount(current = 2, lastPercent = 10f, newPercent = 11f))
    }

    @Test
    fun `regressing percent does not reset the attempt counter`() {
        assertEquals(2, nextAttemptCount(current = 2, lastPercent = 40f, newPercent = 39f))
    }

    @Test
    fun `unchanged percent does not reset the attempt counter`() {
        assertEquals(2, nextAttemptCount(current = 2, lastPercent = 40f, newPercent = 40f))
    }

    @Test
    fun `first progress line resets a spent counter`() {
        assertEquals(0, nextAttemptCount(current = MAX_AUTO_ATTEMPTS, lastPercent = 0f, newPercent = 0.1f))
    }
}
