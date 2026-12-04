package code.xyrus.ytpluckerrebuild.core.domain.model

import java.net.URI
import java.net.URLDecoder
/**
 * A site the app knows about: its browser card, how to recognise one of its video pages,
 * and how yt-dlp names it. Single source of truth — the browser cards, the download FAB's
 * video-page detection, and [VideoMeta.prettySource] all read from here, so adding a site
 * is one entry rather than three edits that can drift apart.
 *
 * [argb] rather than a Compose `Color` keeps this file free of UI types, so it stays in
 * `domain` and is testable on a plain JVM. The Compose call sites wrap it in `Color(argb)`.
 */
data class SitePlatform(
    val name: String,
    val homeUrl: String,
    val argb: Long,
    val videoPatterns: List<Regex>,
    /** Lowercase fragments matched against yt-dlp's extractor key (e.g. "Youtube", "Twitter"). */
    val extractorKeys: List<String>,
    /** Key used for cookie storage in preferences — derived from [extractorKeys]. */
    val cookieKey: String = extractorKeys.first(),
    /** The URL to load in the login WebView. */
    val loginUrl: String = "",
    /** The domain URL to pass to CookieManager.getCookie() for cookie extraction. */
    val cookieDomain: String = "",
    /**
     * Extra domains that may hold cookies for this platform. VK's URLs span
     * vk.com / vk.ru / vkvideo.ru, so login cookies are collected from every
     * host and written under each domain so a vkvideo.ru URL gets matching
     * cookies too.
     */
    val cookieDomains: List<String> = emptyList(),
    /**
     * False when a login in the in-app WebView cannot produce the cookie that actually
     * authenticates this site, so "Save site cookies" is offered as an explanation rather than
     * as a working action. YouTube is the only one: SAPISID is HttpOnly, which
     * `CookieManager.getCookie()` cannot see, so the saved string is always signed out.
     */
    val webLoginSuffices: Boolean = true,
)

val SUPPORTED_PLATFORMS: List<SitePlatform> = listOf(
    SitePlatform(
        name = "YouTube",
        homeUrl = "https://m.youtube.com",
        argb = 0xFFFF0000,
        videoPatterns = listOf(
            Regex("""(?:[\w-]+\.)?youtube\.\w+/(?:watch\?v=|shorts/|live/|embed/)[\w-]+"""),
            Regex("""youtu\.be/[\w-]+"""),
        ),
        extractorKeys = listOf("youtube"),
        loginUrl = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https://www.youtube.com",
        cookieDomain = "https://www.youtube.com",
        webLoginSuffices = false,
    ),
    SitePlatform(
        name = "X / Twitter",
        homeUrl = "https://x.com",
        argb = 0xFF1DA1F2,
        videoPatterns = listOf(Regex("""(?:x|twitter)\.\w+/\w+/status/\d+""")),
        extractorKeys = listOf("twitter", "x"),
        loginUrl = "https://x.com/login",
        cookieDomain = "https://x.com",
        // X serves the same account on x.com and twitter.com/mobile.twitter.com:
        // collect WebView cookies from every host and write the Netscape file under
        // each domain, so a twitter.com/.../status/... URL gets matching cookies too.
        // [platformForHost] strips the leading label before comparing, so all three of
        // them resolve to this profile.
        cookieDomains = listOf("https://twitter.com", "https://mobile.twitter.com"),
    ),
    SitePlatform(
        name = "TikTok",
        homeUrl = "https://www.tiktok.com",
        argb = 0xFF25F4EE,
        videoPatterns = listOf(
            Regex("""tiktok\.com/@[\w.-]+/video/\d+"""),
            Regex("""tiktok\.com/@[\w.-]+/photo/\d+"""),
            Regex("""tiktok\.com/(?:embed|v)/\d+"""),
            Regex("""(?:vm|vt)\.tiktok\.com/\w+"""),
            Regex("""tiktok\.com/t/\w+"""),
        ),
        extractorKeys = listOf("tiktok"),
        loginUrl = "https://www.tiktok.com/login",
        cookieDomain = "https://www.tiktok.com",
    ),
    SitePlatform(
        name = "Instagram",
        homeUrl = "https://www.instagram.com",
        argb = 0xFFE4405F,
        videoPatterns = listOf(
            Regex("""instagram\.com/(?:p|reel|tv)/[\w-]+"""),
        ),
        extractorKeys = listOf("instagram"),
        loginUrl = "https://www.instagram.com/accounts/login/",
        cookieDomain = "https://www.instagram.com",
    ),
    SitePlatform(
        name = "Facebook",
        homeUrl = "https://www.facebook.com",
        argb = 0xFF1877F2,
        videoPatterns = listOf(
            Regex("""facebook\.com/[\w.-]+/videos/[\w-]+"""),
            Regex("""facebook\.com/watch/?\?v=\w+"""),
            Regex("""fb\.watch/[\w-]+"""),
        ),
        extractorKeys = listOf("facebook", "fb"),
        loginUrl = "https://www.facebook.com/login/",
        cookieDomain = "https://www.facebook.com",
    ),
    SitePlatform(
        name = "Reddit",
        homeUrl = "https://www.reddit.com",
        argb = 0xFFFF4500,
        videoPatterns = listOf(
            Regex("""reddit\.com/r/[\w-]+/comments/[\w-]+"""),
            Regex("""redd\.it/[\w-]+"""),
        ),
        extractorKeys = listOf("reddit"),
        loginUrl = "https://www.reddit.com/login/",
        cookieDomain = "https://www.reddit.com",
    ),
    SitePlatform(
        name = "VK",
        homeUrl = "https://vk.com",
        argb = 0xFF0077FF,
        videoPatterns = listOf(
            Regex("""vk\.com/video-?\d+_\d+"""),
            Regex("""vk\.ru/video-?\d+_\d+"""),
            Regex("""vkvideo\.ru/video-?\d+_\d+"""),
            Regex("""vk\.com/clip-?\d+_\d+"""),
            Regex("""vk\.ru/clip-?\d+_\d+"""),
            Regex("""vkvideo\.ru/clip-?\d+_\d+"""),
            // Any other vkvideo.ru page is still VK content — needed so cookie/gallery
            // lookups and failure guidance apply to unusual URL shapes too.
            Regex("""vkvideo\.ru/"""),
        ),
        extractorKeys = listOf("vk"),
        loginUrl = "https://vk.com/login",
        cookieDomain = "https://vk.com",
        cookieDomains = listOf("https://vk.ru", "https://vkvideo.ru"),
    ),
)

/** The platform referenced by a cookie key, or null if the key doesn't match any known platform. */
fun platformForCookieKey(key: String): SitePlatform? =
    SUPPORTED_PLATFORMS.firstOrNull { it.cookieKey == key }

/**
 * Leading labels sites swap between the same account, dropped before any host comparison:
 * YouTube's own card opens `m.youtube.com` while its cookie domain is `www.youtube.com`.
 */
private val HOST_LABELS = listOf("www", "m", "mobile")

/** [host] lowercased and without a leading [HOST_LABELS] label, so both sides compare equal. */
private fun registrableHost(host: String): String {
    val h = host.trim().lowercase().removeSuffix(".")
    return HOST_LABELS.firstOrNull { h.startsWith("$it.") }?.let { h.removePrefix("$it.") } ?: h
}

/**
 * The cookie domains as bare hosts, primary first, with the leading label stripped.
 *
 * `java.net.URI` rather than `android.net.Uri`: this file has to stay runnable on a plain JVM
 * for [PlatformsTest].
 */
private val SitePlatform.registrableCookieHosts: List<String>
    get() = (listOf(cookieDomain) + cookieDomains)
        .mapNotNull { url -> runCatching { URI(url).host }.getOrNull() }
        .filter { it.isNotBlank() }
        .map { registrableHost(it) }
        .distinct()

/**
 * The platform a browser page belongs to, given its bare host, or null if the app has no
 * cookie profile for that site.
 *
 * Registrable-domain aware, because a site's card, its login redirect and its pages rarely sit
 * on the same host. The match is a label-boundary suffix: `m.youtube.com`, `www.youtube.com`
 * and `music.youtube.com` all resolve to YouTube, while `youtube.com.evil.com` and
 * `notyoutube.com` do not, since a bare `endsWith` would let either pass as YouTube.
 */
fun platformForHost(host: String): SitePlatform? {
    val target = registrableHost(host)
    if (target.isEmpty()) return null
    return SUPPORTED_PLATFORMS.firstOrNull { platform ->
        platform.registrableCookieHosts.any { domain ->
            target == domain || target.endsWith(".$domain")
        }
    }
}

/** The platform whose video-page pattern matches [url], or null if this isn't a known video page. */
fun platformForVideoUrl(url: String): SitePlatform? =
    SUPPORTED_PLATFORMS.firstOrNull { p -> p.videoPatterns.any { it.containsMatchIn(url) } }

/**
 * The platform for a yt-dlp extractor key. Exact matches win before substring matches, and
 * single-character keys ("x") are never substring-matched — "x" appears inside almost every
 * extractor key, so a bare `contains` would mislabel unrelated sites as X / Twitter.
 */
fun platformForExtractorKey(key: String): SitePlatform? {
    val k = key.lowercase()
    return SUPPORTED_PLATFORMS.firstOrNull { p -> p.extractorKeys.any { it == k } }
        ?: SUPPORTED_PLATFORMS.firstOrNull { p ->
            p.extractorKeys.any { it.length > 1 && k.contains(it) }
        }
}

private val TIKTOK_HOST = Regex("""^(https?://)(?:m\.|www\.)?tiktok\.com/""", RegexOption.IGNORE_CASE)

/**
 * TikTok video URLs often carry tracking / share-sheet query parameters (e.g.
 * `?is_copy_url=1&sender_device=pc`) that confuse yt-dlp's extractor and can trigger
 * an impersonator / sign-in warning. Stripping all query params from the canonical
 * /@user/video/<id> path gives yt-dlp a clean target.
 */
private val TIKTOK_VIDEO_QUERY = Regex(
    """^(https?://[\w.]*tiktok\.com/@[\w.-]+/video/\d+)\?.*$""",
    RegexOption.IGNORE_CASE,
)

private val TIKTOK_PHOTO_QUERY = Regex(
    """^(https?://[\w.]*tiktok\.com/@[\w.-]+/photo/\d+)\?.*$""",
    RegexOption.IGNORE_CASE,
)

const val TIKTOK_PHOTO_MSG =
    "TikTok photo/slideshow posts require Image quality — switch to Image and try again."

/**
 * Canonicalise a URL for yt-dlp. TikTok's extractor requires a literal `www.` on
 * /@user/video/<id>, but the in-app WebView can land on `m.tiktok.com` or the bare domain.
 * Short links (vm./vt./t/) are left alone — their host is already what the extractor wants.
 *
 * Also strips all query parameters from TikTok /@user/video/<id> URLs, since tracking
 * params confuse yt-dlp's extractor (impersonator / sign-in warnings).
 */
fun normalizeForEngine(url: String): String {
    val normalized = TIKTOK_HOST.replace(url) { "${it.groupValues[1]}www.tiktok.com/" }
    val noVideoQuery = TIKTOK_VIDEO_QUERY.replace(normalized) { it.groupValues[1] }
    return TIKTOK_PHOTO_QUERY.replace(noVideoQuery) { it.groupValues[1] }
}

private val TIKTOK_PHOTO_PATH = Regex("""tiktok\.com/@[\w.-]+/photo/\d+""", RegexOption.IGNORE_CASE)

/** True if [url] is a TikTok photo/slideshow post (/@user/photo/<id>). */
fun isTikTokPhotoUrl(url: String): Boolean = TIKTOK_PHOTO_PATH.containsMatchIn(url)

/**
 * A user-facing reason this URL can't be downloaded, or null if it looks fine.
 * TikTok photo/slideshow posts are now supported via Image quality.
 */
fun unsupportedContentReason(url: String): String? = null

/** Thrown when a URL is recognisably something the engine cannot download. */
class UnsupportedContentException(message: String) : Exception(message)

// --- In-app browser URL handling ------------------------------------------------------------

/** True for schemes a WebView can actually load. Anything else needs intercepting. */
fun isWebUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

// `;` belongs in both halves: intent:// packs its extras as `#Intent;a=1;b=2;end`, so the
// parameter is semicolon-delimited on the left and semicolon-terminated on the right. Omitting
// it both misses the match and swallows the trailing `;end` into the URL.
private val APP_LINK_FALLBACK = Regex(
    """[?&#;](?:params_url|S\.browser_fallback_url|browser_fallback_url)=([^&#;]+)""",
    RegexOption.IGNORE_CASE,
)

/**
 * The plain web URL hidden inside an app deep-link, or null if it carries none.
 *
 * Mobile sites try to bounce visitors into their native app with a custom scheme, which a
 * WebView cannot load (ERR_UNKNOWN_URL_SCHEME). TikTok's looks like
 * `snssdk1340://aweme/detail/<id>?...&params_url=https%3A%2F%2Fwww.tiktok.com%2F...`, and
 * Android's generic `intent://` form uses `S.browser_fallback_url`. Both smuggle the real
 * page along, so we can stay in the browser instead of dead-ending or ejecting the user.
 */
fun webFallbackFromAppLink(url: String): String? {
    val encoded = APP_LINK_FALLBACK.find(url)?.groupValues?.get(1) ?: return null
    val decoded = runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrNull() ?: return null
    return decoded.takeIf { isWebUrl(it) }
}

// --- Export folders ------------------------------------------------------------

/**
 * Folder-safe rendering of any export bucket name: alphanumerics, dash, underscore, spaces.
 * Anything else is dropped. Falls back to "Other" for names that sanitise to nothing.
 */
fun sanitizeExportFolder(name: String): String =
    name.filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == ' ' }
        .trim()
        .replace(Regex(" +"), " ")
        .ifBlank { "Other" }

/**
 * Per-source sub-folder for the export destination, derived from the platform's display name:
 * "X / Twitter" exports into "X". Falls back to "Other" when the name sanitises to nothing.
 */
fun SitePlatform.exportSubDir(): String = sanitizeExportFolder(name.substringBefore("/").trim())
