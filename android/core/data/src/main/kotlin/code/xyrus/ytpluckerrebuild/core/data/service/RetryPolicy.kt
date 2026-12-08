package code.xyrus.ytpluckerrebuild.core.data.service

/**
 * How many times a job may be re-run for the same network failure before it settles as
 * [JobStatus.PAUSED] and waits for the user.
 *
 * The budget is spent on *consecutive* failures only — any forward progress resets it (see
 * [nextAttemptCount]), so a phone that downloads happily for hours across a flapping network
 * never exhausts it.
 */
const val MAX_AUTO_ATTEMPTS = 3

/** What the download runner should do after a yt-dlp run threw. */
enum class JobAction {
    /** Re-run now; the network is up. */
    RETRY,

    /** Suspend until a validated network appears, then re-run. */
    WAIT_FOR_NETWORK,

    /** Pull a fresh yt-dlp binary (the site moved out from under the bundled one), then re-run. */
    UPDATE_ENGINE_AND_RETRY,

    /** Settle as [JobStatus.PAUSED] and keep the partial for a manual resume. */
    PAUSE,

    /** Settle as [JobStatus.FAILED]. */
    FAIL,
}

/**
 * The retry state machine, kept pure so it can be unit-tested without a Service, a Context or a
 * live network.
 *
 * Ordering matters and encodes three rules:
 *  - a stale-engine hit does not consume the network retry budget (refreshing the binary is the
 *    fix, and it costs the user nothing)
 *  - a spent budget settles the job as paused rather than holding it, online or not, so a job can
 *    never sit in limbo forever
 *  - a stale-engine hit while offline is folded into the wait branch, because the self-update
 *    would need the very network we do not have
 */
fun nextAction(
    isOnline: Boolean,
    isStaleEngine: Boolean,
    isNetworkError: Boolean,
    attemptCount: Int,
    autoResumeEnabled: Boolean,
    maxAttempts: Int = MAX_AUTO_ATTEMPTS,
): JobAction {
    if (!isNetworkError && !isStaleEngine) return JobAction.FAIL
    // With auto-resume off, fail fast on anything that would otherwise be retried. The engine
    // self-heal survives because it is not a retry.
    if (!autoResumeEnabled && !isStaleEngine) return JobAction.FAIL
    if (isNetworkError && attemptCount >= maxAttempts) return JobAction.PAUSE
    if (!isOnline) return JobAction.WAIT_FOR_NETWORK
    if (isStaleEngine) return JobAction.UPDATE_ENGINE_AND_RETRY
    return JobAction.RETRY
}

/**
 * The attempt counter to carry forward after a progress tick. Forward progress means the transfer
 * is genuinely working, so any failures accumulated before it no longer describe the job's current
 * state and the budget goes back to full.
 */
fun nextAttemptCount(current: Int, lastPercent: Float, newPercent: Float): Int =
    if (newPercent > lastPercent) 0 else current
