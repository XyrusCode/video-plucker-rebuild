package code.xyrus.ytpluckerrebuild.feature.settings

import androidx.lifecycle.viewModelScope
import code.xyrus.ytpluckerrebuild.core.domain.AppBackupService
import code.xyrus.ytpluckerrebuild.core.domain.AppSettings
import code.xyrus.ytpluckerrebuild.core.domain.BetaFlagsRepository
import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository
import code.xyrus.ytpluckerrebuild.core.domain.UpdateDownloader
import code.xyrus.ytpluckerrebuild.core.domain.UpdateRepository
import code.xyrus.ytpluckerrebuild.core.domain.reset
import code.xyrus.ytpluckerrebuild.core.mvi.BaseViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
class SettingsViewModel(
    private val settings: SettingsRepository,
    private val updates: UpdateRepository,
    appInfo: AppInfo,
    private val updateDownloader: UpdateDownloader,
    private val backupService: AppBackupService,
    private val betaFlags: BetaFlagsRepository,
) : BaseViewModel<SettingsState, SettingsEvent, SettingsEffect>(SettingsState(appInfo = appInfo)) {

    init {
        viewModelScope.launch {
            settings.settings.collectLatest { current ->
                updateState { it.copy(settings = current) }
            }
        }
        viewModelScope.launch {
            betaFlags.state.collectLatest { flags ->
                updateState { it.copy(betaFlags = flags) }
            }
        }
    }

    override fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.SetTheme -> edit { it.copy(theme = event.mode) }
            is SettingsEvent.SetShareMenu -> edit { it.copy(showInShareMenu = event.enabled) }
            is SettingsEvent.SetShareOpens -> edit { it.copy(shareOpens = event.opens) }
            is SettingsEvent.SetNotifications -> edit { it.copy(notifications = event.enabled) }
            is SettingsEvent.SetAppLock -> edit { it.copy(appLock = event.enabled) }
            is SettingsEvent.SetAppLockOnLeave -> edit { it.copy(appLockOnLeave = event.enabled) }
            is SettingsEvent.SetAppLockAfterMinutes -> edit { it.copy(appLockAfterMinutes = event.minutes) }
            is SettingsEvent.SetAppLockOnScreenOff -> edit { it.copy(appLockOnScreenOff = event.enabled) }
            is SettingsEvent.SetAppLockScreenOffMinutes -> edit { it.copy(appLockScreenOffMinutes = event.minutes) }
            SettingsEvent.CheckForUpdates -> checkForUpdates()
            SettingsEvent.DownloadUpdate -> downloadUpdate()
            SettingsEvent.ResetAll -> resetAll()
            is SettingsEvent.SetBrowserOptIn -> betaFlags.setBrowserOptIn(event.enabled)
            is SettingsEvent.SetAnimeOptIn -> betaFlags.setAnimeOptIn(event.enabled)
            is SettingsEvent.SetBookmarksOptIn -> betaFlags.setBookmarksOptIn(event.enabled)
            SettingsEvent.ExportDumpRequested -> exportDump()
            is SettingsEvent.ImportDumpLoaded -> updateState { it.copy(pendingImportJson = event.json) }
            SettingsEvent.ConfirmImport -> confirmImport()
            SettingsEvent.DismissImport -> updateState { it.copy(pendingImportJson = null) }
            SettingsEvent.ShowTerms -> updateState { it.copy(showTerms = true) }
            SettingsEvent.HideTerms -> updateState { it.copy(showTerms = false) }
            SettingsEvent.ShowWalkthrough -> updateState { it.copy(showWalkthrough = true) }
            SettingsEvent.HideWalkthrough -> updateState { it.copy(showWalkthrough = false) }
        }
    }

    private fun edit(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settings.update(transform) }
    }

    private fun checkForUpdates() {
        if (currentState.updateCheck is UpdateCheckState.Checking) return
        updateState { it.copy(updateCheck = UpdateCheckState.Checking, downloadState = UpdateDownloadState.Idle) }
        viewModelScope.launch {
            val check = try {
                updates.checkNow(currentState.appInfo.versionName)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            updateState { state ->
                val update = check?.getOrNull()
                state.copy(
                    updateCheck = when {
                        check == null || check.isFailure -> UpdateCheckState.Failed
                        update != null -> UpdateCheckState.Available(update)
                        else -> UpdateCheckState.UpToDate(state.appInfo.versionName)
                    },
                )
            }
        }
    }

    private fun downloadUpdate() {
        if (currentState.downloadState is UpdateDownloadState.Starting) return
        updateState { it.copy(downloadState = UpdateDownloadState.Starting) }
        viewModelScope.launch {
            val result = try {
                updateDownloader.downloadLatest()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            updateState { state ->
                state.copy(
                    downloadState = result.fold(
                        onSuccess = { UpdateDownloadState.Started(it) },
                        onFailure = { UpdateDownloadState.Failed(it.message) },
                    ),
                )
            }
            result.onFailure { error ->
                sendEffect(SettingsEffect.ShowMessage(error.message ?: "Download failed"))
            }
        }
    }

    private fun exportDump() {
        viewModelScope.launch {
            val result = runCatching {
                backupService.exportJson() to backupService.suggestedFileName(currentState.appInfo.versionName)
            }
            result.fold(
                onSuccess = { (json, name) -> sendEffect(SettingsEffect.ExportDump(json, name)) },
                onFailure = { sendEffect(SettingsEffect.ShowMessage(it.message ?: "Export failed")) },
            )
        }
    }

    private fun confirmImport() {
        val json = currentState.pendingImportJson ?: return
        viewModelScope.launch {
            val result = runCatching { backupService.importJson(json) }
            updateState { it.copy(pendingImportJson = null) }
            result.fold(
                onSuccess = { restore ->
                    updateState { it.copy(lastRestoreResult = restore) }
                    sendEffect(SettingsEffect.ImportFinished(restore))
                },
                onFailure = { sendEffect(SettingsEffect.ShowMessage(it.message ?: "Import failed")) },
            )
        }
    }

    private fun resetAll() {
        viewModelScope.launch {
            settings.update { it.reset() }
            sendEffect(SettingsEffect.ResetDone)
        }
    }
}
