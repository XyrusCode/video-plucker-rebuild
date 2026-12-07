package code.xyrus.ytpluckerrebuild.feature.history

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.components.VpBadge
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpConfirmDialog
import code.xyrus.ytpluckerrebuild.core.ui.components.VpEmptyState
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSearchField
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSkeleton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpThumbnail
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun HistoryScreen(
    state: HistoryState,
    onEvent: (HistoryEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }

    val visible = remember(state.items, query) {
        if (query.isBlank()) {
            state.items
        } else {
            state.items.filter { item ->
                item.entry.title.contains(query, ignoreCase = true) ||
                    item.entry.platform.contains(query, ignoreCase = true)
            }
        }
    }
    val groups = remember(visible) { groupByDay(visible) }

    Column(modifier.fillMaxSize()) {
        VpTopBar(
            title = if (selectionMode) {
                stringResource(R.string.files_selected, selected.size)
            } else {
                stringResource(R.string.files_title)
            },
            subtitle = if (selectionMode) {
                null
            } else {
                pluralStringResource(R.plurals.files_count, state.items.size, state.items.size)
            },
            leading = {
                VpIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.files_back),
                    onClick = {
                        if (selectionMode) {
                            selectionMode = false
                            selected = emptySet()
                        } else {
                            onBack()
                        }
                    },
                    tint = c.iconMuted,
                    testTag = "history_back",
                )
            },
            actions = {
                if (state.items.isNotEmpty()) {
                    if (selectionMode) {
                        VpIconButton(
                            icon = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.files_delete_selected),
                            onClick = {
                                selected.forEach { onEvent(HistoryEvent.Remove(it)) }
                                selected = emptySet()
                                selectionMode = false
                            },
                            enabled = selected.isNotEmpty(),
                            tint = c.danger.fg,
                            testTag = "history_delete_selected",
                        )
                    } else {
                        VpIconButton(
                            icon = Icons.Outlined.Checklist,
                            contentDescription = stringResource(R.string.files_select),
                            onClick = { selectionMode = true },
                            tint = c.iconMuted,
                            testTag = "history_select",
                        )
                        VpIconButton(
                            icon = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.files_clear),
                            onClick = { onEvent(HistoryEvent.RequestClear) },
                            tint = c.iconMuted,
                            testTag = "history_clear",
                        )
                    }
                }
            },
        )

        if (state.items.isNotEmpty()) {
            VpSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.files_search_placeholder),
                modifier = Modifier
                    .padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.sm)
                    .testTag("history_search"),
            )
        }

        when {
            state.loading && state.items.isEmpty() -> FilesSkeleton()
            state.items.isEmpty() -> VpEmptyState(
                icon = Icons.Outlined.History,
                title = stringResource(R.string.files_empty_title),
                message = stringResource(R.string.files_empty_body),
                modifier = Modifier.fillMaxWidth(),
            )
            visible.isEmpty() -> VpEmptyState(
                icon = Icons.Outlined.Search,
                title = stringResource(R.string.files_no_matches),
                modifier = Modifier.fillMaxWidth(),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("history_list"),
                contentPadding = PaddingValues(bottom = VpSpacing.xxl),
            ) {
                groups.forEach { (date, entries) ->
                    item(key = "day-$date") {
                        VpSectionHeader(title = dayLabel(date))
                    }
                    items(entries, key = { it.entry.id }) { item ->
                        FileRow(
                            item = item,
                            selectionMode = selectionMode,
                            selected = item.entry.id in selected,
                            onToggleSelect = {
                                selected = if (item.entry.id in selected) {
                                    selected - item.entry.id
                                } else {
                                    selected + item.entry.id
                                }
                            },
                            onOpen = item.file?.let { file ->
                                {
                                    runCatching { context.startActivity(HistoryStore.openIntent(file)) }
                                        .onFailure {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.files_open_failed),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                }
                            },
                            onShare = item.file?.let { file ->
                                {
                                    runCatching { context.startActivity(HistoryStore.shareIntent(file)) }
                                        .onFailure {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.files_share_failed),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                }
                            },
                            onPluckAgain = if (item.canPluckAgain) {
                                { onEvent(HistoryEvent.PluckAgain(item)) }
                            } else {
                                null
                            },
                            onOpenSourceUrl = item.entry.url?.let { url ->
                                { onEvent(HistoryEvent.OpenSourceUrl(url)) }
                            },
                            onRemove = { onEvent(HistoryEvent.Remove(item.entry.id)) },
                        )
                    }
                }
            }
        }
    }

    if (state.showClearConfirm) {
        VpConfirmDialog(
            title = stringResource(R.string.files_clear_title),
            text = stringResource(R.string.files_clear_body),
            confirmLabel = stringResource(R.string.files_clear_confirm),
            onConfirm = { onEvent(HistoryEvent.Clear) },
            onDismiss = { onEvent(HistoryEvent.DismissClear) },
            destructive = true,
            testTagPrefix = "history_clear",
        )
    }
}

@Composable
private fun FilesSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.md),
        verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
    ) {
        repeat(6) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VpSkeleton(Modifier.size(44.dp))
                Spacer(Modifier.width(VpSpacing.md))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(VpSpacing.sm)) {
                    VpSkeleton(Modifier.fillMaxWidth(0.7f).height(14.dp))
                    VpSkeleton(Modifier.fillMaxWidth(0.4f).height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun FileRow(
    item: HistoryItem,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onPluckAgain: (() -> Unit)?,
    onOpenSourceUrl: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    val c = VpTheme.colors
    val entry = item.entry
    val audio = entry.fileName?.endsWith(".mp3", ignoreCase = true) == true ||
        entry.fileName?.endsWith(".m4a", ignoreCase = true) == true ||
        entry.fileName?.endsWith(".opus", ignoreCase = true) == true
    val statusColors = if (item.isCompleted) c.completed else c.failed
    var menu by remember { mutableStateOf(false) }

    VpCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.xs)
            .testTag("history_row_${entry.id}"),
        onClick = {
            if (selectionMode) onToggleSelect() else onOpen?.invoke()
        },
        borderColor = if (selected) c.accent else c.border,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(VpSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
                Spacer(Modifier.width(VpSpacing.xs))
            } else {
                VpThumbnail(
                    size = 44.dp,
                    accent = statusColors.fg,
                    icon = if (audio) Icons.Outlined.MusicNote else Icons.Outlined.Movie,
                )
                Spacer(Modifier.width(VpSpacing.md))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                )
                Spacer(Modifier.height(VpSpacing.xxs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = listOfNotNull(
                            entry.platform.takeIf { it.isNotBlank() },
                            formatSize(entry.sizeBytes).takeIf { item.isCompleted },
                        ).joinToString(" · "),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(VpSpacing.sm))
                    VpBadge(
                        text = if (item.isCompleted) {
                            stringResource(R.string.files_completed)
                        } else {
                            stringResource(R.string.files_failed)
                        },
                        colors = statusColors,
                    )
                }
            }
            if (!selectionMode) {
                Box {
                    VpIconButton(
                        icon = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.files_more),
                        onClick = { menu = true },
                        tint = c.iconMuted,
                        testTag = "history_more_${entry.id}",
                    )
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (onOpen != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.files_open)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onOpen()
                                },
                            )
                        }
                        if (onShare != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.files_share, entry.title)) },
                                leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onShare()
                                },
                            )
                        }
                        if (onPluckAgain != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.files_pluck_again)) },
                                leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onPluckAgain()
                                },
                            )
                        }
                        if (onOpenSourceUrl != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.files_source)) },
                                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                                onClick = {
                                    menu = false
                                    onOpenSourceUrl()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_remove), color = c.danger.fg) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = c.danger.fg) },
                            onClick = {
                                menu = false
                                onRemove()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.files_today)
        today.minusDays(1) -> stringResource(R.string.files_yesterday)
        else -> date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
}

private fun groupByDay(items: List<HistoryItem>): List<Pair<LocalDate, List<HistoryItem>>> =
    items
        .groupBy { Instant.ofEpochMilli(it.entry.downloadedAt).atZone(ZoneId.systemDefault()).toLocalDate() }
        .toSortedMap(compareByDescending { it })
        .map { (date, entries) -> date to entries }

private fun formatSize(bytes: Long?): String? {
    if (bytes == null || bytes <= 0) return null
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) String.format(Locale.US, "%.2f GB", mb / 1024) else String.format(Locale.US, "%.1f MB", mb)
}
