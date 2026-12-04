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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import code.xyrus.ytpluckerrebuild.core.domain.APP_LOCK_MINUTE_CHOICES
import code.xyrus.ytpluckerrebuild.core.domain.ShareOpens
import code.xyrus.ytpluckerrebuild.core.domain.ThemeMode
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcCard
import code.xyrus.ytpluckerrebuild.core.ui.components.OcDivider
import code.xyrus.ytpluckerrebuild.core.ui.components.OcIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcListRow
import code.xyrus.ytpluckerrebuild.core.ui.components.OcSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.OcSegment
import code.xyrus.ytpluckerrebuild.core.ui.components.OcSegmentedControl
import code.xyrus.ytpluckerrebuild.core.ui.components.OcSwitchRow
import code.xyrus.ytpluckerrebuild.core.ui.components.OcTopBar
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme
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
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_export_dump
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_immediately
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_cancel
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_confirm
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_confirm_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_confirm_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_import_dump
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_minutes
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission_grant
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission_granted
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notification_permission_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notifications
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_notifications_subtitle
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
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_terms
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_terms_subtitle
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme_dark
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme_light
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_theme_system
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_title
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

    Scaffold(
        modifier = modifier,
        containerColor = OcTheme.colors.bgBase,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            OcTopBar(
                title = stringResource(Res.string.settings_title),
                leading = {
                    OcIconButton(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        stringResource(Res.string.settings_back),
                        onBack,
                        modifier = Modifier.testTag("settings_back"),
                    )
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = OcSpacing.xxl),
        ) {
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

    if (state.pendingImportJson != null) {
        AlertDialog(
            onDismissRequest = { onEvent(SettingsEvent.DismissImport) },
            title = { Text(stringResource(Res.string.settings_import_confirm_title)) },
            text = { Text(stringResource(Res.string.settings_import_confirm_body)) },
            confirmButton = {
                TextButton(onClick = { onEvent(SettingsEvent.ConfirmImport) }) {
                    Text(stringResource(Res.string.settings_import_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(SettingsEvent.DismissImport) }) {
                    Text(stringResource(Res.string.settings_import_cancel))
                }
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm)) {
        OcSectionHeader(title)
        OcCard(modifier = Modifier.fillMaxWidth().padding(top = OcSpacing.xs)) { content() }
    }
}

@Composable
private fun AppearanceSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    Section(stringResource(Res.string.settings_appearance)) {
        Text(
            stringResource(Res.string.settings_theme),
            style = MaterialTheme.typography.bodyMedium,
            color = OcTheme.colors.textBase,
            modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
        )
        OcSegmentedControl(
            segments = listOf(
                OcSegment(ThemeMode.System, stringResource(Res.string.settings_theme_system), "theme_system"),
                OcSegment(ThemeMode.Light, stringResource(Res.string.settings_theme_light), "theme_light"),
                OcSegment(ThemeMode.Dark, stringResource(Res.string.settings_theme_dark), "theme_dark"),
            ),
            selected = state.settings.theme,
            onSelect = { onEvent(SettingsEvent.SetTheme(it)) },
            modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
        )
    }
}

@Composable
private fun SharingSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    Section(stringResource(Res.string.settings_sharing)) {
        OcSwitchRow(
            title = stringResource(Res.string.settings_share_menu),
            subtitle = stringResource(Res.string.settings_share_menu_subtitle),
            checked = state.settings.showInShareMenu,
            onCheckedChange = { onEvent(SettingsEvent.SetShareMenu(it)) },
        )
        if (state.settings.showInShareMenu) {
            OcDivider()
            Text(
                stringResource(Res.string.settings_share_opens),
                style = MaterialTheme.typography.bodyMedium,
                color = OcTheme.colors.textBase,
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
            )
            OcSegmentedControl(
                segments = listOf(
                    OcSegment(ShareOpens.NewSession, stringResource(Res.string.settings_share_opens_new), "share_opens_new"),
                    OcSegment(ShareOpens.ChooseChat, stringResource(Res.string.settings_share_opens_choose), "share_opens_choose"),
                ),
                selected = state.settings.shareOpens,
                onSelect = { onEvent(SettingsEvent.SetShareOpens(it)) },
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
            )
        }
    }
}

@Composable
private fun NotificationsSection(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    permission: NotificationPermissionState,
) {
    Section(stringResource(Res.string.settings_notifications)) {
        OcSwitchRow(
            title = stringResource(Res.string.settings_notifications),
            subtitle = stringResource(Res.string.settings_notifications_subtitle),
            checked = state.settings.notifications,
            onCheckedChange = { onEvent(SettingsEvent.SetNotifications(it)) },
        )
        OcDivider()
        OcListRow(
            title = stringResource(Res.string.settings_notification_permission),
            subtitle = if (permission.granted) {
                stringResource(Res.string.settings_notification_permission_granted)
            } else {
                stringResource(Res.string.settings_notification_permission_subtitle)
            },
            trailing = if (permission.granted) {
                null
            } else {
                {
                    OcButton(
                        text = stringResource(Res.string.settings_notification_permission_grant),
                        onClick = permission.request,
                        compact = true,
                    )
                }
            },
        )
    }
}

@Composable
private fun SecuritySection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    Section(stringResource(Res.string.settings_security)) {
        OcSwitchRow(
            title = stringResource(Res.string.settings_app_lock),
            subtitle = stringResource(Res.string.settings_app_lock_subtitle),
            checked = state.settings.appLock,
            onCheckedChange = { onEvent(SettingsEvent.SetAppLock(it)) },
        )
        if (state.settings.appLock) {
            OcDivider()
            OcSwitchRow(
                title = stringResource(Res.string.settings_app_lock_on_leave),
                checked = state.settings.appLockOnLeave,
                onCheckedChange = { onEvent(SettingsEvent.SetAppLockOnLeave(it)) },
            )
            MinutesRow(
                title = stringResource(Res.string.settings_app_lock_after),
                minutes = state.settings.appLockAfterMinutes,
                onSelect = { onEvent(SettingsEvent.SetAppLockAfterMinutes(it)) },
            )
            OcDivider()
            OcSwitchRow(
                title = stringResource(Res.string.settings_app_lock_on_screen_off),
                checked = state.settings.appLockOnScreenOff,
                onCheckedChange = { onEvent(SettingsEvent.SetAppLockOnScreenOff(it)) },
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
    Column(Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textBase)
        OcSegmentedControl(
            segments = APP_LOCK_MINUTE_CHOICES.map { choice ->
                val label = if (choice == 0) {
                    stringResource(Res.string.settings_immediately)
                } else {
                    stringResource(Res.string.settings_minutes, choice)
                }
                OcSegment(choice, label, "minutes_$choice")
            },
            selected = minutes,
            onSelect = onSelect,
            modifier = Modifier.padding(top = OcSpacing.xs),
        )
    }
}

@Composable
private fun UpdatesSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    Section(stringResource(Res.string.settings_updates)) {
        OcListRow(
            title = stringResource(Res.string.settings_updates_current),
            subtitle = state.appInfo.versionName,
        )
        OcDivider()
        OcListRow(
            title = stringResource(Res.string.settings_check_updates),
            subtitle = updateStatusText(state.updateCheck),
            trailing = {
                OcButton(
                    text = stringResource(Res.string.settings_check_updates),
                    onClick = { onEvent(SettingsEvent.CheckForUpdates) },
                    compact = true,
                    loading = state.updateCheck is UpdateCheckState.Checking,
                )
            },
        )
        if (state.updateCheck is UpdateCheckState.Available) {
            OcDivider()
            val notes = state.updateCheck.update.latest.notes
            if (notes.isNotBlank()) {
                Column(modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)) {
                    Text(
                        stringResource(Res.string.settings_release_notes),
                        style = MaterialTheme.typography.labelMedium,
                        color = OcTheme.colors.textMuted,
                    )
                    Text(
                        notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = OcTheme.colors.textBase,
                        modifier = Modifier.padding(top = OcSpacing.xs),
                    )
                }
                OcDivider()
            }
            OcListRow(
                title = stringResource(Res.string.settings_update_download),
                subtitle = downloadStatusText(state.downloadState),
                trailing = {
                    OcButton(
                        text = stringResource(Res.string.settings_update_download),
                        onClick = { onEvent(SettingsEvent.DownloadUpdate) },
                        compact = true,
                        loading = state.downloadState is UpdateDownloadState.Starting,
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
    Section(stringResource(Res.string.settings_backup)) {
        OcListRow(
            title = stringResource(Res.string.settings_backup),
            subtitle = stringResource(Res.string.settings_backup_subtitle),
        )
        OcDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            OcButton(
                text = stringResource(Res.string.settings_export_dump),
                onClick = onExport,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            OcButton(
                text = stringResource(Res.string.settings_import_dump),
                onClick = onImport,
                compact = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BetaSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val flags = state.betaFlags
    val showBrowser = flags.browserForceEnabled || flags.browserOptInAllowed
    val showAnime = flags.animeOptInAllowed
    val showBookmarks = true
    if (!showBrowser && !showAnime && !showBookmarks) return

    Section(stringResource(Res.string.settings_beta)) {
        OcListRow(
            title = stringResource(Res.string.settings_beta),
            subtitle = stringResource(Res.string.settings_beta_subtitle),
        )
        if (showBrowser) {
            OcDivider()
            val adminForced = !flags.browserOptInAllowed
            OcSwitchRow(
                title = stringResource(Res.string.settings_browser_beta),
                subtitle = if (adminForced) {
                    stringResource(Res.string.settings_browser_beta_forced)
                } else {
                    stringResource(Res.string.settings_browser_beta_desc)
                },
                checked = flags.browserOptIn || adminForced,
                onCheckedChange = { onEvent(SettingsEvent.SetBrowserOptIn(it)) },
                enabled = !adminForced,
            )
        }
        if (showAnime) {
            OcDivider()
            OcSwitchRow(
                title = stringResource(Res.string.settings_anime_beta),
                subtitle = stringResource(Res.string.settings_anime_beta_desc),
                checked = flags.animeOptIn,
                onCheckedChange = { onEvent(SettingsEvent.SetAnimeOptIn(it)) },
            )
        }
        if (showBookmarks) {
            OcDivider()
            OcSwitchRow(
                title = stringResource(Res.string.settings_bookmarks_beta),
                subtitle = stringResource(Res.string.settings_bookmarks_beta_desc),
                checked = flags.bookmarksOptIn,
                onCheckedChange = { onEvent(SettingsEvent.SetBookmarksOptIn(it)) },
            )
        }
    }
}

@Composable
private fun AboutSection(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    Section(stringResource(Res.string.settings_about)) {
        OcListRow(
            title = stringResource(Res.string.settings_version),
            subtitle = state.appInfo.versionName,
        )
        OcDivider()
        OcListRow(
            title = stringResource(Res.string.settings_terms),
            subtitle = stringResource(Res.string.settings_terms_subtitle),
            onClick = { onEvent(SettingsEvent.ShowTerms) },
        )
        OcDivider()
        OcListRow(
            title = stringResource(Res.string.settings_walkthrough),
            subtitle = stringResource(Res.string.settings_walkthrough_subtitle),
            onClick = { onEvent(SettingsEvent.ShowWalkthrough) },
        )
        OcDivider()
        OcListRow(
            title = stringResource(Res.string.settings_reset),
            subtitle = stringResource(Res.string.settings_reset_subtitle),
            onClick = { onEvent(SettingsEvent.ResetAll) },
            titleColor = OcTheme.colors.danger.fg,
        )
    }
}
