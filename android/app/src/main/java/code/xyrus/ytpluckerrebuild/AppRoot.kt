package code.xyrus.ytpluckerrebuild

import android.os.StatFs
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import code.xyrus.ytpluckerrebuild.core.data.history.DownloadHistory
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.domain.AppLock
import code.xyrus.ytpluckerrebuild.core.domain.DownloadRepository
import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository
import code.xyrus.ytpluckerrebuild.core.ui.components.VpBottomBar
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpNavItem
import code.xyrus.ytpluckerrebuild.core.ui.components.isActiveTransfer
import code.xyrus.ytpluckerrebuild.core.ui.platform.DeviceAuthResult
import code.xyrus.ytpluckerrebuild.core.ui.platform.rememberDeviceAuthenticator
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import code.xyrus.ytpluckerrebuild.core.ui.theme.isDarkMode
import code.xyrus.ytpluckerrebuild.feature.anime.AnimeRoute
import code.xyrus.ytpluckerrebuild.feature.browser.BrowserRoute
import code.xyrus.ytpluckerrebuild.feature.cookies.CookiesRoute
import code.xyrus.ytpluckerrebuild.feature.history.BookmarksRoute
import code.xyrus.ytpluckerrebuild.feature.history.HistoryRoute
import code.xyrus.ytpluckerrebuild.feature.pluck.PluckRoute
import code.xyrus.ytpluckerrebuild.feature.settings.DownloadPreferencesUi
import code.xyrus.ytpluckerrebuild.feature.settings.SettingsRoute
import code.xyrus.ytpluckerrebuild.feature.settings.TermsScreen
import code.xyrus.ytpluckerrebuild.feature.settings.WalkthroughScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/** Destinations of the Cobalt & Obsidian shell. The first four are bottom-bar tabs. */
private enum class Route { Downloads, Browser, Files, Settings, Bookmarks, Cookies, Anime }

private val TopLevelRoutes = setOf(Route.Downloads, Route.Browser, Route.Files, Route.Settings)

/**
 * Root of the app: applies the theme, gates the content behind the app lock and hosts the
 * Cobalt & Obsidian shell with its bottom navigation.
 */
@Composable
fun VideoPluckerApp(modifier: Modifier = Modifier) {
    val settingsRepository: SettingsRepository = koinInject()
    val appLock: AppLock = koinInject()
    val preferences: AppPreferences = koinInject()
    val downloadRepository: DownloadRepository = koinInject()
    val settings by settingsRepository.settings.collectAsStateWithLifecycle()
    val locked by appLock.locked.collectAsStateWithLifecycle()
    val termsAccepted by preferences.termsAccepted.collectAsStateWithLifecycle()
    val walkthroughSeen by preferences.walkthroughSeen.collectAsStateWithLifecycle()
    val transfers by downloadRepository.progress.collectAsStateWithLifecycle()
    val defaultQuality by preferences.defaultQuality.collectAsStateWithLifecycle()
    val maxConcurrent by preferences.maxConcurrentDownloads.collectAsStateWithLifecycle()
    val autoResume by preferences.autoResumeDownloads.collectAsStateWithLifecycle()
    val tiktokFallback by preferences.tiktokWebFallback.collectAsStateWithLifecycle()
    val context = LocalContext.current

    VpTheme(darkTheme = settings.theme.isDarkMode()) {
        Box(modifier.fillMaxSize()) {
            when {
                !termsAccepted -> TermsScreen(
                    onAccept = { preferences.acceptTerms() },
                    reviewMode = false,
                )
                !walkthroughSeen -> WalkthroughScreen(
                    onFinish = { preferences.markWalkthroughSeen() },
                    reviewMode = false,
                )
                else -> {
                    var route by rememberSaveable { mutableStateOf(Route.Downloads) }
                    var prefillUrl by rememberSaveable { mutableStateOf<String?>(null) }
                    var prefillQualityId by rememberSaveable { mutableStateOf<String?>(null) }
                    val activeTransfers = transfers.values.count { it.status.isActiveTransfer() }

                    BackHandler(enabled = route != Route.Downloads) { route = Route.Downloads }

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = VpTheme.colors.canvas,
                        contentWindowInsets = WindowInsets(0),
                        bottomBar = {
                            if (route in TopLevelRoutes) {
                                TransferBottomBar(
                                    selected = route,
                                    activeTransfers = activeTransfers,
                                    onSelect = { route = it },
                                )
                            }
                        },
                    ) { padding ->
                        Box(Modifier.fillMaxSize().padding(padding)) {
                            when (route) {
                                Route.Downloads -> PluckRoute(
                                    onOpenBookmarks = { route = Route.Bookmarks },
                                    onOpenCookies = { route = Route.Cookies },
                                    onOpenAnime = { route = Route.Anime },
                                    prefillUrl = prefillUrl,
                                    prefillQualityId = prefillQualityId,
                                    onPrefillConsumed = {
                                        prefillUrl = null
                                        prefillQualityId = null
                                    },
                                )
                                Route.Browser -> BrowserRoute(
                                    onBack = { route = Route.Downloads },
                                    onOpenCookies = { route = Route.Cookies },
                                    onPrefillPluck = { url ->
                                        prefillUrl = url
                                        prefillQualityId = null
                                        route = Route.Downloads
                                    },
                                )
                                Route.Files -> HistoryRoute(
                                    onBack = { route = Route.Downloads },
                                    onPrefillPluck = { url, qualityId ->
                                        prefillUrl = url
                                        prefillQualityId = qualityId
                                        route = Route.Downloads
                                    },
                                )
                                Route.Settings -> {
                                    val storage by produceState(initialValue = -1L to -1L) {
                                        value = withContext(Dispatchers.IO) {
                                            val used = DownloadHistory.current(context)
                                                .sumOf { it.sizeBytes ?: 0L }
                                            val stat = StatFs(context.filesDir.absolutePath)
                                            used to stat.availableBytes
                                        }
                                    }
                                    SettingsRoute(
                                        onBack = { route = Route.Downloads },
                                        downloadPreferences = DownloadPreferencesUi(
                                            defaultQualityId = defaultQuality,
                                            maxConcurrentDownloads = maxConcurrent,
                                            autoResume = autoResume,
                                            tiktokWebFallback = tiktokFallback,
                                        ),
                                        onSetDefaultQuality = preferences::setDefaultQuality,
                                        onSetMaxConcurrentDownloads = preferences::setMaxConcurrentDownloads,
                                        onSetAutoResume = preferences::setAutoResumeDownloads,
                                        onSetTiktokFallback = preferences::setTiktokWebFallback,
                                        storageUsedBytes = storage.first,
                                        storageFreeBytes = storage.second,
                                    )
                                }
                                Route.Bookmarks -> BookmarksRoute(onBack = { route = Route.Downloads })
                                Route.Cookies -> CookiesRoute(onBack = { route = Route.Downloads })
                                Route.Anime -> AnimeRoute(onBack = { route = Route.Downloads })
                            }
                        }
                    }
                    if (locked) LockOverlay(appLock)
                }
            }
        }
    }
}

@Composable
private fun TransferBottomBar(
    selected: Route,
    activeTransfers: Int,
    onSelect: (Route) -> Unit,
) {
    val items = listOf(
        VpNavItem(
            key = Route.Downloads.name,
            label = stringResource(R.string.nav_downloads),
            icon = Icons.Outlined.Download,
            testTag = "nav_downloads",
            badgeCount = activeTransfers,
        ),
        VpNavItem(
            key = Route.Browser.name,
            label = stringResource(R.string.nav_browser),
            icon = Icons.Outlined.Language,
            testTag = "nav_browser",
        ),
        VpNavItem(
            key = Route.Files.name,
            label = stringResource(R.string.nav_files),
            icon = Icons.Outlined.VideoLibrary,
            testTag = "nav_files",
        ),
        VpNavItem(
            key = Route.Settings.name,
            label = stringResource(R.string.nav_settings),
            icon = Icons.Outlined.Settings,
            testTag = "nav_settings",
        ),
    )
    VpBottomBar(
        items = items,
        selectedKey = selected.name,
        onSelect = { key -> onSelect(Route.valueOf(key)) },
    )
}

@Composable
private fun LockOverlay(appLock: AppLock) {
    val authenticator = rememberDeviceAuthenticator()
    val scope = rememberCoroutineScope()
    val promptTitle = stringResource(R.string.lock_prompt_title)
    val promptSubtitle = stringResource(R.string.lock_prompt_subtitle)
    var prompting by remember { mutableStateOf(false) }

    suspend fun prompt() {
        if (prompting) return
        prompting = true
        appLock.authenticating(true)
        val result = authenticator.authenticate(promptTitle, promptSubtitle)
        appLock.authenticating(false)
        prompting = false
        if (result == DeviceAuthResult.Success) appLock.unlock()
    }

    LaunchedEffect(Unit) { prompt() }

    Column(
        modifier = Modifier.fillMaxSize().background(VpTheme.colors.canvas).testTag("lock_screen"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.lock_title),
            style = MaterialTheme.typography.titleLarge,
            color = VpTheme.colors.textPrimary,
        )
        Text(
            text = stringResource(R.string.lock_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = VpTheme.colors.textSecondary,
            modifier = Modifier.padding(top = VpSpacing.sm),
        )
        VpButton(
            text = stringResource(R.string.lock_unlock),
            onClick = { scope.launch { prompt() } },
            modifier = Modifier.padding(top = VpSpacing.lg).testTag("unlock_button"),
        )
    }
}
