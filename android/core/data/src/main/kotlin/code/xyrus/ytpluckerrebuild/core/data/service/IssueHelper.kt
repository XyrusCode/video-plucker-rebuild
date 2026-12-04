package code.xyrus.ytpluckerrebuild.core.data.service

import android.net.Uri
import android.util.Log
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.platformForVideoUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val TAG = "IssueHelper"
private const val REPO = "XyrusCode/video-plucker-android"
private const val SEARCH_URL = "https://api.github.com/search/issues"

/**
 * Synchronous version for notifications — no API call, just builds the new issue URL.
 * Used when the notification needs to be shown immediately.
 */
fun reportIssueUrlSync(p: DownloadProgress, versionName: String): String {
    val site = platformForVideoUrl(p.url)?.name ?: "Unknown"
    val title = "Download failed: ${p.title.take(80)}"
    val body = buildString {
        appendLine("**App:** Video Plucker (Android) $versionName")
        appendLine("**Site:** $site")
        appendLine("**Progress:** ${p.percent.toInt()}%")
        appendLine("**Title:** ${p.title}")
        appendLine("**URL:** ${p.url}")
        appendLine()
        appendLine("**Error:**")
        appendLine("```")
        appendLine(p.error ?: "unknown error")
        appendLine("```")
    }
    val query = "title=${Uri.encode(title)}&body=${Uri.encode(body)}"
    return "https://github.com/$REPO/issues/new?$query"
}

/**
 * Search existing issues for one with a similar error signature.
 * Returns the issue URL if found, null otherwise.
 */
suspend fun findExistingIssue(p: DownloadProgress): String? = withContext(Dispatchers.IO) {
    try {
        val site = platformForVideoUrl(p.url)?.name ?: "Unknown"
        val errorSnippet = (p.error ?: "unknown").take(80)
            .replace(Regex("[^a-zA-Z0-9 ]"), "")
            .trim()

        // Search for issues with similar title pattern
        val query = "repo:$REPO is:issue Download failed $site in:title"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "$SEARCH_URL?q=$encodedQuery&sort=created&order=desc&per_page=10"

        val conn = URL(url).openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 5000
        conn.readTimeout = 5000

        if (conn.responseCode == 200) {
            val body = conn.inputStream.bufferedReader().readText()
            val json = JSONObject(body)
            val items = json.getJSONArray("items")

            for (i in 0 until items.length()) {
                val issue = items.getJSONObject(i)
                val state = issue.optString("state", "")
                if (state != "open") continue

                val title = issue.optString("title", "")
                val issueUrl = issue.optString("html_url", "")

                // Check if the error message matches
                val issueBody = issue.optString("body", "")
                if (issueBody.contains(errorSnippet, ignoreCase = true) ||
                    title.contains(site, ignoreCase = true)
                ) {
                    Log.d(TAG, "Found existing issue: $issueUrl")
                    return@withContext issueUrl
                }
            }
        }
        conn.disconnect()
    } catch (e: Exception) {
        Log.e(TAG, "Failed to search issues", e)
    }
    null
}

/**
 * Async version for UI — checks for existing issues first.
 * Returns Pair<Url, IsExistingIssue>.
 */
suspend fun reportIssueUrl(p: DownloadProgress, versionName: String): Pair<String, Boolean> {
    val existingUrl = findExistingIssue(p)
    if (existingUrl != null) {
        // Redirect to comment on existing issue
        return Pair("${existingUrl}#issuecomment-new", true)
    }
    // No existing issue found — create a new one
    return Pair(reportIssueUrlSync(p, versionName), false)
}

/**
 * Shared login-gate signatures (also see the service-local `isLoginRequiredError` in
 * DownloadService.kt, which covers the same ground for the download path). X's extractor
 * reports an unauthenticated tweet as "no video could be found for this tweet" / "no video
 * formats found" rather than a login prompt, so those map here too.
 */
fun isLoginGateMessage(message: String?): Boolean {
    val m = message?.lowercase() ?: return false
    return listOf(
        "only available to registered users",
        "only available for registered users",
        "available to registered users",
        "available for registered users",
        "sign in to confirm you're not a bot",
        "sign in to verify",
        "requires authentication",
        "requires login",
        "must be logged in",
        "login required",
        "please sign in",
        "please log in",
        "not a bot",
        "account is required",
        "http error 401",
        "unauthorized",
        "no video could be found for this tweet",
        "no video formats found",
        "could not find video",
    ).any { m.contains(it) }
}

/** Plain-English guidance pointing at Settings → Cookies for a login-gated video. */
fun loginRequiredMessage(platformName: String): String =
    "$platformName requires a logged-in account for this video. Open Settings → Cookies → " +
        "$platformName and log in (or import a cookies.txt file), then try again."

/**
 * Get the quality for retrying a failed download.
 */
fun retryQuality(p: DownloadProgress): Quality {
    return when {
        p.url.contains("youtube.com") || p.url.contains("youtu.be") -> Quality.DEFAULT
        p.url.contains("tiktok.com") && p.url.contains("/photo/") -> Quality.IMAGE
        else -> Quality.DEFAULT
    }
}
