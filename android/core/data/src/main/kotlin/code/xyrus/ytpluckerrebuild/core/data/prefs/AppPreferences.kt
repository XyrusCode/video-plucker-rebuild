package code.xyrus.ytpluckerrebuild.core.data.prefs

import android.content.Context
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _browserOptIn = MutableStateFlow(prefs.getBoolean(KEY_BROWSER_OPT_IN, false))
    val browserOptIn: StateFlow<Boolean> = _browserOptIn.asStateFlow()

    fun setBrowserOptIn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BROWSER_OPT_IN, enabled).apply()
        _browserOptIn.value = enabled
    }

    private val _animeOptIn = MutableStateFlow(prefs.getBoolean(KEY_ANIME_OPT_IN, false))
    val animeOptIn: StateFlow<Boolean> = _animeOptIn.asStateFlow()

    fun setAnimeOptIn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ANIME_OPT_IN, enabled).apply()
        _animeOptIn.value = enabled
    }

    private val _bookmarksOptIn = MutableStateFlow(prefs.getBoolean(KEY_BOOKMARKS_OPT_IN, true))
    val bookmarksOptIn: StateFlow<Boolean> = _bookmarksOptIn.asStateFlow()

    fun setBookmarksOptIn(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BOOKMARKS_OPT_IN, enabled).apply()
        _bookmarksOptIn.value = enabled
    }

    // -----------------------------------------------------------------------------------
    // Terms of Use acceptance
    // -----------------------------------------------------------------------------------

    private val _termsAccepted = MutableStateFlow(
        prefs.getBoolean(KEY_TERMS_ACCEPTED, false),
    )
    val termsAccepted: StateFlow<Boolean> = _termsAccepted.asStateFlow()

    fun acceptTerms() {
        prefs.edit().putBoolean(KEY_TERMS_ACCEPTED, true).apply()
        _termsAccepted.value = true
    }

    // -----------------------------------------------------------------------------------
    // Walkthrough (first-launch guide)
    // -----------------------------------------------------------------------------------

    // Existing users (terms already accepted) skip the walkthrough; new users see it once.
    private val _walkthroughSeen = MutableStateFlow(
        prefs.getBoolean(KEY_WALKTHROUGH_SEEN, prefs.contains(KEY_TERMS_ACCEPTED)),
    )
    val walkthroughSeen: StateFlow<Boolean> = _walkthroughSeen.asStateFlow()

    fun markWalkthroughSeen() {
        prefs.edit().putBoolean(KEY_WALKTHROUGH_SEEN, true).apply()
        _walkthroughSeen.value = true
    }

    // -----------------------------------------------------------------------------------
    // Dynamic platform keys — built-in + user-added custom sites
    // -----------------------------------------------------------------------------------

    /** All platform keys the user has active: built-in plus any custom additions. */
    private val _allPlatformKeys = MutableStateFlow(loadAllPlatformKeys())
    val allPlatformKeys: StateFlow<List<String>> = _allPlatformKeys.asStateFlow()

    private fun loadAllPlatformKeys(): List<String> {
        val custom = prefs.getStringSet(KEY_CUSTOM_PLATFORM_KEYS, emptySet()) ?: emptySet()
        return BUILT_IN_PLATFORM_KEYS + custom.sorted()
    }

    /** Add a custom platform by its domain (e.g. "vk.ru"). */
    fun addCustomPlatform(domain: String) {
        val key = domain.lowercase().trim().replace(Regex("[^a-z0-9.-]"), "")
        if (key.isBlank() || BUILT_IN_PLATFORM_KEYS.contains(key)) return
        val updated = _allPlatformKeys.value.toMutableSet().apply { add(key) }
        prefs.edit().putStringSet(KEY_CUSTOM_PLATFORM_KEYS, updated - BUILT_IN_PLATFORM_KEYS.toSet()).apply()
        _allPlatformKeys.value = updated.toList()
    }

    /** Remove a custom platform and its associated cookie data. */
    fun removeCustomPlatform(key: String) {
        if (BUILT_IN_PLATFORM_KEYS.contains(key)) return
        val updated = _allPlatformKeys.value - key
        prefs.edit()
            .putStringSet(KEY_CUSTOM_PLATFORM_KEYS, updated.toSet() - BUILT_IN_PLATFORM_KEYS.toSet())
            .remove(cookiesKey(key))
            .remove(cookieFilePrefKey(key))
            .apply()
        _allPlatformKeys.value = updated
        _loggedInPlatforms.value = _loggedInPlatforms.value - key
        _cookieFilePlatforms.value = _cookieFilePlatforms.value - key
    }

    // -----------------------------------------------------------------------------------
    // WebView login cookies per platform
    // -----------------------------------------------------------------------------------

    private val _loggedInPlatforms = MutableStateFlow(
        (BUILT_IN_PLATFORM_KEYS + loadCustomKeys()).associateWith { key ->
            prefs.getString(cookiesKey(key), null) != null
        },
    )
    val loggedInPlatforms: StateFlow<Map<String, Boolean>> = _loggedInPlatforms.asStateFlow()

    private fun loadCustomKeys(): List<String> =
        (prefs.getStringSet(KEY_CUSTOM_PLATFORM_KEYS, emptySet()) ?: emptySet()).toList()

    fun getCookies(platformKey: String): String? =
        prefs.getString(cookiesKey(platformKey), null)

    fun setCookies(platformKey: String, cookies: String) {
        prefs.edit().putString(cookiesKey(platformKey), cookies).apply()
        _loggedInPlatforms.value = _loggedInPlatforms.value + (platformKey to true)
    }

    fun clearCookies(platformKey: String) {
        prefs.edit().remove(cookiesKey(platformKey)).apply()
        _loggedInPlatforms.value = _loggedInPlatforms.value + (platformKey to false)
    }

    fun isLoggedIn(platformKey: String): Boolean =
        prefs.getString(cookiesKey(platformKey), null) != null

    // -----------------------------------------------------------------------------------
    // Cookie file import (cookies.txt files saved to internal storage)
    // -----------------------------------------------------------------------------------

    /** Reactive map of platformKey → has imported cookie file, so UI updates instantly on import/clear. */
    private val _cookieFilePlatforms = MutableStateFlow(
        (BUILT_IN_PLATFORM_KEYS + loadCustomKeys()).associateWith { key ->
            prefs.getString(cookieFilePrefKey(key), null) != null
        },
    )
    val cookieFilePlatforms: StateFlow<Map<String, Boolean>> = _cookieFilePlatforms.asStateFlow()

    fun getCookieFilePath(platformKey: String): String? =
        prefs.getString(cookieFilePrefKey(platformKey), null)

    fun setCookieFilePath(platformKey: String, path: String) {
        prefs.edit().putString(cookieFilePrefKey(platformKey), path).apply()
        _cookieFilePlatforms.value = _cookieFilePlatforms.value + (platformKey to true)
    }

    fun setCookieFileOriginalName(platformKey: String, name: String) {
        prefs.edit().putString(cookieOriginalNamePrefKey(platformKey), name).apply()
    }

    fun getCookieFileOriginalName(platformKey: String): String? =
        prefs.getString(cookieOriginalNamePrefKey(platformKey), null)

    private fun cookieOriginalNamePrefKey(platformKey: String): String = cookieOriginalNameKey(platformKey)

    fun clearCookieFilePath(platformKey: String) {
        prefs.edit().remove(cookieFilePrefKey(platformKey)).apply()
        _cookieFilePlatforms.value = _cookieFilePlatforms.value + (platformKey to false)
    }

    fun clearAllCookieFiles() {
        val editor = prefs.edit()
        _allPlatformKeys.value.forEach { editor.remove(cookieFilePrefKey(it)) }
        editor.apply()
        _cookieFilePlatforms.value = _allPlatformKeys.value.associateWith { false }
    }

    private fun cookieFilePrefKey(platformKey: String): String = cookieFileKey(platformKey)

    // -----------------------------------------------------------------------------------
    // Auto-update settings
    // -----------------------------------------------------------------------------------

    private val _autoUpdate = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_UPDATE, true),
    )
    val autoUpdate: StateFlow<Boolean> = _autoUpdate.asStateFlow()

    fun setAutoUpdate(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
        _autoUpdate.value = enabled
    }

    // -----------------------------------------------------------------------------------
    // Auto-download updates
    // -----------------------------------------------------------------------------------

    private val _autoDownload = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_DOWNLOAD, true),
    )
    val autoDownload: StateFlow<Boolean> = _autoDownload.asStateFlow()

    fun setAutoDownload(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD, enabled).apply()
        _autoDownload.value = enabled
    }

    // -----------------------------------------------------------------------------------
    // Theme mode: "default" or "night_owl"
    // -----------------------------------------------------------------------------------

    private val _themeMode = MutableStateFlow(prefs.getString(KEY_THEME_MODE, "default") ?: "default")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    fun setThemeMode(mode: String) {
        prefs.edit().putString(KEY_THEME_MODE, mode).apply()
        _themeMode.value = mode
    }

    // -----------------------------------------------------------------------------------
    // Default download quality
    // -----------------------------------------------------------------------------------

    /**
     * The quality every download starts from, stored as a [Quality] id.
     *
     * 480p unless the user picks something else on the Pluck tab or here in
     * Settings. A choice on the Pluck tab is written back by the view model's
     * quality handler, so the two controls stay one setting.
     */
    private val _defaultQuality = MutableStateFlow(
        prefs.getString(KEY_DEFAULT_QUALITY, null) ?: Quality.DEFAULT.id,
    )
    val defaultQuality: StateFlow<String> = _defaultQuality.asStateFlow()

    fun setDefaultQuality(id: String) {
        prefs.edit().putString(KEY_DEFAULT_QUALITY, id).apply()
        _defaultQuality.value = id
    }

    /** Timestamp (epoch ms) of the last update check. Used for daily cooldown. */
    fun getLastUpdateCheckMs(): Long =
        prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun setLastUpdateCheckMs(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, timestamp).apply()
    }

    // -----------------------------------------------------------------------------------
    // Download resilience
    // -----------------------------------------------------------------------------------

    /**
     * Hold a download whose transfer died because the network went away and pick it back up once
     * a validated network returns, instead of failing the job.
     *
     * On by default: a download dying because Wi-Fi blipped is a bug, not something to opt into.
     * Turning it off makes network failures fail fast, which suits a metered or deliberately flaky
     * connection where the user would rather retry by hand.
     */
    private val _autoResumeDownloads = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_RESUME_DOWNLOADS, true),
    )
    val autoResumeDownloads: StateFlow<Boolean> = _autoResumeDownloads.asStateFlow()

    fun setAutoResumeDownloads(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RESUME_DOWNLOADS, enabled).apply()
        _autoResumeDownloads.value = enabled
    }

    /**
     * Cap on concurrently running regular downloads. 0 means no cap — everything starts
     * immediately, which is how the app behaved before the setting existed. Stream (anime)
     * downloads are never queued: they are already one episode per gesture.
     */
    private val _maxConcurrentDownloads = MutableStateFlow(
        prefs.getInt(KEY_MAX_CONCURRENT_DOWNLOADS, 0),
    )
    val maxConcurrentDownloads: StateFlow<Int> = _maxConcurrentDownloads.asStateFlow()

    fun setMaxConcurrentDownloads(value: Int) {
        prefs.edit().putInt(KEY_MAX_CONCURRENT_DOWNLOADS, value.coerceAtLeast(0)).apply()
        _maxConcurrentDownloads.value = value.coerceAtLeast(0)
    }

    // -----------------------------------------------------------------------------------
    // TikTok web fallback extractor arg
    // -----------------------------------------------------------------------------------

    /**
     * Pass `web_fallback` to yt-dlp's TikTok extractor. Helps on some regions/networks
     * where the mobile API path is blocked; off by default to keep the default stable.
     */
    private val _tiktokWebFallback = MutableStateFlow(
        prefs.getBoolean(KEY_TIKTOK_WEB_FALLBACK, false),
    )
    val tiktokWebFallback: StateFlow<Boolean> = _tiktokWebFallback.asStateFlow()

    fun setTiktokWebFallback(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TIKTOK_WEB_FALLBACK, enabled).apply()
        _tiktokWebFallback.value = enabled
    }

    companion object {
        const val PREFS_NAME = "app_prefs"
        private const val KEY_BROWSER_OPT_IN = "browser_opt_in"
        private const val KEY_ANIME_OPT_IN = "anime_opt_in"
        private const val KEY_BOOKMARKS_OPT_IN = "bookmarks_opt_in"
        private const val KEY_TERMS_ACCEPTED = "terms_accepted"
        private const val KEY_WALKTHROUGH_SEEN = "walkthrough_seen"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_AUTO_DOWNLOAD = "auto_download"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AUTO_RESUME_DOWNLOADS = "auto_resume_downloads"
        private const val KEY_MAX_CONCURRENT_DOWNLOADS = "max_concurrent_downloads"
        private const val KEY_TIKTOK_WEB_FALLBACK = "tiktok_web_fallback"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_CUSTOM_PLATFORM_KEYS = "custom_platform_keys"
        private const val KEY_DEFAULT_QUALITY = "default_quality"

        /** Built-in platforms that ship with the app. */
        val BUILT_IN_PLATFORM_KEYS = listOf(
            "youtube", "twitter", "tiktok", "instagram", "facebook", "reddit", "vk",
        )

        /**
         * Pref-key builders for the per-platform cookie state.
         *
         * These live in the companion rather than on the instance because [SettingsDump] writes
         * `cookie_file_<key>` directly through a SharedPreferences editor. When the dump carried
         * its own copy of these strings it drifted from the store, and a restored cookie file was
         * written to disk with no pref pointing at it, so [CookieResolver] never found it again.
         */
        internal fun cookiesKey(platformKey: String): String = "cookies_$platformKey"

        internal fun cookieFileKey(platformKey: String): String = "cookie_file_$platformKey"

        internal fun cookieOriginalNameKey(platformKey: String): String =
            "cookie_original_name_$platformKey"

        /** Map platform cookie keys to their cookie file names. */
        val COOKIE_FILE_NAMES = mapOf(
            "youtube" to "youtube.txt",
            "twitter" to "x.txt",
            "tiktok" to "tiktok.txt",
            "instagram" to "instagram.txt",
            "facebook" to "facebook.txt",
            "reddit" to "reddit.txt",
            "vk" to "vk.txt",
        )
    }
}
