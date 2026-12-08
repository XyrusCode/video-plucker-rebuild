package code.xyrus.ytpluckerrebuild.feature.pluck

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.data.service.formatSpeed
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import code.xyrus.ytpluckerrebuild.core.domain.model.VideoMeta
import code.xyrus.ytpluckerrebuild.core.ui.components.VpBadge
import code.xyrus.ytpluckerrebuild.core.ui.components.VpBrandLockup
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonSize
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpConfirmDialog
import code.xyrus.ytpluckerrebuild.core.ui.components.VpEmptyState
import code.xyrus.ytpluckerrebuild.core.ui.components.VpFilter
import code.xyrus.ytpluckerrebuild.core.ui.components.VpFilterChip
import code.xyrus.ytpluckerrebuild.core.ui.components.VpFilterRow
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpPillTone
import code.xyrus.ytpluckerrebuild.core.ui.components.VpProgressBar
import code.xyrus.ytpluckerrebuild.core.ui.components.VpProgressRing
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSegment
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSegmentedControl
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSheet
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSheetHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSpeedGraph
import code.xyrus.ytpluckerrebuild.core.ui.components.VpStatusDot
import code.xyrus.ytpluckerrebuild.core.ui.components.VpStatusPill
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTextField
import code.xyrus.ytpluckerrebuild.core.ui.components.VpThumbnail
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.components.isActiveTransfer
import code.xyrus.ytpluckerrebuild.core.ui.components.vpIcon
import code.xyrus.ytpluckerrebuild.core.ui.components.vpStateColors
import code.xyrus.ytpluckerrebuild.core.ui.text.formatClock
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

@Composable
fun PluckScreen(
    state: PluckState,
    onEvent: (PluckEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    onOpenBookmarks: () -> Unit,
    onOpenCookies: () -> Unit,
    onOpenAnime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    val jobs = state.jobs
    val queued = state.queued
    val active = remember(jobs) { jobs.count { it.status.isActiveTransfer() } }
    val totalSpeed = remember(jobs) { jobs.sumOf { it.speedBytesPerSec.toDouble() }.toFloat() }
    val queuedCount = queued.size + jobs.count { it.status == JobStatus.QUEUED }
    val doneCount = jobs.count { it.status == JobStatus.COMPLETED }

    Box(modifier.fillMaxSize().background(c.canvas)) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                HubTopBar(
                    active = active,
                    queued = queuedCount,
                    speed = totalSpeed,
                    onOpenBookmarks = onOpenBookmarks,
                    onOpenCookies = onOpenCookies,
                    onOpenAnime = onOpenAnime,
                )
                AddDownloadCard(state = state, onEvent = onEvent)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("pluck_list"),
                    contentPadding = PaddingValues(top = VpSpacing.sm, bottom = VpSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                ) {
                    if (state.batchItems.isNotEmpty()) {
                        item(key = "batch-header") {
                            VpSectionHeader(
                                title = stringResource(R.string.pluck_batch_title),
                                action = {
                                    if (state.batchReady > 0) {
                                        VpStatusPill(
                                            text = state.batchReady.toString(),
                                            tone = VpPillTone.Primary,
                                        )
                                    }
                                },
                            )
                        }
                        items(state.batchItems, key = { "batch-${it.id}" }) { item ->
                            BatchItemRow(
                                item = item,
                                onPluck = { onEvent(PluckEvent.PluckBatchItem(item.id)) },
                                onRemove = { onEvent(PluckEvent.RemoveBatchItem(item.id)) },
                            )
                        }
                    }

                    if (jobs.isNotEmpty() || queued.isNotEmpty()) {
                        item(key = "summary") {
                            TransferSummary(
                                speed = totalSpeed,
                                active = active,
                                queued = queuedCount,
                                done = doneCount,
                            )
                        }
                        item(key = "filters") {
                            DownloadFilters(
                                state = state,
                                jobCount = jobs.size,
                                queuedCount = queued.size,
                                onSelect = { onEvent(PluckEvent.SelectFilter(it)) },
                            )
                        }
                    }

                    val visibleJobs = jobs.filter { state.filter.matches(it) }
                    items(visibleJobs, key = { it.jobId }) { job ->
                        JobRow(
                            job = job,
                            speedHistory = state.speedHistory[job.jobId].orEmpty(),
                            onOpen = { onEvent(PluckEvent.OpenJobDetail(job.jobId)) },
                            onPause = { onEvent(PluckEvent.PauseJob(job.jobId)) },
                            onResume = { onEvent(PluckEvent.ResumeJob(job.jobId)) },
                            onCancel = { onEvent(PluckEvent.CancelJob(job.jobId)) },
                            onDismiss = { onEvent(PluckEvent.DismissJob(job.jobId)) },
                            onQueueForLater = { onEvent(PluckEvent.QueueFailedJob(job)) },
                        )
                    }

                    if (state.filter == DownloadFilter.All || state.filter == DownloadFilter.Queued) {
                        if (queued.isNotEmpty()) {
                            item(key = "queue-header") {
                                VpSectionHeader(
                                    title = stringResource(R.string.pluck_queue_title),
                                    action = {
                                        VpStatusPill(
                                            text = pluralStringResource(R.plurals.pluck_queued_count, queued.size, queued.size),
                                            tone = VpPillTone.Tertiary,
                                        )
                                        VpButton(
                                            text = stringResource(R.string.pluck_queue_start_all),
                                            onClick = { onEvent(PluckEvent.StartAllQueued) },
                                            variant = VpButtonVariant.Ghost,
                                            size = VpButtonSize.Compact,
                                            testTag = "pluck_start_all",
                                        )
                                    },
                                )
                            }
                            items(queued, key = { it.itemId }) { item ->
                                QueuedRow(
                                    item = item,
                                    onStart = { onEvent(PluckEvent.StartQueued(item)) },
                                    onRemove = { onEvent(PluckEvent.RemoveQueued(item.itemId)) },
                                )
                            }
                        }
                    }

                    if (jobs.isEmpty() && queued.isEmpty()) {
                        item(key = "empty") {
                            VpEmptyState(
                                icon = Icons.Outlined.Download,
                                title = stringResource(R.string.pluck_empty_title),
                                message = stringResource(R.string.pluck_empty_body),
                            )
                        }
                    } else if (visibleJobs.isEmpty() && ((state.filter != DownloadFilter.All && state.filter != DownloadFilter.Queued) || queued.isEmpty())) {
                        item(key = "empty-filter") {
                            VpEmptyState(
                                icon = Icons.Outlined.Download,
                                title = stringResource(R.string.pluck_empty_filter_title, state.filter.label()),
                                action = {
                                    VpButton(
                                        text = stringResource(R.string.pluck_empty_filter_action),
                                        onClick = { onEvent(PluckEvent.SelectFilter(DownloadFilter.All)) },
                                        variant = VpButtonVariant.Secondary,
                                        size = VpButtonSize.Compact,
                                        testTag = "pluck_empty_show_all",
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        val detail = state.detailJobId?.let { id -> jobs.firstOrNull { it.jobId == id } }
        if (detail != null) {
            JobDetailSheet(
                job = detail,
                speedHistory = state.speedHistory[detail.jobId].orEmpty(),
                onDismiss = { onEvent(PluckEvent.DismissJobDetail) },
                onPause = { onEvent(PluckEvent.PauseJob(detail.jobId)) },
                onResume = { onEvent(PluckEvent.ResumeJob(detail.jobId)) },
                onCancel = { onEvent(PluckEvent.CancelJob(detail.jobId)) },
                onDismissJob = { onEvent(PluckEvent.DismissJob(detail.jobId)) },
                onQueueForLater = { onEvent(PluckEvent.QueueFailedJob(detail)) },
            )
        }

        state.duplicatePrompt?.let { prompt ->
            DuplicatePromptDialog(
                prompt = prompt,
                onSkip = { onEvent(PluckEvent.ConfirmDuplicate(skipDuplicates = true)) },
                onDownloadAll = { onEvent(PluckEvent.ConfirmDuplicate(skipDuplicates = false)) },
            )
        }
    }
}

@Composable
private fun HubTopBar(
    active: Int,
    queued: Int,
    speed: Float,
    onOpenBookmarks: () -> Unit,
    onOpenCookies: () -> Unit,
    onOpenAnime: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val subtitle = when {
        active > 0 -> listOfNotNull(
            pluralStringResource(R.plurals.pluck_active_count, active, active),
            formatSpeed(speed).takeIf { it != "\u2014" },
        ).joinToString(" · ")
        queued > 0 -> pluralStringResource(R.plurals.pluck_queued_count, queued, queued)
        else -> null
    }
    VpTopBar(
        title = stringResource(R.string.pluck_subtitle),
        subtitle = subtitle,
        leading = { VpBrandLockup(title = stringResource(R.string.pluck_title)) },
        actions = {
            Box {
                VpIconButton(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.pluck_more),
                    onClick = { menu = true },
                    tint = VpTheme.colors.iconMuted,
                    testTag = "pluck_more",
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.pluck_bookmarks)) },
                        leadingIcon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = null) },
                        modifier = Modifier.testTag("pluck_menu_bookmarks"),
                        onClick = {
                            menu = false
                            onOpenBookmarks()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.pluck_cookies)) },
                        leadingIcon = { Icon(Icons.Outlined.Cookie, contentDescription = null) },
                        modifier = Modifier.testTag("pluck_menu_cookies"),
                        onClick = {
                            menu = false
                            onOpenCookies()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.pluck_anime)) },
                        leadingIcon = { Icon(Icons.Outlined.Movie, contentDescription = null) },
                        modifier = Modifier.testTag("pluck_menu_anime"),
                        onClick = {
                            menu = false
                            onOpenAnime()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun TransferSummary(
    speed: Float,
    active: Int,
    queued: Int,
    done: Int,
) {
    val c = VpTheme.colors
    VpCard(modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(VpSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.pluck_summary_title),
                style = VpTheme.type.overline,
                color = c.textTertiary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                Column(modifier = Modifier.weight(1.8f)) {
                    Text(
                        text = stringResource(R.string.pluck_speed),
                        style = VpTheme.type.overline,
                        color = c.textTertiary,
                        maxLines = 1,
                    )
                    Text(
                        text = formatSpeed(speed).takeIf { it != "\u2014" } ?: stringResource(R.string.pluck_idle_speed),
                        style = VpTheme.type.metric,
                        color = if (active > 0) c.downloading.fg else c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SummaryStat(stringResource(R.string.pluck_active), active.toString(), Modifier.weight(1f))
                SummaryStat(stringResource(R.string.pluck_queued), queued.toString(), Modifier.weight(1f))
                SummaryStat(stringResource(R.string.pluck_done), done.toString(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, modifier: Modifier = Modifier) {
    val c = VpTheme.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            style = VpTheme.type.overline,
            color = c.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = VpTheme.type.metricSmall,
            color = c.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun DownloadFilters(
    state: PluckState,
    jobCount: Int,
    queuedCount: Int,
    onSelect: (DownloadFilter) -> Unit,
) {
    val jobs = state.jobs
    val counts = remember(jobs, queuedCount, jobCount) {
        mapOf(
            DownloadFilter.All to jobCount + queuedCount,
            DownloadFilter.Active to jobs.count { it.status.isActiveTransfer() },
            DownloadFilter.Queued to jobs.count { it.status == JobStatus.QUEUED } + queuedCount,
            DownloadFilter.Paused to jobs.count { it.status == JobStatus.PAUSED },
            DownloadFilter.Completed to jobs.count { it.status == JobStatus.COMPLETED },
            DownloadFilter.Failed to jobs.count { it.status == JobStatus.FAILED || it.status == JobStatus.CANCELLED },
        )
    }
    VpFilterRow(
        filters = DownloadFilter.entries.map { filter ->
            VpFilter(value = filter, label = filter.label(), count = counts[filter])
        },
        selected = state.filter,
        onSelect = onSelect,
        modifier = Modifier.padding(top = VpSpacing.sm),
    )
}

@Composable
private fun DownloadFilter.label(): String = when (this) {
    DownloadFilter.All -> stringResource(R.string.pluck_filter_all)
    DownloadFilter.Active -> stringResource(R.string.pluck_filter_active)
    DownloadFilter.Queued -> stringResource(R.string.pluck_filter_queued)
    DownloadFilter.Paused -> stringResource(R.string.pluck_filter_paused)
    DownloadFilter.Completed -> stringResource(R.string.pluck_filter_completed)
    DownloadFilter.Failed -> stringResource(R.string.pluck_filter_failed)
}

private fun DownloadFilter.matches(job: DownloadProgress): Boolean = when (this) {
    DownloadFilter.All -> true
    DownloadFilter.Active -> job.status == JobStatus.RUNNING || job.status == JobStatus.WAITING_FOR_NETWORK
    DownloadFilter.Queued -> job.status == JobStatus.QUEUED
    DownloadFilter.Paused -> job.status == JobStatus.PAUSED
    DownloadFilter.Completed -> job.status == JobStatus.COMPLETED
    DownloadFilter.Failed -> job.status == JobStatus.FAILED || job.status == JobStatus.CANCELLED
}

@Composable
private fun JobRow(
    job: DownloadProgress,
    speedHistory: List<Float>,
    onOpen: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onQueueForLater: () -> Unit,
) {
    val c = VpTheme.colors
    val status = job.status.vpStateColors()
    val showProgress = job.status == JobStatus.RUNNING ||
        job.status == JobStatus.PAUSED ||
        job.status == JobStatus.WAITING_FOR_NETWORK ||
        job.status == JobStatus.QUEUED
    var menu by remember { mutableStateOf(false) }
    val host = hostOf(job.url)
    val speed = formatSpeed(job.speedBytesPerSec)

    VpCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter).testTag("job_card_${job.jobId}"),
        onClick = onOpen,
        borderColor = if (job.status == JobStatus.RUNNING) status.border.copy(alpha = 0.5f) else c.border,
    ) {
        Column(
            modifier = Modifier.padding(VpSpacing.md),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                VpThumbnail(
                    size = 48.dp,
                    accent = status.fg,
                    icon = job.status.vpIcon(),
                )
                Spacer(Modifier.width(VpSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title.ifBlank { job.url.ifBlank { job.jobId } },
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(VpSpacing.xxs))
                    Text(
                        text = listOfNotNull(
                            host,
                            stringResource(R.string.pluck_job_percent, job.percent.toInt()),
                        ).joinToString(" · "),
                        style = VpTheme.type.monoSmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(VpSpacing.sm))
                VpBadge(
                    text = job.status.label(),
                    colors = status,
                    icon = job.status.vpIcon(),
                )
            }

            if (showProgress) {
                VpProgressBar(
                    progress = job.percent / 100f,
                    color = status.fg,
                    height = 6.dp,
                    testTag = "job_progress_${job.jobId}",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (speed != "\u2014") {
                            Text(speed, style = VpTheme.type.metricSmall, color = c.downloading.fg)
                        }
                        if (job.etaSeconds >= 0) {
                            Text(
                                stringResource(R.string.pluck_job_eta, formatClock(job.etaSeconds)),
                                style = VpTheme.type.metricSmall,
                                color = c.textSecondary,
                            )
                        }
                    }
                    JobActions(
                        job = job,
                        menu = menu,
                        onMenuChange = { menu = it },
                        onPause = onPause,
                        onResume = onResume,
                        onCancel = onCancel,
                        onDismiss = onDismiss,
                        onQueueForLater = onQueueForLater,
                        onOpen = onOpen,
                    )
                }
            } else {
                job.error?.takeIf { it.isNotBlank() }?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.danger.fg,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    JobActions(
                        job = job,
                        menu = menu,
                        onMenuChange = { menu = it },
                        onPause = onPause,
                        onResume = onResume,
                        onCancel = onCancel,
                        onDismiss = onDismiss,
                        onQueueForLater = onQueueForLater,
                        onOpen = onOpen,
                    )
                }
            }
        }
    }
}

@Composable
private fun JobActions(
    job: DownloadProgress,
    menu: Boolean,
    onMenuChange: (Boolean) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onQueueForLater: () -> Unit,
    onOpen: () -> Unit,
) {
    when (job.status) {
        JobStatus.RUNNING -> VpIconButton(
            icon = Icons.Outlined.Pause,
            contentDescription = stringResource(R.string.pluck_job_pause),
            onClick = onPause,
            tint = VpTheme.colors.icon,
            testTag = "job_pause_${job.jobId}",
        )
        JobStatus.PAUSED, JobStatus.WAITING_FOR_NETWORK -> VpIconButton(
            icon = Icons.Outlined.PlayArrow,
            contentDescription = stringResource(R.string.pluck_job_resume),
            onClick = onResume,
            tint = VpTheme.colors.icon,
            testTag = "job_resume_${job.jobId}",
        )
        else -> Unit
    }
    Box {
        VpIconButton(
            icon = Icons.Outlined.MoreVert,
            contentDescription = stringResource(R.string.pluck_job_more),
            onClick = { onMenuChange(true) },
            tint = VpTheme.colors.iconMuted,
            testTag = "job_more_${job.jobId}",
        )
        DropdownMenu(expanded = menu, onDismissRequest = { onMenuChange(false) }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pluck_job_detail)) },
                onClick = {
                    onMenuChange(false)
                    onOpen()
                },
            )
            if (job.status == JobStatus.RUNNING || job.status == JobStatus.PAUSED ||
                job.status == JobStatus.WAITING_FOR_NETWORK || job.status == JobStatus.QUEUED
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.pluck_job_cancel)) },
                    leadingIcon = { Icon(Icons.Outlined.Stop, contentDescription = null) },
                    onClick = {
                        onMenuChange(false)
                        onCancel()
                    },
                )
            }
            if (job.status == JobStatus.FAILED) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.pluck_job_queue_later)) },
                    leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                    onClick = {
                        onMenuChange(false)
                        onQueueForLater()
                    },
                )
            }
            if (!job.status.isActiveTransfer()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.pluck_job_dismiss)) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                    onClick = {
                        onMenuChange(false)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun QueuedRow(
    item: QueuedItem,
    onStart: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = VpTheme.colors
    VpCard(modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter).testTag("queued_card_${item.itemId}")) {
        Row(
            modifier = Modifier.padding(VpSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VpThumbnail(
                size = 48.dp,
                accent = c.tertiary,
                icon = Icons.Outlined.Schedule,
                imageUrl = item.thumbnailUrl,
                contentDescription = item.title,
            )
            Spacer(Modifier.width(VpSpacing.md))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                ) {
                    VpStatusPill(text = item.quality.label, tone = VpPillTone.Neutral)
                    hostOf(item.url)?.let { host ->
                        Text(
                            text = host,
                            style = VpTheme.type.monoSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(VpSpacing.sm))
            VpButton(
                text = stringResource(R.string.pluck_queue_start),
                onClick = onStart,
                size = VpButtonSize.Compact,
                leadingIcon = Icons.Outlined.PlayArrow,
                testTag = "queue_start_${item.itemId}",
            )
            VpIconButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.pluck_queue_remove),
                onClick = onRemove,
                tint = c.iconMuted,
                testTag = "queue_remove_${item.itemId}",
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddDownloadCard(
    state: PluckState,
    onEvent: (PluckEvent) -> Unit,
) {
    val c = VpTheme.colors
    val clipboard = LocalClipboardManager.current
    val batch = state.inputMode == InputMode.Batch
    VpCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.sm)
            .testTag("pluck_add_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(VpSpacing.md),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pluck_add_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.pluck_add_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
                VpStatusPill(text = state.quality.label, tone = VpPillTone.Primary)
            }
            VpSegmentedControl(
                segments = listOf(
                    VpSegment(InputMode.Single, stringResource(R.string.pluck_add_mode_single), "pluck_mode_single"),
                    VpSegment(InputMode.Batch, stringResource(R.string.pluck_add_mode_batch), "pluck_mode_batch"),
                ),
                selected = state.inputMode,
                onSelect = { onEvent(PluckEvent.SelectInputMode(it)) },
            )
            if (batch) {
                VpTextField(
                    value = state.batchInput,
                    onValueChange = { onEvent(PluckEvent.BatchInputChanged(it)) },
                    label = stringResource(R.string.pluck_add_batch_label),
                    placeholder = stringResource(R.string.pluck_add_batch_placeholder),
                    mono = true,
                    singleLine = false,
                    minLines = 3,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.testTag("pluck_batch_input"),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VpButton(
                        text = if (state.batchAnalyzing) {
                            stringResource(R.string.pluck_add_analyzing)
                        } else {
                            stringResource(R.string.pluck_add_analyze)
                        },
                        onClick = { onEvent(PluckEvent.AnalyzeBatch) },
                        enabled = !state.batchAnalyzing && state.batchInput.isNotBlank(),
                        loading = state.batchAnalyzing,
                        modifier = Modifier.weight(1f),
                        testTag = "pluck_batch_analyze",
                    )
                    if (state.batchReady > 0) {
                        VpButton(
                            text = stringResource(R.string.pluck_batch_pluck_all, state.batchReady),
                            onClick = { onEvent(PluckEvent.PluckBatchAll) },
                            variant = VpButtonVariant.Secondary,
                            testTag = "pluck_batch_all",
                        )
                    }
                }
            } else {
                VpTextField(
                    value = state.url,
                    onValueChange = { onEvent(PluckEvent.UrlChanged(it)) },
                    label = stringResource(R.string.pluck_add_url_label),
                    placeholder = stringResource(R.string.pluck_add_url_placeholder),
                    mono = true,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onEvent(PluckEvent.Analyze) }),
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        VpIconButton(
                            icon = Icons.Outlined.ContentPaste,
                            contentDescription = stringResource(R.string.pluck_add_paste),
                            onClick = {
                                clipboard.getText()?.text?.let { onEvent(PluckEvent.UrlChanged(it)) }
                            },
                            tint = c.iconMuted,
                        )
                    },
                    modifier = Modifier.testTag("pluck_url_input"),
                )
                VpButton(
                    text = if (state.analyzing) {
                        stringResource(R.string.pluck_add_analyzing)
                    } else {
                        stringResource(R.string.pluck_add_analyze)
                    },
                    onClick = { onEvent(PluckEvent.Analyze) },
                    enabled = !state.analyzing && state.url.isNotBlank(),
                    loading = state.analyzing,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "pluck_analyze",
                )
                state.meta?.let { meta ->
                    MetaPreview(meta = meta)
                    Text(
                        text = stringResource(R.string.pluck_add_quality),
                        style = VpTheme.type.overline,
                        color = c.textTertiary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                    ) {
                        Quality.entries.forEach { quality ->
                            val available = isQualityAvailable(quality, meta.availableHeights)
                            VpFilterChip(
                                text = quality.label,
                                onClick = { if (available) onEvent(PluckEvent.QualitySelected(quality)) },
                                selected = quality == state.quality,
                                enabled = available,
                            )
                        }
                    }
                    state.duplicate?.let { duplicate ->
                        VpCard(
                            modifier = Modifier.fillMaxWidth(),
                            color = c.warning.bg,
                            borderColor = c.warning.border,
                        ) {
                            Column(
                                modifier = Modifier.padding(VpSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.pluck_add_duplicate_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.warning.fg,
                                )
                                Text(
                                    text = stringResource(R.string.pluck_add_duplicate_body, duplicate.title),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm)) {
                        VpButton(
                            text = stringResource(R.string.pluck_add_download),
                            onClick = { onEvent(PluckEvent.StartDownload) },
                            modifier = Modifier.weight(1f),
                            enabled = state.duplicate == null,
                            leadingIcon = Icons.Outlined.Download,
                            testTag = "pluck_download",
                        )
                        VpButton(
                            text = stringResource(R.string.pluck_add_queue),
                            onClick = { onEvent(PluckEvent.AddToQueue) },
                            variant = VpButtonVariant.Secondary,
                            modifier = Modifier.weight(1f),
                            testTag = "pluck_queue",
                        )
                    }
                    if (state.duplicate != null) {
                        VpButton(
                            text = stringResource(R.string.pluck_add_download_anyway),
                            onClick = { onEvent(PluckEvent.DownloadAnyway) },
                            variant = VpButtonVariant.Ghost,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            state.error?.let { error ->
                VpCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = c.danger.bg,
                    borderColor = c.danger.border,
                ) {
                    Column(
                        modifier = Modifier.padding(VpSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.pluck_add_error_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.danger.fg,
                        )
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchItemRow(
    item: BatchItem,
    onPluck: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = VpTheme.colors
    val accent = when (item.phase) {
        AnalysisPhase.Failure -> c.danger.fg
        AnalysisPhase.Ready -> if (item.duplicate != null) c.warning.fg else c.completed.fg
        AnalysisPhase.Idle, AnalysisPhase.Probing -> c.queued.fg
    }
    VpCard(modifier = Modifier.fillMaxWidth().testTag("batch_row_${item.id}")) {
        Row(
            modifier = Modifier.padding(VpSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VpThumbnail(
                size = 40.dp,
                accent = accent,
                icon = when (item.phase) {
                    AnalysisPhase.Ready -> Icons.Outlined.Movie
                    AnalysisPhase.Failure -> Icons.Outlined.ErrorOutline
                    AnalysisPhase.Idle, AnalysisPhase.Probing -> Icons.Outlined.Schedule
                },
                imageUrl = item.meta?.thumbnailUrl,
                contentDescription = item.meta?.title,
            )
            Spacer(Modifier.width(VpSpacing.md))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.xxs),
            ) {
                Text(
                    text = item.meta?.title ?: item.url,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                ) {
                    VpStatusDot(color = accent, size = 6.dp)
                    Text(
                        text = when {
                            item.plucked -> stringResource(R.string.pluck_batch_plucked)
                            item.phase == AnalysisPhase.Failure -> item.error.orEmpty()
                            item.phase == AnalysisPhase.Probing -> stringResource(R.string.pluck_add_analyzing)
                            item.duplicate != null -> stringResource(R.string.pluck_batch_duplicate)
                            else -> stringResource(R.string.pluck_batch_ready)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.phase == AnalysisPhase.Failure) c.danger.fg else c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (item.phase == AnalysisPhase.Ready && !item.plucked) {
                VpIconButton(
                    icon = Icons.Outlined.Download,
                    contentDescription = stringResource(R.string.pluck_batch_pluck),
                    onClick = onPluck,
                    tint = c.accent,
                    testTag = "batch_pluck_${item.id}",
                )
            }
            VpIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.pluck_batch_remove),
                onClick = onRemove,
                tint = c.iconMuted,
                testTag = "batch_remove_${item.id}",
            )
        }
    }
}

@Composable
private fun MetaPreview(meta: VideoMeta) {
    val c = VpTheme.colors
    VpCard(
        modifier = Modifier.fillMaxWidth(),
        color = c.surfaceSunken,
        borderColor = c.border,
    ) {
        Row(
            modifier = Modifier.padding(VpSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VpThumbnail(
                size = 64.dp,
                accent = c.secondary,
                imageUrl = meta.thumbnailUrl,
                contentDescription = meta.title,
            )
            Spacer(Modifier.width(VpSpacing.md))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                ) {
                    meta.prettySource?.let { source ->
                        VpBadge(text = source, colors = c.info)
                    }
                    meta.durationSeconds?.let { seconds ->
                        VpStatusPill(text = formatClock(seconds.toLong()), tone = VpPillTone.Neutral)
                    }
                }
                Text(
                    text = meta.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                meta.uploader?.takeIf { it.isNotBlank() }?.let { uploader ->
                    Text(
                        text = uploader,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun JobDetailSheet(
    job: DownloadProgress,
    speedHistory: List<Float>,
    onDismiss: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDismissJob: () -> Unit,
    onQueueForLater: () -> Unit,
) {
    val c = VpTheme.colors
    val status = job.status.vpStateColors()
    VpSheet(onDismiss = onDismiss, testTag = "pluck_detail_sheet") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = VpSpacing.gutter)
                .padding(bottom = VpSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.lg),
        ) {
            VpSheetHeader(
                title = stringResource(R.string.pluck_detail_title),
                subtitle = hostOf(job.url),
                onClose = onDismiss,
            )
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                VpProgressRing(
                    progress = job.percent / 100f,
                    color = status.fg,
                    size = 148.dp,
                    strokeWidth = 8.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.pluck_job_percent, job.percent.toInt()),
                            style = MaterialTheme.typography.headlineMedium,
                            color = c.textPrimary,
                        )
                        VpBadge(text = job.status.label(), colors = status, icon = job.status.vpIcon())
                    }
                }
            }
            Text(
                text = job.title.ifBlank { job.url },
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            VpCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(VpSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
                ) {
                    DetailMetric(
                        label = stringResource(R.string.pluck_detail_speed),
                        value = formatSpeed(job.speedBytesPerSec),
                        modifier = Modifier.weight(1f),
                    )
                    DetailMetric(
                        label = stringResource(R.string.pluck_detail_eta),
                        value = if (job.etaSeconds >= 0) formatClock(job.etaSeconds) else "\u2014",
                        modifier = Modifier.weight(1f),
                    )
                    DetailMetric(
                        label = stringResource(R.string.pluck_detail_status),
                        value = job.status.label(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            VpCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(VpSpacing.md)) {
                    Text(
                        text = stringResource(R.string.pluck_detail_speed_graph),
                        style = VpTheme.type.overline,
                        color = c.textTertiary,
                    )
                    Spacer(Modifier.height(VpSpacing.sm))
                    VpSpeedGraph(samples = speedHistory, color = status.fg)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm)) {
                when (job.status) {
                    JobStatus.RUNNING -> VpButton(
                        text = stringResource(R.string.pluck_job_pause),
                        onClick = onPause,
                        modifier = Modifier.weight(1f),
                        leadingIcon = Icons.Outlined.Pause,
                        testTag = "detail_pause",
                    )
                    JobStatus.PAUSED, JobStatus.WAITING_FOR_NETWORK -> VpButton(
                        text = stringResource(R.string.pluck_job_resume),
                        onClick = onResume,
                        modifier = Modifier.weight(1f),
                        leadingIcon = Icons.Outlined.PlayArrow,
                        testTag = "detail_resume",
                    )
                    JobStatus.FAILED -> VpButton(
                        text = stringResource(R.string.pluck_job_queue_later),
                        onClick = onQueueForLater,
                        modifier = Modifier.weight(1f),
                        leadingIcon = Icons.Outlined.Refresh,
                        testTag = "detail_queue",
                    )
                    else -> Unit
                }
                if (job.status.isActiveTransfer()) {
                    VpButton(
                        text = stringResource(R.string.pluck_job_cancel),
                        onClick = onCancel,
                        variant = VpButtonVariant.Secondary,
                        testTag = "detail_cancel",
                    )
                } else {
                    VpButton(
                        text = stringResource(R.string.pluck_job_dismiss),
                        onClick = onDismissJob,
                        variant = VpButtonVariant.Secondary,
                        testTag = "detail_dismiss",
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val c = VpTheme.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            style = VpTheme.type.overline,
            color = c.textTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = VpTheme.type.metricSmall,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DuplicatePromptDialog(
    prompt: DuplicatePrompt,
    onSkip: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    VpConfirmDialog(
        title = stringResource(R.string.pluck_dup_title),
        text = if (prompt.count == 1) {
            stringResource(R.string.pluck_dup_one, prompt.title ?: "")
        } else {
            stringResource(R.string.pluck_dup_many, prompt.count)
        },
        confirmLabel = stringResource(R.string.pluck_dup_all),
        onConfirm = onDownloadAll,
        onDismiss = onSkip,
        dismissLabel = stringResource(R.string.pluck_dup_skip),
        testTagPrefix = "pluck_dup",
    )
}

@Composable
private fun JobStatus.label(): String = when (this) {
    JobStatus.RUNNING -> stringResource(R.string.pluck_job_running)
    JobStatus.QUEUED -> stringResource(R.string.pluck_job_queued)
    JobStatus.PAUSED -> stringResource(R.string.pluck_job_paused)
    JobStatus.WAITING_FOR_NETWORK -> stringResource(R.string.pluck_job_waiting_network)
    JobStatus.COMPLETED -> stringResource(R.string.pluck_job_completed)
    JobStatus.FAILED -> stringResource(R.string.pluck_job_failed)
    JobStatus.CANCELLED -> stringResource(R.string.pluck_job_cancelled)
}

private fun hostOf(url: String): String? =
    runCatching { Uri.parse(url).host?.removePrefix("www.") }.getOrNull()?.takeIf { it.isNotBlank() }

private fun isQualityAvailable(quality: Quality, availableHeights: List<Int>): Boolean {
    val h = quality.id.toIntOrNull() ?: return true
    val maxH = availableHeights.maxOrNull() ?: return true
    val minH = availableHeights.minOrNull() ?: return true
    return h in minH..maxH
}

private fun previewPluckState(): PluckState {
    val meta = VideoMeta(
        title = "Tales of Herding Gods — Episode 01",
        thumbnailUrl = null,
        durationSeconds = 1_245,
        uploader = "Lucifer Donghua",
        source = "Youtube",
        availableHeights = listOf(480, 720, 1080),
    )
    return PluckState(
        url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        quality = Quality.P720,
        phase = AnalysisPhase.Ready,
        meta = meta,
        jobs = listOf(
            DownloadProgress(
                jobId = "job-1",
                title = "Tales of Herding Gods — Ep 01",
                percent = 68f,
                speedBytesPerSec = 4.2f * 1024f * 1024f,
                etaSeconds = 18,
                status = JobStatus.RUNNING,
                url = "https://www.youtube.com/watch?v=abc",
            ),
            DownloadProgress(
                jobId = "job-2",
                title = "Designing Local-First Apps",
                percent = 44f,
                speedBytesPerSec = 0f,
                etaSeconds = -1,
                status = JobStatus.PAUSED,
                url = "https://vimeo.com/123",
            ),
        ),
        queued = listOf(
            QueuedItem(
                itemId = "queue-1",
                url = "https://www.tiktok.com/@demo/video/1",
                quality = Quality.P1080,
                title = "Cobalt & Obsidian motion study",
                addedAt = 0L,
            ),
        ),
        batchItems = listOf(
            BatchItem(
                id = "batch-1",
                url = "https://x.com/demo/status/1",
                phase = AnalysisPhase.Ready,
                meta = meta.copy(title = "Thread: building a downloader"),
            ),
            BatchItem(id = "batch-2", url = "https://www.instagram.com/reel/demo", phase = AnalysisPhase.Probing),
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun PluckScreenDarkPreview() {
    VpTheme(darkTheme = true) {
        PluckScreen(
            state = previewPluckState(),
            onEvent = {},
            snackbarHostState = remember { SnackbarHostState() },
            onOpenBookmarks = {},
            onOpenCookies = {},
            onOpenAnime = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PluckScreenLightEmptyPreview() {
    VpTheme(darkTheme = false) {
        PluckScreen(
            state = PluckState(),
            onEvent = {},
            snackbarHostState = remember { SnackbarHostState() },
            onOpenBookmarks = {},
            onOpenCookies = {},
            onOpenAnime = {},
        )
    }
}
