package code.xyrus.ytpluckerrebuild.feature.settings

import code.xyrus.ytpluckerrebuild.core.domain.AppSettings
import code.xyrus.ytpluckerrebuild.core.domain.AppUpdate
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

data class SettingsState(
    val settings: AppSettings = AppSettings(),
    val appInfo: AppInfo,
    val updateCheck: UpdateCheckState = UpdateCheckState.Idle,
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
    data object ResetAll : SettingsEvent
}

sealed interface SettingsEffect {
    data object ResetDone : SettingsEffect
}
