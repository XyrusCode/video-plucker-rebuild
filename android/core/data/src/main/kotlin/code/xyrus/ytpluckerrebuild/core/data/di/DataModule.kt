package code.xyrus.ytpluckerrebuild.core.data.di

import android.content.Context
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeRepository
import code.xyrus.ytpluckerrebuild.core.data.anime.DefaultAnimeRepository
import code.xyrus.ytpluckerrebuild.core.data.backup.AppBackupServiceImpl
import code.xyrus.ytpluckerrebuild.core.data.bookmarks.BookmarksRepositoryImpl
import code.xyrus.ytpluckerrebuild.core.data.download.DownloadRepositoryImpl
import code.xyrus.ytpluckerrebuild.core.data.events.AppVisibility
import code.xyrus.ytpluckerrebuild.core.data.events.ProcessLifecycleVisibility
import code.xyrus.ytpluckerrebuild.core.data.lock.AndroidLockNetworks
import code.xyrus.ytpluckerrebuild.core.data.lock.LockNetworks
import code.xyrus.ytpluckerrebuild.core.data.lock.LockTrust
import code.xyrus.ytpluckerrebuild.core.data.lock.PowerScreenState
import code.xyrus.ytpluckerrebuild.core.data.lock.ScreenState
import code.xyrus.ytpluckerrebuild.core.data.lock.VisibilityAppLock
import code.xyrus.ytpluckerrebuild.core.data.network.NetworkMonitor
import code.xyrus.ytpluckerrebuild.core.data.prefs.AppPreferences
import code.xyrus.ytpluckerrebuild.core.data.prefs.BetaFlagsRepositoryImpl
import code.xyrus.ytpluckerrebuild.core.data.prefs.FeatureFlags
import code.xyrus.ytpluckerrebuild.core.data.settings.PreferencesSettingsRepository
import code.xyrus.ytpluckerrebuild.core.data.share.FileShareStore
import code.xyrus.ytpluckerrebuild.core.data.share.ShareStore
import code.xyrus.ytpluckerrebuild.core.data.share.StoredShareRepository
import code.xyrus.ytpluckerrebuild.core.data.star.PreferencesGitHubStarRepository
import code.xyrus.ytpluckerrebuild.core.data.update.GitHubUpdateRepository
import code.xyrus.ytpluckerrebuild.core.data.update.GitHubWhatsNewRepository
import code.xyrus.ytpluckerrebuild.core.data.update.UpdateChecker
import code.xyrus.ytpluckerrebuild.core.domain.AppBackupService
import code.xyrus.ytpluckerrebuild.core.domain.AppLock
import code.xyrus.ytpluckerrebuild.core.domain.BetaFlagsRepository
import code.xyrus.ytpluckerrebuild.core.domain.DownloadRepository
import code.xyrus.ytpluckerrebuild.core.domain.GitHubStarRepository
import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository
import code.xyrus.ytpluckerrebuild.core.domain.ShareRepository
import code.xyrus.ytpluckerrebuild.core.domain.UpdateDownloader
import code.xyrus.ytpluckerrebuild.core.domain.UpdateRepository
import code.xyrus.ytpluckerrebuild.core.domain.WhatsNewRepository
import code.xyrus.ytpluckerrebuild.core.domain.WifiNetworks
import code.xyrus.ytpluckerrebuild.core.domain.repository.BookmarksRepository
import code.xyrus.ytpluckerrebuild.core.engine.EngineFetcher
import code.xyrus.ytpluckerrebuild.core.engine.EngineManager
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.io.File
/** Qualifier of the process-wide [CoroutineScope] that owns shared work. */
val AppScope = named("AppScope")

/** Qualifier of the non-sensitive key-value store. */
internal val SettingsStore = named("settings")

/**
 * Platform bindings: [AppVisibility], [ScreenState], [LockNetworks], the share store and the
 * settings store.
 */
private val platformDataModule = module {
    single<AppVisibility> { ProcessLifecycleVisibility() }
    single<ScreenState> { PowerScreenState(androidContext()) }
    single<LockNetworks> { AndroidLockNetworks(androidContext()) }
    single<Settings>(SettingsStore) {
        SharedPreferencesSettings(androidContext().getSharedPreferences("settings", Context.MODE_PRIVATE))
    }
    // What another app shared, until it is used: private and never backed up.
    single<ShareStore> { FileShareStore(File(androidContext().noBackupFilesDir, "share")) }
}

val dataModule = module {
    includes(platformDataModule)
    single(AppScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    single<SettingsRepository> { PreferencesSettingsRepository(get(SettingsStore)) }
    single<ShareRepository> { StoredShareRepository(get(), get(AppScope)) }

    single { UpdateChecker(androidContext()) }
    single<UpdateDownloader> { get<UpdateChecker>() }
    single<UpdateRepository> {
        val checker = get<UpdateChecker>()
        GitHubUpdateRepository(fetchReleases = { checker.fetchReleases() }, prefs = get(SettingsStore))
    }
    single<WhatsNewRepository> {
        GitHubWhatsNewRepository(fetchReleases = { emptyList() }, prefs = get(SettingsStore))
    }
    single<GitHubStarRepository> { PreferencesGitHubStarRepository(get(SettingsStore)) }

    // Download / engine (stores are objects; bindings here for stateful/DI-managed pieces).
    single { EngineFetcher(androidContext()) }
    single { EngineManager() }
    single<DownloadRepository> { DownloadRepositoryImpl(get()) }
    single { AppPreferences(androidContext()) }
    single { FeatureFlags() }
    single<BetaFlagsRepository> { BetaFlagsRepositoryImpl(get(), get(), get(AppScope)) }
    single<AppBackupService> { AppBackupServiceImpl(androidContext()) }
    single<BookmarksRepository> { BookmarksRepositoryImpl(get()) }
    single { NetworkMonitor(androidContext()) }
    single<AnimeRepository> { DefaultAnimeRepository() }

    single<WifiNetworks> { get<LockNetworks>() }
    single<AppLock> {
        val trust = LockTrust(get(), get())
        // The screen apart: some phones only pause the app when the screen turns off.
        VisibilityAppLock(
            settings = get(),
            appVisible = get<AppVisibility>().isVisible,
            screenOn = get<ScreenState>().on,
            scope = get(AppScope),
            trusted = trust::trusted,
        )
    }
}
