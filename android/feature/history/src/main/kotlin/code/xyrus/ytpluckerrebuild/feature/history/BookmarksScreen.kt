package code.xyrus.ytpluckerrebuild.feature.history

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AddToQueue
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonSize
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpConfirmDialog
import code.xyrus.ytpluckerrebuild.core.ui.components.VpEmptyState
import code.xyrus.ytpluckerrebuild.core.ui.components.VpFilterChip
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpPillTone
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSkeleton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpStatusPill
import code.xyrus.ytpluckerrebuild.core.ui.components.VpThumbnail
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.text.formatClock
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookmarksScreen(
    state: BookmarksState,
    onEvent: (BookmarksEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val visibleFailures = state.failures.filterKeys { state.filter.shows(it) }
    val filterCounts = remember(state.allItems) {
        BookmarkFilter.entries.associateWith { filter ->
            state.allItems.count { filter.shows(it.site) }
        }
    }
    val retryAction: (@Composable () -> Unit)? = if (visibleFailures.isNotEmpty()) {
        {
            VpButton(
                text = stringResource(R.string.bookmarks_refresh),
                onClick = { onEvent(BookmarksEvent.Refresh) },
                variant = VpButtonVariant.Secondary,
                size = VpButtonSize.Compact,
                leadingIcon = Icons.Outlined.Refresh,
                testTag = "bookmarks_retry",
            )
        }
    } else {
        null
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            VpTopBar(
                title = stringResource(R.string.bookmarks_title),
                subtitle = stringResource(R.string.bookmarks_saved, state.items.size),
                leading = {
                    VpIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.files_back),
                        onClick = onBack,
                        tint = c.iconMuted,
                        testTag = "bookmarks_back",
                    )
                },
                actions = {
                    VpIconButton(
                        icon = Icons.Outlined.Download,
                        contentDescription = stringResource(R.string.bookmarks_pluck_all),
                        onClick = { onEvent(BookmarksEvent.PluckAllVisible) },
                        enabled = !state.loading && state.items.isNotEmpty(),
                        tint = if (state.loading || state.items.isEmpty()) c.textTertiary else c.accent,
                        testTag = "bookmarks_pluck_all",
                    )
                    VpIconButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.bookmarks_refresh),
                        onClick = { onEvent(BookmarksEvent.Refresh) },
                        enabled = !state.loading,
                        tint = if (state.loading) c.textTertiary else c.iconMuted,
                        testTag = "bookmarks_refresh",
                    )
                },
            )

            if (state.filters.size > 1) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                ) {
                    state.filters.forEach { filter ->
                        VpFilterChip(
                            text = filter.label(),
                            onClick = { onEvent(BookmarksEvent.SelectFilter(filter)) },
                            selected = filter == state.filter,
                            count = filterCounts[filter]?.takeIf { it > 0 },
                            enabled = !state.loading,
                        )
                    }
                }
            }

            if (state.filter.shows(BookmarkSite.YOUTUBE)) {
                VpSectionHeader(title = stringResource(R.string.bookmarks_youtube_list))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VpSpacing.gutter),
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                ) {
                    youtubeLists(state).forEach { list ->
                        VpFilterChip(
                            text = list.label,
                            onClick = { onEvent(BookmarksEvent.SelectYoutubeList(list.id)) },
                            selected = list.id == state.youtubeListId,
                            enabled = !state.loading,
                        )
                    }
                }
            }

            visibleFailures.forEach { (site, message) ->
                VpCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.xs),
                    color = c.warning.bg,
                    borderColor = c.warning.border,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(VpSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = c.warning.fg,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(VpSpacing.sm))
                        Column(Modifier.weight(1f)) {
                            VpStatusPill(text = site.label, tone = VpPillTone.Tertiary)
                            Spacer(Modifier.height(VpSpacing.xs))
                            Text(message, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                    }
                }
            }

            if (state.truncated.any { state.filter.shows(it) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = c.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.bookmarks_truncated),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }

            when {
                state.loading && state.items.isEmpty() -> BookmarksSkeleton()
                state.noCredentials -> VpEmptyState(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = stringResource(R.string.bookmarks_no_credentials_title),
                    message = stringResource(R.string.bookmarks_no_credentials_body),
                    modifier = Modifier.fillMaxWidth(),
                )
                state.items.isEmpty() -> VpEmptyState(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = stringResource(
                        if (visibleFailures.isEmpty()) {
                            R.string.bookmarks_empty_title
                        } else {
                            R.string.bookmarks_error_title
                        },
                    ),
                    message = stringResource(
                        if (visibleFailures.isEmpty()) {
                            R.string.bookmarks_empty_body
                        } else {
                            R.string.bookmarks_error_body
                        },
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    action = retryAction,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("bookmarks_list"),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
                    contentPadding = PaddingValues(
                        start = VpSpacing.gutter,
                        end = VpSpacing.gutter,
                        top = VpSpacing.xs,
                        bottom = VpSpacing.xxl,
                    ),
                ) {
                    items(state.items, key = { "${it.site.key}:${it.id}" }) { item ->
                        BookmarkRow(
                            item = item,
                            showSite = state.filter == BookmarkFilter.ALL,
                            onOpenUrl = { onEvent(BookmarksEvent.OpenUrl(item.url)) },
                            onCopyLink = {
                                clipboard.setText(AnnotatedString(item.url))
                                Toast.makeText(context, context.getString(R.string.bookmarks_copied), Toast.LENGTH_SHORT).show()
                            },
                            onQueue = { onEvent(BookmarksEvent.Queue(item)) },
                            onPluck = { onEvent(BookmarksEvent.Pluck(item)) },
                        )
                    }
                }
            }
        }

        state.duplicatePrompt?.let { prompt ->
            DuplicatePromptDialog(
                prompt = prompt,
                onSkip = { onEvent(BookmarksEvent.ConfirmDuplicate(skipDuplicates = true)) },
                onDownloadAll = { onEvent(BookmarksEvent.ConfirmDuplicate(skipDuplicates = false)) },
            )
        }
    }
}

@Composable
private fun BookmarksSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(VpSpacing.gutter),
        verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
    ) {
        repeat(6) {
            VpCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(VpSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VpSkeleton(Modifier.size(44.dp), shape = RoundedCornerShape(VpRadius.xl))
                    Spacer(Modifier.width(VpSpacing.md))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VpSpacing.sm)) {
                        VpSkeleton(Modifier.fillMaxWidth(0.75f).height(14.dp))
                        VpSkeleton(Modifier.fillMaxWidth(0.4f).height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkRow(
    item: BookmarkItem,
    showSite: Boolean,
    onOpenUrl: () -> Unit,
    onCopyLink: () -> Unit,
    onQueue: () -> Unit,
    onPluck: () -> Unit,
) {
    val c = VpTheme.colors
    var menu by remember { mutableStateOf(false) }
    VpCard(
        modifier = Modifier.fillMaxWidth().testTag("bookmark_row_${item.site.key}_${item.id}"),
        onClick = onOpenUrl,
    ) {
        Column(Modifier.fillMaxWidth().padding(VpSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VpThumbnail(
                    size = 44.dp,
                    accent = siteAccent(item.site),
                    icon = siteIcon(item.site),
                    imageUrl = item.thumbnailUrl,
                )
                Spacer(Modifier.width(VpSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    if (showSite) {
                        VpStatusPill(text = item.site.label, tone = VpPillTone.Neutral)
                        Spacer(Modifier.height(VpSpacing.xs))
                    }
                    Text(
                        text = item.title,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary,
                    )
                    val subtitle = listOfNotNull(
                        item.author,
                        item.durationSeconds?.takeIf { it > 0 }?.let { formatClock(it.toLong()) },
                    ).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = VpTheme.type.monoSmall,
                            color = c.textSecondary,
                        )
                    }
                }
                Box {
                    VpIconButton(
                        icon = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.bookmarks_more),
                        onClick = { menu = true },
                        tint = c.iconMuted,
                        testTag = "bookmark_more_${item.site.key}_${item.id}",
                    )
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.bookmarks_copy)) },
                            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                            onClick = {
                                menu = false
                                onCopyLink()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.bookmarks_open)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                            onClick = {
                                menu = false
                                onOpenUrl()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.bookmarks_queue)) },
                            leadingIcon = { Icon(Icons.Outlined.AddToQueue, contentDescription = null) },
                            onClick = {
                                menu = false
                                onQueue()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.bookmarks_pluck), color = c.accent) },
                            leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null, tint = c.accent) },
                            onClick = {
                                menu = false
                                onPluck()
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(VpSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
            ) {
                VpButton(
                    text = stringResource(R.string.bookmarks_pluck),
                    onClick = onPluck,
                    modifier = Modifier.weight(1f),
                    size = VpButtonSize.Compact,
                    leadingIcon = Icons.Outlined.Download,
                    testTag = "bookmark_pluck_${item.site.key}_${item.id}",
                )
                VpButton(
                    text = stringResource(R.string.bookmarks_queue),
                    onClick = onQueue,
                    modifier = Modifier.weight(1f),
                    variant = VpButtonVariant.Secondary,
                    size = VpButtonSize.Compact,
                    leadingIcon = Icons.Outlined.AddToQueue,
                    testTag = "bookmark_queue_${item.site.key}_${item.id}",
                )
            }
        }
    }
}

@Composable
private fun DuplicatePromptDialog(
    prompt: BookmarkDuplicatePrompt,
    onSkip: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    VpConfirmDialog(
        title = stringResource(R.string.bookmarks_dup_title),
        text = if (prompt.count == 1) {
            stringResource(R.string.bookmarks_dup_one, prompt.title ?: "")
        } else {
            stringResource(R.string.bookmarks_dup_many, prompt.count)
        },
        confirmLabel = stringResource(R.string.bookmarks_dup_all),
        onConfirm = onDownloadAll,
        onDismiss = onSkip,
        dismissLabel = stringResource(R.string.bookmarks_dup_skip),
        testTagPrefix = "bookmarks_duplicate",
    )
}

@Composable
private fun BookmarkFilter.label(): String = when (this) {
    BookmarkFilter.ALL -> stringResource(R.string.bookmarks_filter_all)
    BookmarkFilter.YOUTUBE -> stringResource(R.string.bookmarks_filter_youtube)
    BookmarkFilter.TIKTOK -> stringResource(R.string.bookmarks_filter_tiktok)
    BookmarkFilter.TWITTER -> stringResource(R.string.bookmarks_filter_x)
    BookmarkFilter.VK -> stringResource(R.string.bookmarks_filter_vk)
}

@Composable
private fun youtubeLists(state: BookmarksState): List<BookmarkList> = state.youtubeLists.ifEmpty {
    listOf(
        BookmarkList("WL", stringResource(R.string.bookmarks_watch_later), builtIn = true),
        BookmarkList("LL", stringResource(R.string.bookmarks_liked_videos), builtIn = true),
    )
}

@Composable
private fun siteAccent(site: BookmarkSite): Color {
    val c = VpTheme.colors
    return when (site) {
        BookmarkSite.YOUTUBE -> c.accent
        BookmarkSite.TIKTOK -> c.secondary
        BookmarkSite.TWITTER -> c.info.fg
        BookmarkSite.VK -> c.tertiary
    }
}

private fun siteIcon(site: BookmarkSite): ImageVector = when (site) {
    BookmarkSite.YOUTUBE -> Icons.Outlined.SmartDisplay
    BookmarkSite.TIKTOK -> Icons.Outlined.MusicNote
    BookmarkSite.TWITTER -> Icons.Outlined.AlternateEmail
    BookmarkSite.VK -> Icons.Outlined.Language
}
