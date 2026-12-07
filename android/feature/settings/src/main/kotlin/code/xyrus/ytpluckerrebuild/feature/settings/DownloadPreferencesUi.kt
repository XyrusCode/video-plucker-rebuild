package code.xyrus.ytpluckerrebuild.feature.settings

/**
 * Downloader preferences owned by the data layer and wired down from the app shell, so this
 * feature keeps depending only on core:ui, core:mvi and core:domain.
 */
data class DownloadPreferencesUi(
    val defaultQualityId: String = "480",
    val maxConcurrentDownloads: Int = 0,
    val autoResume: Boolean = true,
    val tiktokWebFallback: Boolean = false,
)
