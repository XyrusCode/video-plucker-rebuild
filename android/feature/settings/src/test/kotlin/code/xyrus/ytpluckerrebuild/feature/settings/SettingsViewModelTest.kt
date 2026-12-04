package code.xyrus.ytpluckerrebuild.feature.settings

import code.xyrus.ytpluckerrebuild.core.domain.AppBackupService
import code.xyrus.ytpluckerrebuild.core.domain.AppRelease
import code.xyrus.ytpluckerrebuild.core.domain.AppSettings
import code.xyrus.ytpluckerrebuild.core.domain.AppUpdate
import code.xyrus.ytpluckerrebuild.core.domain.BackupRestoreResult
import code.xyrus.ytpluckerrebuild.core.domain.BetaFlagsRepository
import code.xyrus.ytpluckerrebuild.core.domain.BetaFlagsState
import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository
import code.xyrus.ytpluckerrebuild.core.domain.ThemeMode
import code.xyrus.ytpluckerrebuild.core.domain.UpdateDownloader
import code.xyrus.ytpluckerrebuild.core.domain.UpdateRepository
import code.xyrus.ytpluckerrebuild.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun betaFlagTogglesDelegateToRepository() = runTest {
        val beta = FakeBetaFlagsRepository()
        val vm = viewModel(betaFlags = beta)

        vm.onEvent(SettingsEvent.SetBrowserOptIn(true))
        vm.onEvent(SettingsEvent.SetAnimeOptIn(true))
        vm.onEvent(SettingsEvent.SetBookmarksOptIn(false))

        assertTrue(beta.browserOptInSet)
        assertTrue(beta.animeOptInSet)
        assertFalse(beta.bookmarksOptInSet ?: true)
    }

    @Test
    fun checkForUpdatesSurfacesAvailableUpdate() = runTest {
        val update = AppUpdate(latest = AppRelease(version = "9.0.0", url = "https://example.com"))
        val vm = viewModel(updateRepository = FakeUpdateRepository(Result.success(update)))

        vm.onEvent(SettingsEvent.CheckForUpdates)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        val state = vm.state.value.updateCheck
        assertTrue(state is UpdateCheckState.Available)
        assertEquals("9.0.0", state.update.latest.version)
    }

    @Test
    fun exportDumpEmitsExportEffect() = runTest {
        val vm = viewModel(backupService = FakeBackupService(exportJson = """{"dumpVersion":3}"""))
        val effects = mutableListOf<SettingsEffect>()
        val job = kotlinx.coroutines.launch {
            vm.effect.collect { effects.add(it) }
        }

        vm.onEvent(SettingsEvent.ExportDumpRequested)
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()

        val effect = effects.filterIsInstance<SettingsEffect.ExportDump>().first()
        assertEquals("""{"dumpVersion":3}""", effect.json)
        job.cancel()
    }

    private fun viewModel(
        settingsRepository: SettingsRepository = FakeSettingsRepository(),
        updateRepository: UpdateRepository = FakeUpdateRepository(Result.success(null)),
        updateDownloader: UpdateDownloader = FakeUpdateDownloader(Result.success("app.apk")),
        backupService: AppBackupService = FakeBackupService(),
        betaFlags: BetaFlagsRepository = FakeBetaFlagsRepository(),
    ): SettingsViewModel {
        return SettingsViewModel(
            settings = settingsRepository,
            updates = updateRepository,
            appInfo = AppInfo(versionName = "7.0.0", versionCode = 70),
            updateDownloader = updateDownloader,
            backupService = backupService,
            betaFlags = betaFlags,
        )
    }
}

private class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    private val _settings = MutableStateFlow(initial)
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        _settings.value = transform(_settings.value)
    }
}

private class FakeUpdateRepository(private val result: Result<AppUpdate?>) : UpdateRepository {
    override suspend fun availableUpdate(installedVersion: String): AppUpdate? = result.getOrNull()

    override suspend fun checkNow(installedVersion: String): Result<AppUpdate?> = result

    override suspend fun dismiss(release: AppRelease) = Unit
}

private class FakeUpdateDownloader(private val result: Result<String>) : UpdateDownloader {
    override suspend fun downloadLatest(): Result<String> = result
}

private class FakeBackupService(
    private val exportJson: String = "{}",
    private val restoreResult: BackupRestoreResult = BackupRestoreResult(1, 1, 1),
) : AppBackupService {
    override fun exportJson(): String = exportJson

    override fun importJson(json: String): BackupRestoreResult = restoreResult

    override fun suggestedFileName(versionName: String?): String = "backup.json"
}

private class FakeBetaFlagsRepository : BetaFlagsRepository {
    private val _state = MutableStateFlow(BetaFlagsState())
    override val state: StateFlow<BetaFlagsState> = _state.asStateFlow()

    var browserOptInSet: Boolean? = null
    var animeOptInSet: Boolean? = null
    var bookmarksOptInSet: Boolean? = null

    override fun setBrowserOptIn(enabled: Boolean) {
        browserOptInSet = enabled
        _state.value = _state.value.copy(browserOptIn = enabled)
    }

    override fun setAnimeOptIn(enabled: Boolean) {
        animeOptInSet = enabled
        _state.value = _state.value.copy(animeOptIn = enabled)
    }

    override fun setBookmarksOptIn(enabled: Boolean) {
        bookmarksOptInSet = enabled
        _state.value = _state.value.copy(bookmarksOptIn = enabled)
    }
}
