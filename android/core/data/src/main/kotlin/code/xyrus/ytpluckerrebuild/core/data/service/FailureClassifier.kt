package code.xyrus.ytpluckerrebuild.core.data.service

/**
 * Transport-failure classifier for yt-dlp error output.
 *
 * yt-dlp's own retry budget does not cover a network *interface* going away: the socket fails
 * immediately with a hard error rather than a retryable HTTP status, so `--retries` burns through
 * in seconds and the job dies. The strings below are verbatim yt-dlp output for that case, most
 * commonly:
 *
 *     ERROR: unable to download video data: <urlopen error [Errno 101] Network is unreachable>
 *
 * Classification is deliberately biased toward "network": a misclassified network error costs a
 * pointless engine self-update and then a failed job, while a misclassified engine error costs one
 * extra retry before the engine is refreshed. See also [isStaleEngineError], which must NOT
 * overlap this list.
 */
private val NETWORK_SIGNATURES = listOf(
    // Transport-level errno values as Python's socket/urllib surface them.
    "errno 101",  // ENETUNREACH
    "errno 104",  // ECONNRESET
    "errno 105",  // ENETDOWN
    "errno 110",  // ETIMEDOUT
    "errno 111",  // ECONNREFUSED
    "errno 113",  // EHOSTUNREACH
    "errno 32",   // EPIPE
    "errno -2",   // gaierror: name or service not known
    "errno -3",   // gaierror: temporary failure in name resolution
    "errno -4",   // gaierror: unknown error
    "errno -5",   // gaierror: no address associated with hostname
    "network is unreachable",
    "network is down",
    "no route to host",
    "name or service not known",
    "temporary failure in name resolution",
    "no address associated with hostname",
    "getaddrinfo",
    "connection timed out",
    "connection reset by peer",
    "connection refused",
    "connection aborted",
    "broken pipe",
    "timed out",
    // yt-dlp's own wrappers around a failed fetch. "unable to download" covers the webpage,
    // the video data and the extractor api page.
    "unable to download",
    "incomplete data received",
    "incompleteread",
    "unexpected eof",
)

/** 5xx responses: the origin is down or overloaded, so holding and retrying is the right move. */
private val HTTP_SERVER_ERROR = Regex("""http error 5\d\d""")

/**
 * True when this yt-dlp failure means "the network went away", as opposed to "the content is
 * unreachable" or "the engine is out of date".
 *
 * Login-gated messages are explicitly excluded even when they wrap a fetch error
 * (`Unable to download webpage: HTTP Error 401: Unauthorized`) — retrying those just burns the
 * budget and hides the Settings → Cookies guidance the user actually needs.
 */
fun isNetworkError(message: String?): Boolean {
    val m = message?.lowercase() ?: return false
    if (isLoginGateMessage(m)) return false
    if (HTTP_SERVER_ERROR.containsMatchIn(m)) return true
    return NETWORK_SIGNATURES.any { m.contains(it) }
}
