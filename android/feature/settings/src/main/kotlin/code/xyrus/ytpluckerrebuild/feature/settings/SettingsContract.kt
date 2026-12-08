package code.xyrus.ytpluckerrebuild.feature.settings

import code.xyrus.ytpluckerrebuild.core.domain.AppSettings
import code.xyrus.ytpluckerrebuild.core.domain.AppUpdate
import code.xyrus.ytpluckerrebuild.core.domain.BackupRestoreResult
import code.xyrus.ytpluckerrebuild.core.domain.BetaFlagsState
import code.xyrus.ytpluckerrebuild.core.domain.ShareOpens
import code.xyrus.ytpluckerrebuild.core.domain.ThemeMode
/** The installed build, shown in About and compared with the published releases. */
data class AppInfo(val versionName: String, val versionCode: Long)

/** What the "Check for updates" action is doing. */
sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val version: String) : UpdateCheckState
    data class Available(val update: AppUpdate) : UpdateCheckState
    data object Failed : UpdateCheckState
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data object Starting : UpdateDownloadState
    data class Started(val fileName: String) : UpdateDownloadState
    data class Failed(val message: String? = null) : UpdateDownloadState
}

data class SettingsState(
    val settings: AppSettings = AppSettings(),
    val appInfo: AppInfo,
    val updateCheck: UpdateCheckState = UpdateCheckState.Idle,
    val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val betaFlags: BetaFlagsState = BetaFlagsState(),
    val showTerms: Boolean = false,
    val showWalkthrough: Boolean = false,
    val pendingImportJson: String? = null,
    val lastRestoreResult: BackupRestoreResult? = null,
)

sealed interface SettingsEvent {
    data class SetTheme(val mode: ThemeMode) : SettingsEvent
    data class SetShareMenu(val enabled: Boolean) : SettingsEvent
    data class SetShareOpens(val opens: ShareOpens) : SettingsEvent
    data class SetNotifications(val enabled: Boolean) : SettingsEvent
    data class SetAppLock(val enabled: Boolean) : SettingsEvent
    data class SetAppLockOnLeave(val enabled: Boolean) : SettingsEvent
    data class SetAppLockAfterMinutes(val minutes: Int) : SettingsEvent
    data class SetAppLockOnScreenOff(val enabled: Boolean) : SettingsEvent
    data class SetAppLockScreenOffMinutes(val minutes: Int) : SettingsEvent
    data object CheckForUpdates : SettingsEvent
    data object DownloadUpdate : SettingsEvent
    data object ResetAll : SettingsEvent
    data class SetBrowserOptIn(val enabled: Boolean) : SettingsEvent
    data class SetAnimeOptIn(val enabled: Boolean) : SettingsEvent
    data class SetBookmarksOptIn(val enabled: Boolean) : SettingsEvent
    data object ExportDumpRequested : SettingsEvent
    data class ImportDumpLoaded(val json: String) : SettingsEvent
    data object ConfirmImport : SettingsEvent
    data object DismissImport : SettingsEvent
    data object ShowTerms : SettingsEvent
    data object HideTerms : SettingsEvent
    data object ShowWalkthrough : SettingsEvent
    data object HideWalkthrough : SettingsEvent
}

sealed interface SettingsEffect {
    data object ResetDone : SettingsEffect
    data class ExportDump(val json: String, val suggestedName: String) : SettingsEffect
    data class ImportFinished(val result: BackupRestoreResult) : SettingsEffect
    data class ShowMessage(val message: String) : SettingsEffect
}
