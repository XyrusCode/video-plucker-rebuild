package code.xyrus.ytpluckerrebuild.core.domain

import kotlinx.coroutines.flow.StateFlow

/**
 * Contracts between presentation and data. Implementations live in `:core:data`; features
 * depend only on these interfaces and the domain models.
 */

/** A failure reported inside [Result] by a repository call. */
sealed class OpenCodeError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Credentials rejected (HTTP 401). */
    class Unauthorized(message: String = "Authentication failed", val httpStatus: Int? = null) : OpenCodeError(message)

    /** The remote end could not be reached (DNS, refused, timeout, TLS). */
    class Unreachable(message: String, cause: Throwable? = null) : OpenCodeError(message, cause)

    class NotFound(message: String, val httpStatus: Int? = null) : OpenCodeError(message)

    /** Any other HTTP or decoding failure. [tag] is the server `_tag` when present. */
    class Server(val status: Int, val tag: String?, message: String) : OpenCodeError(message)
}

enum class ThemeMode { System, Light, Dark }

/** Defaults for everything a user can change, keeping what is not a preference. */
fun AppSettings.reset(): AppSettings = AppSettings(notificationsIntroShown = notificationsIntroShown)

/** Non-sensitive preferences kept on the device. */
data class AppSettings(
    val theme: ThemeMode = ThemeMode.System,
    /** Other apps can share text, links and images to this app (Android share menu). */
    val showInShareMenu: Boolean = true,
    /** With [showInShareMenu]: what a share opens. */
    val shareOpens: ShareOpens = ShareOpens.NewSession,
    /** The app may notify about background work. Only works once the permission is granted. */
    val notifications: Boolean = true,
    /** The one-time explanation of notifications was answered. */
    val notificationsIntroShown: Boolean = false,
    /** How a newer release of the app is announced. */
    val updateNotice: UpdateNoticeStyle = UpdateNoticeStyle.Window,
    /** The "Tips & new features" button; off hides it for good. */
    val whatsNewButton: Boolean = true,
    /** How Settings opens: the classic list or the previews of each group. */
    val settingsStyle: SettingsStyle = SettingsStyle.List,
    /** Share of the height the preview takes above its options on narrow screens; 0 hides it, null for the default. */
    val settingsPreviewFraction: Float? = null,
    /** The previews in Settings outline the parts that can be tapped and mark them with a pencil. */
    val showEditMarks: Boolean = true,
    /** The app asks for the face, a fingerprint or the device passcode before showing anything. */
    val appLock: Boolean = false,
    /** With [appLock]: it asks again when the user comes back from another app or the home screen. */
    val appLockOnLeave: Boolean = true,
    /** With [appLockOnLeave]: minutes in other apps before it asks again; 0 asks every time. */
    val appLockAfterMinutes: Int = 0,
    /** With [appLock]: it asks again when the screen turned off while the app was open. */
    val appLockOnScreenOff: Boolean = true,
    /** With [appLockOnScreenOff]: minutes with the screen off before it asks again; 0 asks every time. */
    val appLockScreenOffMinutes: Int = 0,
    /** With [appLock]: Wi-Fi networks (by name) where it never asks. */
    val appLockTrustedWifi: List<String> = emptyList(),
)

/** The name of the Wi-Fi network the phone is connected to, for [AppSettings.appLockTrustedWifi]. */
fun interface WifiNetworks {
    /** Null when not on Wi-Fi, or when the system hides the name (location permission or location off). */
    suspend fun currentName(): String?
}

/** The minutes Settings offers for the app lock besides a custom value. */
val APP_LOCK_MINUTE_CHOICES = listOf(0, 1, 5, 15, 60)

/** The longest custom wait before the app lock asks again: one day. */
const val APP_LOCK_MAX_MINUTES = 24 * 60

/**
 * Whether the app content is hidden behind the lock screen (see [AppSettings.appLock]): it locks
 * at launch, when the user comes back from other apps ([AppSettings.appLockOnLeave]) or turns the
 * screen on again ([AppSettings.appLockOnScreenOff]), unless the phone is on a trusted network.
 */
interface AppLock {
    val locked: StateFlow<Boolean>

    /**
     * Counts the times the lock screen should open the system prompt by itself: at launch and at
     * each return that locks, once the trusted networks were checked; 0 until the first.
     */
    val promptRequests: StateFlow<Int>

    /** The user authenticated: the app shows until the next time it locks. */
    fun unlock()

    /**
     * A system authentication screen is about to cover the app (or has closed): leaving the
     * app for it neither counts as time away nor locks it again.
     */
    fun authenticating(active: Boolean)
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>
    suspend fun update(transform: (AppSettings) -> AppSettings)
}
