package code.xyrus.ytpluckerrebuild.core.domain

/** How Settings opens: the classic list, or the groups of settings with their live previews. */
enum class SettingsStyle { List, Preview }

/**
 * A category of Settings, in the order Settings lists them.
 */
enum class SettingsArea {
    Appearance,

    /** Sharing from other apps to this app (Android only). */
    Sharing,
    Notifications,

    /** The app lock: Face ID, a fingerprint or the device passcode before showing the app. */
    Security,
    Updates,

    /** Versions and resetting every setting; no options of its own. */
    About,
}

/**
 * A part of an [area]'s preview that can be tapped: the preview reports which one, and Settings
 * offers the options of that part.
 */
enum class SettingsPart(val area: SettingsArea) {
    /** The colors of the whole app. */
    Theme(SettingsArea.Appearance),

    /** This app in the share menu of other apps, and what sharing opens. */
    ShareTarget(SettingsArea.Sharing),

    /** Notifications as a whole. */
    NotificationShade(SettingsArea.Notifications),

    /** The lock screen the app shows until the user authenticates. */
    LockScreen(SettingsArea.Security),
    UpdateNotice(SettingsArea.Updates),
    ;

    companion object {
        fun of(area: SettingsArea): List<SettingsPart> = entries.filter { it.area == area }
    }
}
