package code.xyrus.ytpluckerrebuild.feature.history

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AddToQueue
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkItem
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkList
import code.xyrus.ytpluckerrebuild.core.domain.model.BookmarkSite
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.OcCard
import code.xyrus.ytpluckerrebuild.core.ui.components.OcChip
import code.xyrus.ytpluckerrebuild.core.ui.components.OcIconButton
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookmarksScreen(
    state: BookmarksState,
    onEvent: (BookmarksEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val visibleFailures = state.failures.filterKeys { state.filter.shows(it) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = OcSpacing.gutter)
                .padding(bottom = OcSpacing.lg),
        ) {
            Spacer(Modifier.height(OcSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OcIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    tint = c.iconMuted,
                )
                Column(modifier = Modifier.weight(1f).padding(start = OcSpacing.xs)) {
                    Text(
                        text = "Bookmarks",
                        style = MaterialTheme.typography.headlineSmall,
                        color = c.textBase,
                    )
                    Text(
                        text = bookmarkCountLabel(state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textMuted,
                    )
                }
                OcIconButton(
                    icon = Icons.Outlined.Download,
                    contentDescription = "Pluck all visible",
                    onClick = { onEvent(BookmarksEvent.PluckAllVisible) },
                    tint = if (state.loading || state.items.isEmpty()) c.iconMuted else c.iconAccent,
                )
                OcIconButton(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "Refresh",
                    onClick = { onEvent(BookmarksEvent.Refresh) },
                    tint = if (state.loading) c.iconMuted else c.iconAccent,
                )
            }

            if (state.filters.size > 1) {
                Spacer(Modifier.height(OcSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    state.filters.forEach { filter ->
                        OcChip(
                            text = filter.label,
                            onClick = { onEvent(BookmarksEvent.SelectFilter(filter)) },
                            selected = filter == state.filter,
                            enabled = !state.loading,
                        )
                    }
                }
            }

            if (state.filter.shows(BookmarkSite.YOUTUBE)) {
                Spacer(Modifier.height(OcSpacing.sm))
                Text(
                    text = "YouTube list",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textMuted,
                )
                Spacer(Modifier.height(OcSpacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    youtubeLists(state).forEach { list ->
                        OcChip(
                            text = list.label,
                            onClick = { onEvent(BookmarksEvent.SelectYoutubeList(list.id)) },
                            selected = list.id == state.youtubeListId,
                            enabled = !state.loading,
                        )
                    }
                }
            }

            Spacer(Modifier.height(OcSpacing.md))

            visibleFailures.forEach { (site, message) ->
                OcCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = c.warning.border,
                    color = c.warning.bg,
                ) {
                    Column(modifier = Modifier.padding(OcSpacing.md)) {
                        Text(
                            text = site.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = c.warning.fg,
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                        )
                    }
                }
                Spacer(Modifier.height(OcSpacing.sm))
            }

            if (state.truncated.any { state.filter.shows(it) }) {
                Text(
                    text = "Long list: only the first pages were read",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
                Spacer(Modifier.height(OcSpacing.sm))
            }

            when {
                state.loading && state.items.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = c.iconAccent)
                    }
                }
                state.noCredentials -> {
                    EmptyBookmarks(
                        title = "No site connected",
                        subtitle = "Sign in on a site from the browser, or import that site's cookies.txt in Cookies. Connected sites appear here.",
                    )
                }
                state.items.isEmpty() -> {
                    EmptyBookmarks(
                        title = if (visibleFailures.isEmpty()) "Nothing saved here" else "Couldn't load",
                        subtitle = if (visibleFailures.isEmpty()) {
                            "Nothing is saved on the sites you are connected to."
                        } else {
                            "Check the messages above, then refresh."
                        },
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().testTag("bookmarks_list"),
                        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                    ) {
                        items(state.items, key = { "${it.site.key}:${it.id}" }) { item ->
                            BookmarkRow(
                                item = item,
                                showSite = state.filter == BookmarkFilter.ALL,
                                onOpenUrl = { onEvent(BookmarksEvent.OpenUrl(item.url)) },
                                onCopyLink = {
                                    clipboard.setText(AnnotatedString(item.url))
                                    Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
                                },
                                onQueue = { onEvent(BookmarksEvent.Queue(item)) },
                                onPluck = { onEvent(BookmarksEvent.Pluck(item)) },
                            )
                        }
                    }
                }
            }
        }

        state.duplicatePrompt?.let { prompt ->
            DuplicatePromptOverlay(
                prompt = prompt,
                onSkip = { onEvent(BookmarksEvent.ConfirmDuplicate(skipDuplicates = true)) },
                onDownloadAll = { onEvent(BookmarksEvent.ConfirmDuplicate(skipDuplicates = false)) },
            )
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
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(OcSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.BookmarkBorder,
                contentDescription = null,
                tint = c.iconMuted,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(OcSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                if (showSite) {
                    Text(
                        text = item.site.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.iconAccent,
                    )
                }
                Text(
                    text = item.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textBase,
                )
                val subtitle = listOfNotNull(
                    item.author,
                    item.durationSeconds?.takeIf { it > 0 }?.let(::durationLabel),
                ).joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                    )
                }
            }
            OcIconButton(
                icon = Icons.Outlined.Link,
                contentDescription = "Copy original link",
                onClick = onCopyLink,
                tint = c.iconMuted,
            )
            OcIconButton(
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Open source URL",
                onClick = onOpenUrl,
                tint = c.iconMuted,
            )
            OcIconButton(
                icon = Icons.Outlined.AddToQueue,
                contentDescription = "Queue",
                onClick = onQueue,
                tint = c.iconMuted,
            )
            OcIconButton(
                icon = Icons.Outlined.Download,
                contentDescription = "Pluck",
                onClick = onPluck,
                tint = c.iconAccent,
            )
        }
    }
}

@Composable
private fun DuplicatePromptOverlay(
    prompt: BookmarkDuplicatePrompt,
    onSkip: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    val c = OcTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(OcSpacing.gutter),
        contentAlignment = Alignment.Center,
    ) {
        OcCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = c.warning.border,
            color = c.warning.bg,
        ) {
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
}

@Composable
private fun EmptyBookmarks(title: String, subtitle: String) {
    val c = OcTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = OcSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(
            imageVector = Icons.Outlined.BookmarkBorder,
            contentDescription = null,
            tint = c.iconMuted,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = c.textBase,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
        )
    }
}

private fun youtubeLists(state: BookmarksState): List<BookmarkList> = state.youtubeLists.ifEmpty {
    listOf(
        BookmarkList("WL", "Watch Later", builtIn = true),
        BookmarkList("LL", "Liked videos", builtIn = true),
    )
}

private fun bookmarkCountLabel(state: BookmarksState): String = when {
    state.loading -> "Loading…"
    state.items.isEmpty() -> "0 saved"
    else -> {
        val sites = state.items.map { it.site.label }.distinct()
        "${state.items.size} saved" +
            if (state.filter == BookmarkFilter.ALL && sites.size > 1) " · ${sites.joinToString()}" else ""
    }
}

private fun durationLabel(totalSeconds: Int): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
