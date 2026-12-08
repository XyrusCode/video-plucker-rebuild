package code.xyrus.ytpluckerrebuild.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.domain.APP_LOCK_MINUTE_CHOICES
import code.xyrus.ytpluckerrebuild.core.domain.ShareOpens
import code.xyrus.ytpluckerrebuild.core.domain.ThemeMode
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonSize
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCaption
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpConfirmDialog
import code.xyrus.ytpluckerrebuild.core.ui.components.VpContentWidth
import code.xyrus.ytpluckerrebuild.core.ui.components.VpDivider
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpLeadingMark
import code.xyrus.ytpluckerrebuild.core.ui.components.VpListRow
import code.xyrus.ytpluckerrebuild.core.ui.components.VpProgressBar
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSegment
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSegmentedControl
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSheet
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSheetHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSwitchRow
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.text.formatBytes
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import code.xyrus.ytpluckerrebuild.feature.settings.resources.Res
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_about
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_anime_beta
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_anime_beta_desc
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_app_lock
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_app_lock_after
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_app_lock_on_leave
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_app_lock_on_screen_off
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_app_lock_screen_off_after
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_app_lock_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_appearance
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_auto_resume
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_auto_resume_desc
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_back
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_backup
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_backup_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_beta
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_beta_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_bookmarks_beta
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_bookmarks_beta_desc
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_browser_beta
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_browser_beta_desc
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_browser_beta_forced
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_check_failed
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_check_updates
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_checking
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_default_quality
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_downloads
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_export_dump
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_immediately
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_cancel
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_confirm
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_confirm_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_confirm_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_dump
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_max_concurrent
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_max_concurrent_desc
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_minutes
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission_grant
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission_granted
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notifications
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notifications_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_quality_pick
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_release_notes
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_reset
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_reset_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_security
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_share_menu
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_share_menu_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_share_opens
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_share_opens_choose
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_share_opens_new
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_sharing
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_storage
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_storage_free
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_storage_library
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_terms
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_terms_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme_dark
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme_light
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme_system
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_tiktok_fallback
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_tiktok_fallback_desc
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_unlimited
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_up_to_date
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_update_available
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_update_download
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_update_download_failed
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_update_download_started
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_update_downloading
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_updates
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_updates_current
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_version
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_walkthrough
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_walkthrough_subtitle
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsScreen(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    onBack: () -> Unit,
    notificationPermission: NotificationPermissionState,
    snackbarHostState: SnackbarHostState,
    onExport: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
    downloadPreferences: DownloadPreferencesUi? = null,
    onSetDefaultQuality: (String) -> Unit = {},
    onSetMaxConcurrentDownloads: (Int) -> Unit = {},
    onSetAutoResume: (Boolean) -> Unit = {},
    onSetTiktokFallback: (Boolean) -> Unit = {},
    storageUsedBytes: Long = -1,
    storageFreeBytes: Long = -1,
) {
    if (state.showTerms) {
        TermsScreen(
            onAccept = { onEvent(SettingsEvent.HideTerms) },
            reviewMode = true,
        )
        return
    }
    if (state.showWalkthrough) {
        WalkthroughScreen(
            onFinish = { onEvent(SettingsEvent.HideWalkthrough) },
            reviewMode = true,
        )
        return
    }

    var showQualitySheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = VpTheme.colors.canvas,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            VpTopBar(
                title = stringResource(Res.string.settings_title),
                leading = {
                    VpIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(Res.string.settings_back),
                        onClick = onBack,
                        tint = VpTheme.colors.iconMuted,
                        testTag = "settings_back",
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(top = VpSpacing.xs, bottom = VpSpacing.xxxl),
        ) {
            if (downloadPreferences != null) {
                item {
                    DownloadsSection(
                        preferences = downloadPreferences,
                        storageUsedBytes = storageUsedBytes,
                        storageFreeBytes = storageFreeBytes,
                        onPickQuality = { showQualitySheet = true },
                        onSetMaxConcurrentDownloads = onSetMaxConcurrentDownloads,
                        onSetAutoResume = onSetAutoResume,
                        onSetTiktokFallback = onSetTiktokFallback,
                    )
                }
            }
            item { AppearanceSection(state, onEvent) }
            item { SharingSection(state, onEvent) }
            item { NotificationsSection(state, onEvent, notificationPermission) }
            item { SecuritySection(state, onEvent) }
            item { UpdatesSection(state, onEvent) }
            item { BackupSection(state, onExport, onImport) }
            item { BetaSection(state, onEvent) }
            item { AboutSection(state, onEvent) }
        }
    }

    if (showQualitySheet && downloadPreferences != null) {
        VpSheet(onDismiss = { showQualitySheet = false }, testTag = "quality_sheet") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = VpSpacing.gutter)
                    .padding(bottom = VpSpacing.xxl),
            ) {
                VpSheetHeader(
                    title = stringResource(Res.string.settings_quality_pick),
                    onClose = { showQualitySheet = false },
                )
                Quality.entries.forEachIndexed { index, quality ->
                    if (index > 0) VpDivider()
                    VpListRow(
                        title = quality.label,
                        onClick = {
                            onSetDefaultQuality(quality.id)
                            showQualitySheet = false
                        },
                        trailing = {
                            if (quality.id == downloadPreferences.defaultQualityId) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = VpTheme.colors.accent)
                            }
                        },
                        testTag = "quality_${quality.id}",
                    )
                }
            }
        }
    }

    if (state.pendingImportJson != null) {
        VpConfirmDialog(
            title = stringResource(Res.string.settings_import_confirm_title),
            text = stringResource(Res.string.settings_import_confirm_body),
            confirmLabel = stringResource(Res.string.settings_import_confirm),
            dismissLabel = stringResource(Res.string.settings_import_cancel),
            onConfirm = { onEvent(SettingsEvent.ConfirmImport) },
            onDismiss = { onEvent(SettingsEvent.DismissImport) },
            testTagPrefix = "import",
        )
    }
}

/** Stitch-style section: uppercase eyebrow above an 18dp bordered card. */
@Composable
private fun Section(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    VpContentWidth(modifier = modifier.fillMaxWidth().padding(top = VpSpacing.md)) {
        Column(Modifier.fillMaxWidth()) {
            VpSectionHeader(title)
            VpCard(Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter)) { content() }
        }
    }
}

@Composable
private fun DownloadsSection(
    preferences: DownloadPreferencesUi,
    storageUsedBytes: Long,
    storageFreeBytes: Long,
    onPickQuality: () -> Unit,
    onSetMaxConcurrentDownloads: (Int) -> Unit,
    onSetAutoResume: (Boolean) -> Unit,
    onSetTiktokFallback: (Boolean) -> Unit,
) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_downloads)) {
        if (storageUsedBytes >= 0 && storageFreeBytes >= 0) {
            StorageMeter(used = storageUsedBytes, free = storageFreeBytes)
            VpDivider()
        }
        VpListRow(
            title = stringResource(Res.string.settings_default_quality),
            subtitle = Quality.fromId(preferences.defaultQualityId).label,
            onClick = onPickQuality,
            leading = { VpLeadingMark(color = c.accent, icon = Icons.Outlined.HighQuality) },
            trailing = { Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.iconMuted) },
            testTag = "settings_default_quality",
        )
        VpDivider()
        Column(Modifier.fillMaxWidth().padding(horizontal = VpSpacing.lg, vertical = VpSpacing.md)) {
            Text(
                stringResource(Res.string.settings_max_concurrent),
                style = MaterialTheme.typography.bodyLarge,
                color = c.textPrimary,
            )
            Text(
                stringResource(Res.string.settings_max_concurrent_desc),
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
            VpSegmentedControl(
                segments = listOf(
                    VpSegment(1, "1", "concurrent_1"),
                    VpSegment(2, "2", "concurrent_2"),
                    VpSegment(3, "3", "concurrent_3"),
                    VpSegment(0, stringResource(Res.string.settings_unlimited), "concurrent_unlimited"),
                ),
                selected = preferences.maxConcurrentDownloads,
                onSelect = onSetMaxConcurrentDownloads,
                modifier = Modifier.padding(top = VpSpacing.md),
            )
        }
        VpDivider()
        VpSwitchRow(
            title = stringResource(Res.string.settings_auto_resume),
            subtitle = stringResource(Res.string.settings_auto_resume_desc),
            checked = preferences.autoResume,
            onCheckedChange = onSetAutoResume,
            leading = { VpLeadingMark(color = c.secondary, icon = Icons.Outlined.Autorenew) },
            testTag = "settings_auto_resume",
        )
        VpDivider()
        VpSwitchRow(
            title = stringResource(Res.string.settings_tiktok_fallback),
            subtitle = stringResource(Res.string.settings_tiktok_fallback_desc),
            checked = preferences.tiktokWebFallback,
            onCheckedChange = onSetTiktokFallback,
            leading = { VpLeadingMark(color = c.tertiary, icon = Icons.Outlined.MusicNote) },
            testTag = "settings_tiktok_fallback",
        )
    }
}

/** Teal library bar on a surface-container track, with the live figures underneath. */
@Composable
private fun StorageMeter(used: Long, free: Long) {
    val c = VpTheme.colors
    val total = (used + free).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(VpSpacing.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Storage, contentDescription = null, tint = c.secondary, modifier = Modifier.size(20.dp))
            Text(
                stringResource(Res.string.settings_storage),
                style = MaterialTheme.typography.bodyLarge,
                color = c.textPrimary,
                modifier = Modifier.padding(start = VpSpacing.sm).weight(1f),
            )
            Text(
                formatBytes(used),
                style = VpTheme.type.metricSmall,
                color = c.textPrimary,
            )
        }
        VpProgressBar(
            progress = used.toFloat() / total,
            color = c.secondary,
            trackColor = c.surfaceRaised,
            height = 6.dp,
            modifier = Modifier.padding(top = VpSpacing.sm, bottom = VpSpacing.sm),
        )
        Row {
            VpCaption(
                text = stringResource(Res.string.settings_storage_library, formatBytes(used)),
                modifier = Modifier.weight(1f),
                color = c.textSecondary,
            )
            VpCaption(
                text = stringResource(Res.string.settings_storage_free, formatBytes(free)),
                color = c.textSecondary,
            )
        }
    }
}

@Composable
private fun AppearanceSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_appearance)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = VpSpacing.lg, end = VpSpacing.lg, top = VpSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VpLeadingMark(color = c.tertiary, icon = Icons.Outlined.Palette)
            Text(
                stringResource(Res.string.settings_theme),
                style = MaterialTheme.typography.bodyLarge,
                color = c.textPrimary,
                modifier = Modifier.padding(start = VpSpacing.md).weight(1f),
            )
        }
        VpSegmentedControl(
            segments = listOf(
                VpSegment(ThemeMode.System, stringResource(Res.string.settings_theme_system), "theme_system"),
                VpSegment(ThemeMode.Light, stringResource(Res.string.settings_theme_light), "theme_light"),
                VpSegment(ThemeMode.Dark, stringResource(Res.string.settings_theme_dark), "theme_dark"),
            ),
            selected = state.settings.theme,
            onSelect = { onEvent(SettingsEvent.SetTheme(it)) },
            modifier = Modifier.padding(start = VpSpacing.lg, end = VpSpacing.lg, top = VpSpacing.md, bottom = VpSpacing.lg),
        )
    }
}

@Composable
private fun SharingSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_sharing)) {
        VpSwitchRow(
            title = stringResource(Res.string.settings_share_menu),
            subtitle = stringResource(Res.string.settings_share_menu_subtitle),
            checked = state.settings.showInShareMenu,
            onCheckedChange = { onEvent(SettingsEvent.SetShareMenu(it)) },
            leading = { VpLeadingMark(color = c.accent, icon = Icons.Outlined.Share) },
            testTag = "settings_share_menu",
        )
        if (state.settings.showInShareMenu) {
            VpDivider()
            Column(Modifier.fillMaxWidth().padding(horizontal = VpSpacing.lg, vertical = VpSpacing.md)) {
                Text(
                    stringResource(Res.string.settings_share_opens),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.textPrimary,
                )
                VpSegmentedControl(
                    segments = listOf(
                        VpSegment(ShareOpens.NewSession, stringResource(Res.string.settings_share_opens_new), "share_opens_new"),
                        VpSegment(ShareOpens.ChooseChat, stringResource(Res.string.settings_share_opens_choose), "share_opens_choose"),
                    ),
                    selected = state.settings.shareOpens,
                    onSelect = { onEvent(SettingsEvent.SetShareOpens(it)) },
                    modifier = Modifier.padding(top = VpSpacing.md),
                )
            }
        }
    }
}

@Composable
private fun NotificationsSection(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    permission: NotificationPermissionState,
) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_notifications)) {
        VpSwitchRow(
            title = stringResource(Res.string.settings_notifications),
            subtitle = stringResource(Res.string.settings_notifications_subtitle),
            checked = state.settings.notifications,
            onCheckedChange = { onEvent(SettingsEvent.SetNotifications(it)) },
            leading = { VpLeadingMark(color = c.accent, icon = Icons.Outlined.Notifications) },
            testTag = "settings_notifications",
        )
        VpDivider()
        VpListRow(
            title = stringResource(Res.string.settings_notification_permission),
            subtitle = if (permission.granted) {
                stringResource(Res.string.settings_notification_permission_granted)
            } else {
                stringResource(Res.string.settings_notification_permission_subtitle)
            },
            leading = {
                VpLeadingMark(
                    color = if (permission.granted) c.secondary else c.tertiary,
                    icon = Icons.Outlined.CheckCircle,
                )
            },
            trailing = {
                if (!permission.granted) {
                    VpButton(
                        text = stringResource(Res.string.settings_notification_permission_grant),
                        onClick = permission.request,
                        size = VpButtonSize.Compact,
                        testTag = "settings_notification_permission_grant",
                    )
                }
            },
        )
    }
}

@Composable
private fun SecuritySection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_security)) {
        VpSwitchRow(
            title = stringResource(Res.string.settings_app_lock),
            subtitle = stringResource(Res.string.settings_app_lock_subtitle),
            checked = state.settings.appLock,
            onCheckedChange = { onEvent(SettingsEvent.SetAppLock(it)) },
            leading = { VpLeadingMark(color = c.secondary, icon = Icons.Outlined.Lock) },
            testTag = "settings_app_lock",
        )
        if (state.settings.appLock) {
            VpDivider()
            VpSwitchRow(
                title = stringResource(Res.string.settings_app_lock_on_leave),
                checked = state.settings.appLockOnLeave,
                onCheckedChange = { onEvent(SettingsEvent.SetAppLockOnLeave(it)) },
                testTag = "settings_app_lock_on_leave",
            )
            MinutesRow(
                title = stringResource(Res.string.settings_app_lock_after),
                minutes = state.settings.appLockAfterMinutes,
                onSelect = { onEvent(SettingsEvent.SetAppLockAfterMinutes(it)) },
            )
            VpDivider()
            VpSwitchRow(
                title = stringResource(Res.string.settings_app_lock_on_screen_off),
                checked = state.settings.appLockOnScreenOff,
                onCheckedChange = { onEvent(SettingsEvent.SetAppLockOnScreenOff(it)) },
                testTag = "settings_app_lock_on_screen_off",
            )
            MinutesRow(
                title = stringResource(Res.string.settings_app_lock_screen_off_after),
                minutes = state.settings.appLockScreenOffMinutes,
                onSelect = { onEvent(SettingsEvent.SetAppLockScreenOffMinutes(it)) },
            )
        }
    }
}

@Composable
private fun MinutesRow(title: String, minutes: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = VpSpacing.lg, vertical = VpSpacing.md)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = VpTheme.colors.textPrimary)
        VpSegmentedControl(
            segments = APP_LOCK_MINUTE_CHOICES.map { choice ->
                val label = if (choice == 0) {
                    stringResource(Res.string.settings_immediately)
                } else {
                    stringResource(Res.string.settings_minutes, choice)
                }
                VpSegment(choice, label, "minutes_$choice")
            },
            selected = minutes,
            onSelect = onSelect,
            modifier = Modifier.padding(top = VpSpacing.sm),
        )
    }
}

@Composable
private fun UpdatesSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_updates)) {
        VpListRow(
            title = stringResource(Res.string.settings_updates_current),
            subtitle = state.appInfo.versionName,
            leading = { VpLeadingMark(color = c.accent, icon = Icons.Outlined.Update) },
        )
        VpDivider()
        VpListRow(
            title = stringResource(Res.string.settings_check_updates),
            subtitle = updateStatusText(state.updateCheck),
            leading = { VpLeadingMark(color = c.secondary, icon = Icons.Outlined.Update) },
            trailing = {
                VpButton(
                    text = stringResource(Res.string.settings_check_updates),
                    onClick = { onEvent(SettingsEvent.CheckForUpdates) },
                    size = VpButtonSize.Compact,
                    loading = state.updateCheck is UpdateCheckState.Checking,
                    testTag = "settings_check_updates",
                )
            },
        )
        if (state.updateCheck is UpdateCheckState.Available) {
            VpDivider()
            val notes = state.updateCheck.update.latest.notes
            if (notes.isNotBlank()) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.lg, vertical = VpSpacing.md)) {
                    Text(
                        stringResource(Res.string.settings_release_notes),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary,
                    )
                    Text(
                        notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textPrimary,
                        modifier = Modifier.padding(top = VpSpacing.xs),
                    )
                }
                VpDivider()
            }
            VpListRow(
                title = stringResource(Res.string.settings_update_download),
                subtitle = downloadStatusText(state.downloadState),
                leading = { VpLeadingMark(color = c.tertiary, icon = Icons.Outlined.Download) },
                trailing = {
                    VpButton(
                        text = stringResource(Res.string.settings_update_download),
                        onClick = { onEvent(SettingsEvent.DownloadUpdate) },
                        size = VpButtonSize.Compact,
                        loading = state.downloadState is UpdateDownloadState.Starting,
                        testTag = "settings_update_download",
                    )
                },
            )
        }
    }
}

@Composable
private fun updateStatusText(check: UpdateCheckState): String? = when (check) {
    UpdateCheckState.Idle -> null
    UpdateCheckState.Checking -> stringResource(Res.string.settings_checking)
    is UpdateCheckState.UpToDate -> stringResource(Res.string.settings_up_to_date, check.version)
    is UpdateCheckState.Available -> stringResource(Res.string.settings_update_available, check.update.latest.version)
    UpdateCheckState.Failed -> stringResource(Res.string.settings_check_failed)
}

@Composable
private fun downloadStatusText(state: UpdateDownloadState): String? = when (state) {
    UpdateDownloadState.Idle -> null
    UpdateDownloadState.Starting -> stringResource(Res.string.settings_update_downloading)
    is UpdateDownloadState.Started -> stringResource(Res.string.settings_update_download_started, state.fileName)
    is UpdateDownloadState.Failed -> state.message ?: stringResource(Res.string.settings_update_download_failed)
}

@Composable
private fun BackupSection(state: SettingsState, onExport: () -> Unit, onImport: () -> Unit) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_backup)) {
        VpListRow(
            title = stringResource(Res.string.settings_backup),
            subtitle = stringResource(Res.string.settings_backup_subtitle),
            leading = { VpLeadingMark(color = c.secondary, icon = Icons.Outlined.Backup) },
            subtitleMaxLines = 3,
        )
        VpDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.lg, vertical = VpSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
        ) {
            VpButton(
                text = stringResource(Res.string.settings_export_dump),
                onClick = onExport,
                size = VpButtonSize.Compact,
                modifier = Modifier.weight(1f),
                testTag = "settings_export_dump",
            )
            VpButton(
                text = stringResource(Res.string.settings_import_dump),
                onClick = onImport,
                size = VpButtonSize.Compact,
                modifier = Modifier.weight(1f),
                variant = VpButtonVariant.Secondary,
                testTag = "settings_import_dump",
            )
        }
    }
}

@Composable
private fun BetaSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val c = VpTheme.colors
    val flags = state.betaFlags
    val showBrowser = flags.browserForceEnabled || flags.browserOptInAllowed
    val showAnime = flags.animeOptInAllowed
    if (!showBrowser && !showAnime) return

    Section(stringResource(Res.string.settings_beta)) {
        VpListRow(
            title = stringResource(Res.string.settings_beta),
            subtitle = stringResource(Res.string.settings_beta_subtitle),
            leading = { VpLeadingMark(color = c.tertiary, icon = Icons.Outlined.Science) },
        )
        if (showBrowser) {
            VpDivider()
            val adminForced = !flags.browserOptInAllowed
            VpSwitchRow(
                title = stringResource(Res.string.settings_browser_beta),
                subtitle = if (adminForced) {
                    stringResource(Res.string.settings_browser_beta_forced)
                } else {
                    stringResource(Res.string.settings_browser_beta_desc)
                },
                checked = flags.browserOptIn || adminForced,
                onCheckedChange = { onEvent(SettingsEvent.SetBrowserOptIn(it)) },
                enabled = !adminForced,
                testTag = "settings_browser_beta",
            )
        }
        if (showAnime) {
            VpDivider()
            VpSwitchRow(
                title = stringResource(Res.string.settings_anime_beta),
                subtitle = stringResource(Res.string.settings_anime_beta_desc),
                checked = flags.animeOptIn,
                onCheckedChange = { onEvent(SettingsEvent.SetAnimeOptIn(it)) },
                testTag = "settings_anime_beta",
            )
        }
        VpDivider()
        VpSwitchRow(
            title = stringResource(Res.string.settings_bookmarks_beta),
            subtitle = stringResource(Res.string.settings_bookmarks_beta_desc),
            checked = flags.bookmarksOptIn,
            onCheckedChange = { onEvent(SettingsEvent.SetBookmarksOptIn(it)) },
            testTag = "settings_bookmarks_beta",
        )
    }
}

@Composable
private fun AboutSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val c = VpTheme.colors
    Section(stringResource(Res.string.settings_about)) {
        VpListRow(
            title = stringResource(Res.string.settings_version),
            subtitle = state.appInfo.versionName,
            leading = { VpLeadingMark(color = c.accent, icon = Icons.Outlined.Info) },
        )
        VpDivider()
        VpListRow(
            title = stringResource(Res.string.settings_terms),
            subtitle = stringResource(Res.string.settings_terms_subtitle),
            onClick = { onEvent(SettingsEvent.ShowTerms) },
            leading = { VpLeadingMark(color = c.info.fg, icon = Icons.Outlined.Info) },
            trailing = { Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.iconMuted) },
            testTag = "settings_terms",
        )
        VpDivider()
        VpListRow(
            title = stringResource(Res.string.settings_walkthrough),
            subtitle = stringResource(Res.string.settings_walkthrough_subtitle),
            onClick = { onEvent(SettingsEvent.ShowWalkthrough) },
            leading = { VpLeadingMark(color = c.tertiary, icon = Icons.Outlined.PlayArrow) },
            trailing = { Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.iconMuted) },
            testTag = "settings_walkthrough",
        )
        VpDivider()
        VpListRow(
            title = stringResource(Res.string.settings_reset),
            subtitle = stringResource(Res.string.settings_reset_subtitle),
            onClick = { onEvent(SettingsEvent.ResetAll) },
            titleColor = c.danger.fg,
            leading = { VpLeadingMark(color = c.danger.fg, icon = Icons.Outlined.Delete) },
            testTag = "settings_reset",
        )
    }
}

@Preview
@Composable
private fun SettingsScreenPreview() {
    VpTheme(darkTheme = true) {
        SettingsScreen(
            state = SettingsState(appInfo = AppInfo(versionName = "5.1.3", versionCode = 1)),
            onEvent = {},
            onBack = {},
            notificationPermission = NotificationPermissionState(granted = false, request = {}),
            snackbarHostState = remember { SnackbarHostState() },
            onExport = {},
            onImport = {},
            downloadPreferences = DownloadPreferencesUi(),
            storageUsedBytes = 14_200_000_000L,
            storageFreeBytes = 26_100_000_000L,
        )
    }
}
