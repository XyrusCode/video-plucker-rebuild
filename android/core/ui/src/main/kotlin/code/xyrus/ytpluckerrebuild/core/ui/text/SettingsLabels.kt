package code.xyrus.ytpluckerrebuild.core.ui.text

import androidx.compose.runtime.Composable
import code.xyrus.ytpluckerrebuild.core.domain.SettingsArea
import code.xyrus.ytpluckerrebuild.core.domain.SettingsPart
import code.xyrus.ytpluckerrebuild.core.ui.resources.Res
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_area_about
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_area_appearance
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_area_notifications
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_area_security
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_area_sharing
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_area_updates
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_part_lock_screen
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_part_notifications
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_part_share
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_part_theme
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_part_update
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The name of a group of settings, as Settings lists it. */
@Composable
fun SettingsArea.label(): String = stringResource(labelRes)

/** The resource of [label]. */
private val SettingsArea.labelRes: StringResource
    get() = when (this) {
        SettingsArea.Appearance -> Res.string.oc_area_appearance
        SettingsArea.Sharing -> Res.string.oc_area_sharing
        SettingsArea.Notifications -> Res.string.oc_area_notifications
        SettingsArea.Security -> Res.string.oc_area_security
        SettingsArea.Updates -> Res.string.oc_area_updates
        SettingsArea.About -> Res.string.oc_area_about
    }

/** The name of a part of a settings preview, as its preview and its options call it. */
@Composable
fun SettingsPart.label(): String = stringResource(
    when (this) {
        SettingsPart.Theme -> Res.string.oc_part_theme
        SettingsPart.ShareTarget -> Res.string.oc_part_share
        SettingsPart.NotificationShade -> Res.string.oc_part_notifications
        SettingsPart.LockScreen -> Res.string.oc_part_lock_screen
        SettingsPart.UpdateNotice -> Res.string.oc_part_update
    },
)
