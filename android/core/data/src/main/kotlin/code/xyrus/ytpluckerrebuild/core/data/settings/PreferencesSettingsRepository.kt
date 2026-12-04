package code.xyrus.ytpluckerrebuild.core.data.settings

import code.xyrus.ytpluckerrebuild.core.domain.APP_LOCK_MAX_MINUTES
import code.xyrus.ytpluckerrebuild.core.domain.AppSettings
import code.xyrus.ytpluckerrebuild.core.domain.SettingsRepository
import code.xyrus.ytpluckerrebuild.core.domain.SettingsStyle
import code.xyrus.ytpluckerrebuild.core.domain.ShareOpens
import code.xyrus.ytpluckerrebuild.core.domain.ThemeMode
import code.xyrus.ytpluckerrebuild.core.domain.UpdateNoticeStyle
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Non-sensitive UI preferences. Unknown stored values fall back to [AppSettings] defaults.
 */
internal class PreferencesSettingsRepository(
    private val prefs: Settings,
) : SettingsRepository {

    private val mutex = Mutex()

    private val _settings = MutableStateFlow(read())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override suspend fun update(transform: (AppSettings) -> AppSettings) = mutex.withLock {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.putString(KEY_THEME, next.theme.name)
        prefs.putBoolean(KEY_SHARE_MENU, next.showInShareMenu)
        prefs.putString(KEY_SHARE_OPENS, next.shareOpens.name)
        prefs.putBoolean(KEY_NOTIFICATIONS, next.notifications)
        prefs.putBoolean(KEY_NOTIFICATIONS_INTRO, next.notificationsIntroShown)
        prefs.putString(KEY_UPDATE_NOTICE, next.updateNotice.name)
        prefs.putBoolean(KEY_WHATS_NEW_BUTTON, next.whatsNewButton)
        prefs.putString(KEY_SETTINGS_STYLE, next.settingsStyle.name)
        val previewFraction = next.settingsPreviewFraction
        if (previewFraction == null) prefs.remove(KEY_PREVIEW_FRACTION) else prefs.putFloat(KEY_PREVIEW_FRACTION, previewFraction)
        prefs.putBoolean(KEY_EDIT_MARKS, next.showEditMarks)
        prefs.putBoolean(KEY_APP_LOCK, next.appLock)
        prefs.putInt(KEY_APP_LOCK_MINUTES, next.appLockAfterMinutes)
        prefs.putBoolean(KEY_APP_LOCK_ON_LEAVE, next.appLockOnLeave)
        prefs.putBoolean(KEY_APP_LOCK_ON_SCREEN_OFF, next.appLockOnScreenOff)
        prefs.putInt(KEY_APP_LOCK_SCREEN_OFF_MINUTES, next.appLockScreenOffMinutes)
        prefs.putString(KEY_APP_LOCK_TRUSTED_WIFI, Json.encodeToString(ListSerializer(String.serializer()), next.appLockTrustedWifi))
    }

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = ThemeMode.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_THEME) } ?: defaults.theme,
            showInShareMenu = prefs.getBoolean(KEY_SHARE_MENU, defaults.showInShareMenu),
            shareOpens = ShareOpens.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_SHARE_OPENS) } ?: defaults.shareOpens,
            notifications = prefs.getBoolean(KEY_NOTIFICATIONS, defaults.notifications),
            notificationsIntroShown = prefs.getBoolean(KEY_NOTIFICATIONS_INTRO, defaults.notificationsIntroShown),
            updateNotice = UpdateNoticeStyle.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_UPDATE_NOTICE) }
                ?: defaults.updateNotice,
            whatsNewButton = prefs.getBoolean(KEY_WHATS_NEW_BUTTON, defaults.whatsNewButton),
            settingsStyle = SettingsStyle.entries.firstOrNull { it.name == prefs.getStringOrNull(KEY_SETTINGS_STYLE) } ?: defaults.settingsStyle,
            settingsPreviewFraction = prefs.getFloatOrNull(KEY_PREVIEW_FRACTION)?.takeIf { it in 0f..1f },
            showEditMarks = prefs.getBoolean(KEY_EDIT_MARKS, defaults.showEditMarks),
            appLock = prefs.getBoolean(KEY_APP_LOCK, defaults.appLock),
            appLockAfterMinutes = prefs.getInt(KEY_APP_LOCK_MINUTES, defaults.appLockAfterMinutes)
                .takeIf { it in 0..APP_LOCK_MAX_MINUTES } ?: defaults.appLockAfterMinutes,
            appLockOnLeave = prefs.getBoolean(KEY_APP_LOCK_ON_LEAVE, defaults.appLockOnLeave),
            appLockOnScreenOff = prefs.getBoolean(KEY_APP_LOCK_ON_SCREEN_OFF, defaults.appLockOnScreenOff),
            appLockScreenOffMinutes = prefs.getInt(KEY_APP_LOCK_SCREEN_OFF_MINUTES, defaults.appLockScreenOffMinutes)
                .takeIf { it in 0..APP_LOCK_MAX_MINUTES } ?: defaults.appLockScreenOffMinutes,
            appLockTrustedWifi = prefs.getStringOrNull(KEY_APP_LOCK_TRUSTED_WIFI)?.let { stored ->
                try {
                    Json.decodeFromString(ListSerializer(String.serializer()), stored).distinct()
                } catch (_: IllegalArgumentException) {
                    null
                }
            } ?: defaults.appLockTrustedWifi,
        )
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_SHARE_MENU = "show_in_share_menu"
        const val KEY_SHARE_OPENS = "share_opens"
        const val KEY_NOTIFICATIONS = "notifications"
        const val KEY_NOTIFICATIONS_INTRO = "notifications_intro_shown"
        const val KEY_UPDATE_NOTICE = "update_notice"
        const val KEY_WHATS_NEW_BUTTON = "whats_new_button"
        const val KEY_EDIT_MARKS = "settings_edit_marks"
        const val KEY_SETTINGS_STYLE = "settings_style"
        const val KEY_PREVIEW_FRACTION = "settings_preview_fraction"
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_APP_LOCK_MINUTES = "app_lock_after_minutes"
        const val KEY_APP_LOCK_ON_LEAVE = "app_lock_on_leave"
        const val KEY_APP_LOCK_ON_SCREEN_OFF = "app_lock_on_screen_off"
        const val KEY_APP_LOCK_SCREEN_OFF_MINUTES = "app_lock_screen_off_minutes"
        const val KEY_APP_LOCK_TRUSTED_WIFI = "app_lock_trusted_wifi"
    }
}
