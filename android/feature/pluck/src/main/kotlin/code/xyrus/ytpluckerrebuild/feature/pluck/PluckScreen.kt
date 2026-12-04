package code.xyrus.ytpluckerrebuild.feature.pluck

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.data.download.DuplicateMatch
import code.xyrus.ytpluckerrebuild.core.data.service.formatSpeed
import code.xyrus.ytpluckerrebuild.core.domain.model.DownloadProgress
import code.xyrus.ytpluckerrebuild.core.domain.model.JobStatus
import code.xyrus.ytpluckerrebuild.core.domain.model.Quality
import code.xyrus.ytpluckerrebuild.core.domain.model.QueuedItem
import code.xyrus.ytpluckerrebuild.core.domain.model.VideoMeta
import code.xyrus.ytpluckerrebuild.core.domain.model.isRecoverable
import code.xyrus.ytpluckerrebuild.core.ui.components.OcBadge
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.OcCard
import code.xyrus.ytpluckerrebuild.core.ui.components.OcChip
import code.xyrus.ytpluckerrebuild.core.ui.components.OcIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcTextField
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcStateColors
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PluckScreen(
    state: PluckState,
    onEvent: (PluckEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    onOpenSettings: () -> Unit,
    onOpenCookies: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenAnime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    val c = OcTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = OcSpacing.gutter)
            .padding(bottom = OcSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Spacer(Modifier.height(OcSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pluck",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textBase,
                )
                Text(
                    text = "Paste a link to grab it",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                OcIconButton(
                    icon = Icons.Outlined.Movie,
                    contentDescription = "Anime",
                    onClick = onOpenAnime,
                    tint = c.iconMuted,
                )
                OcIconButton(
                    icon = Icons.Outlined.Language,
                    contentDescription = "Browser",
                    onClick = onOpenBrowser,
                    tint = c.iconMuted,
                )
                OcIconButton(
                    icon = Icons.Outlined.History,
                    contentDescription = "History",
                    onClick = onOpenHistory,
                    tint = c.iconMuted,
                )
                OcIconButton(
                    icon = Icons.Outlined.BookmarkBorder,
                    contentDescription = "Bookmarks",
                    onClick = onOpenBookmarks,
                    tint = c.iconMuted,
                )
                OcIconButton(
                    icon = Icons.Outlined.Cookie,
                    contentDescription = "Cookies",
                    onClick = onOpenCookies,
                    tint = c.iconMuted,
                )
                OcIconButton(
                    icon = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    onClick = onOpenSettings,
                    tint = c.iconMuted,
                )
            }
        }

        OcCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(OcSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                OcTextField(
                    value = state.url,
                    onValueChange = { onEvent(PluckEvent.UrlChanged(it)) },
                    label = "Video URL",
                    placeholder = "https://...",
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        OcIconButton(
                            icon = Icons.Outlined.ContentPaste,
                            contentDescription = "Paste from clipboard",
                            onClick = {
                                clipboard.getText()?.text?.let { onEvent(PluckEvent.UrlChanged(it)) }
                            },
                            tint = c.iconMuted,
                        )
                    },
                    modifier = Modifier.testTag("pluck_url_input"),
                )
                OcButton(
                    text = if (state.analyzing) "Analyzing..." else "Analyze",
                    onClick = { onEvent(PluckEvent.Analyze) },
                    enabled = !state.analyzing && state.url.isNotBlank(),
                    loading = state.analyzing,
                    modifier = Modifier.fillMaxWidth().testTag("pluck_analyze"),
                )
            }
        }

        state.error?.let { error ->
            OcCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = c.danger.border,
                color = c.danger.bg,
            ) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger.fg,
                    modifier = Modifier.padding(OcSpacing.md),
                )
            }
        }

        if (state.meta != null) {
            MetaSection(
                meta = state.meta,
                duplicate = state.duplicate,
                selectedQuality = state.quality,
                onQualitySelected = { onEvent(PluckEvent.QualitySelected(it)) },
                onDownload = { onEvent(PluckEvent.StartDownload) },
                onDownloadAnyway = { onEvent(PluckEvent.DownloadAnyway) },
                onAddToQueue = { onEvent(PluckEvent.AddToQueue) },
            )
        }

        if (state.duplicatePrompt != null) {
            DuplicatePromptCard(
                prompt = state.duplicatePrompt,
                onSkip = { onEvent(PluckEvent.ConfirmDuplicate(skipDuplicates = true)) },
                onDownloadAll = { onEvent(PluckEvent.ConfirmDuplicate(skipDuplicates = false)) },
            )
        }

        if (state.jobs.isNotEmpty()) {
            SectionLabel(text = "Downloads")
            state.jobs.forEach { job ->
                JobCard(
                    job = job,
                    onPause = { onEvent(PluckEvent.PauseJob(job.jobId)) },
                    onResume = { onEvent(PluckEvent.ResumeJob(job.jobId)) },
                    onCancel = { onEvent(PluckEvent.CancelJob(job.jobId)) },
                    onDismiss = { onEvent(PluckEvent.DismissJob(job.jobId)) },
                    onQueueForLater = { onEvent(PluckEvent.QueueFailedJob(job)) },
                )
            }
        }

        if (state.queued.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionLabel(text = "Queue")
                OcButton(
                    text = "Start all",
                    onClick = { onEvent(PluckEvent.StartAllQueued) },
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                )
            }
            state.queued.forEach { item ->
                QueuedItemCard(
                    item = item,
                    onStart = { onEvent(PluckEvent.StartQueued(item)) },
                    onRemove = { onEvent(PluckEvent.RemoveQueued(item.itemId)) },
                )
            }
        }

        SnackbarHost(hostState = snackbarHostState)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaSection(
    meta: VideoMeta,
    duplicate: DuplicateMatch?,
    selectedQuality: Quality,
    onQualitySelected: (Quality) -> Unit,
    onDownload: () -> Unit,
    onDownloadAnyway: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(OcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            val sourceLabel = meta.prettySource
            if (sourceLabel != null) {
                OcBadge(text = sourceLabel, colors = c.info)
            }
            Text(
                text = meta.title,
                style = MaterialTheme.typography.titleMedium,
                color = c.textBase,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            val details = buildList {
                meta.uploader?.takeIf { it.isNotBlank() }?.let { add(it) }
                meta.durationSeconds?.let { add(formatDuration(it)) }
            }
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }

            Text(
                text = "Quality",
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                Quality.entries.forEach { quality ->
                    val enabled = isQualityAvailable(quality, meta.availableHeights)
                    OcChip(
                        text = quality.label,
                        onClick = { if (enabled) onQualitySelected(quality) },
                        selected = quality == selectedQuality,
                        enabled = enabled,
                    )
                }
            }

            if (duplicate != null) {
                OcCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = c.warning.border,
                    color = c.warning.bg,
                ) {
                    Column(modifier = Modifier.padding(OcSpacing.md)) {
                        Text(
                            text = "Already downloaded",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.warning.fg,
                        )
                        Text(
                            text = duplicate.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcButton(
                    text = "Download",
                    onClick = onDownload,
                    leadingIcon = Icons.Outlined.Download,
                    modifier = Modifier.weight(1f).testTag("pluck_download"),
                    enabled = duplicate == null,
                )
                OcButton(
                    text = "Queue",
                    onClick = onAddToQueue,
                    variant = OcButtonVariant.Secondary,
                    modifier = Modifier.weight(1f).testTag("pluck_queue"),
                )
            }
            if (duplicate != null) {
                OcButton(
                    text = "Download anyway",
                    onClick = onDownloadAnyway,
                    variant = OcButtonVariant.Ghost,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DuplicatePromptCard(
    prompt: DuplicatePrompt,
    onSkip: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth(), borderColor = c.warning.border, color = c.warning.bg) {
        Column(
            modifier = Modifier.padding(OcSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Text(
                text = if (prompt.count == 1) {
                    "Already downloaded: ${prompt.title ?: "this video"}"
                } else {
                    "${prompt.count} items are already downloaded"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = c.textBase,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcButton(text = "Skip duplicates", onClick = onSkip, compact = true)
                OcButton(
                    text = "Download all",
                    onClick = onDownloadAll,
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun JobCard(
    job: DownloadProgress,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onQueueForLater: () -> Unit,
) {
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(OcSpacing.md),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = job.title.ifBlank { job.url.ifBlank { job.jobId } },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textBase,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(OcSpacing.sm))
                OcBadge(text = statusLabel(job.status), colors = statusColors(job.status))
            }

            if (job.status == JobStatus.RUNNING || job.status == JobStatus.PAUSED ||
                job.status == JobStatus.WAITING_FOR_NETWORK || job.status == JobStatus.QUEUED
            ) {
                LinearProgressIndicator(
                    progress = { (job.percent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = c.bgAccent,
                    trackColor = c.layer03,
                )
                Text(
                    text = progressDetail(job),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }

            job.error?.takeIf { it.isNotBlank() }?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger.fg,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (job.status) {
                    JobStatus.RUNNING -> {
                        OcButton(
                            text = "Pause",
                            onClick = onPause,
                            variant = OcButtonVariant.Secondary,
                            compact = true,
                            leadingIcon = Icons.Outlined.Pause,
                        )
                        OcButton(
                            text = "Cancel",
                            onClick = onCancel,
                            variant = OcButtonVariant.Ghost,
                            compact = true,
                            leadingIcon = Icons.Outlined.Stop,
                        )
                    }
                    JobStatus.QUEUED -> {
                        OcButton(
                            text = "Cancel",
                            onClick = onCancel,
                            variant = OcButtonVariant.Ghost,
                            compact = true,
                            leadingIcon = Icons.Outlined.Stop,
                        )
                    }
                    JobStatus.PAUSED, JobStatus.WAITING_FOR_NETWORK -> {
                        OcButton(
                            text = "Resume",
                            onClick = onResume,
                            variant = OcButtonVariant.Secondary,
                            compact = true,
                            leadingIcon = Icons.Outlined.PlayArrow,
                        )
                        OcButton(
                            text = "Cancel",
                            onClick = onCancel,
                            variant = OcButtonVariant.Ghost,
                            compact = true,
                            leadingIcon = Icons.Outlined.Stop,
                        )
                    }
                    JobStatus.FAILED -> {
                        OcButton(
                            text = "Queue for later",
                            onClick = onQueueForLater,
                            variant = OcButtonVariant.Secondary,
                            compact = true,
                            leadingIcon = Icons.Outlined.Refresh,
                        )
                        OcButton(
                            text = "Dismiss",
                            onClick = onDismiss,
                            variant = OcButtonVariant.Ghost,
                            compact = true,
                            leadingIcon = Icons.Outlined.DeleteOutline,
                        )
                    }
                    JobStatus.COMPLETED, JobStatus.CANCELLED -> {
                        OcButton(
                            text = "Dismiss",
                            onClick = onDismiss,
                            variant = OcButtonVariant.Ghost,
                            compact = true,
                            leadingIcon = Icons.Outlined.DeleteOutline,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueuedItemCard(
    item: QueuedItem,
    onStart: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(OcSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textBase,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.quality.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
            Spacer(Modifier.width(OcSpacing.sm))
            OcButton(
                text = "Start",
                onClick = onStart,
                compact = true,
                leadingIcon = Icons.Outlined.PlayArrow,
            )
            OcIconButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = "Remove from queue",
                onClick = onRemove,
                tint = c.iconMuted,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = OcTheme.colors.textMuted,
    )
}
private fun isQualityAvailable(quality: Quality, availableHeights: List<Int>): Boolean {
    val h = quality.id.toIntOrNull() ?: return true
    val maxH = availableHeights.maxOrNull() ?: return true
    val minH = availableHeights.minOrNull() ?: return true
    return h in minH..maxH
}

private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun statusLabel(status: JobStatus): String = when (status) {
    JobStatus.RUNNING -> "Running"
    JobStatus.QUEUED -> "Queued"
    JobStatus.PAUSED -> "Paused"
    JobStatus.WAITING_FOR_NETWORK -> "Waiting for network"
    JobStatus.COMPLETED -> "Completed"
    JobStatus.FAILED -> "Failed"
    JobStatus.CANCELLED -> "Cancelled"
}

@Composable
private fun statusColors(status: JobStatus) = when (status) {
    JobStatus.RUNNING -> OcTheme.colors.info
    JobStatus.QUEUED -> mutedState()
    JobStatus.PAUSED -> OcTheme.colors.warning
    JobStatus.WAITING_FOR_NETWORK -> OcTheme.colors.warning
    JobStatus.COMPLETED -> OcTheme.colors.success
    JobStatus.FAILED -> OcTheme.colors.danger
    JobStatus.CANCELLED -> mutedState()
}

/** Neutral badge state for held jobs (queued/cancelled): muted fg on a faint layer. */
@Composable
private fun mutedState() = OcStateColors(
    fg = OcTheme.colors.textMuted,
    bg = OcTheme.colors.layer02,
    border = OcTheme.colors.borderMuted,
)

private fun progressDetail(job: DownloadProgress): String {
    val parts = mutableListOf<String>()
    parts += "${job.percent.toInt()}%"
    val speed = formatSpeed(job.speedBytesPerSec)
    if (speed != "—") parts += speed
    if (job.etaSeconds >= 0) parts += "ETA ${formatDuration(job.etaSeconds.toInt())}"
    return parts.joinToString(" · ")
}
