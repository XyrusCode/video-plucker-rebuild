package code.xyrus.ytpluckerrebuild.feature.history

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.data.history.HistoryStore
import code.xyrus.ytpluckerrebuild.core.ui.components.OcCard
import code.xyrus.ytpluckerrebuild.core.ui.components.OcIconButton
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    state: HistoryState,
    onEvent: (HistoryEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val context = LocalContext.current

    Column(
        modifier = modifier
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
                    text = "History",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textBase,
                )
                Text(
                    text = when {
                        state.loading -> "Loading downloads"
                        state.items.isEmpty() -> "No downloads yet"
                        else -> "${state.items.size} ${if (state.items.size == 1) "download" else "downloads"} logged"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
            }
            if (state.items.isNotEmpty()) {
                OcIconButton(
                    icon = Icons.Outlined.Delete,
                    contentDescription = "Clear history",
                    onClick = { onEvent(HistoryEvent.RequestClear) },
                    tint = c.iconMuted,
                )
            }
        }

        Spacer(Modifier.height(OcSpacing.md))

        if (!state.loading && state.items.isEmpty()) {
            EmptyHistory(modifier = Modifier.fillMaxWidth().padding(top = OcSpacing.xl))
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("history_list"),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            items(state.items, key = { it.entry.id }) { item ->
                HistoryRow(
                    item = item,
                    onOpen = item.file?.let { file ->
                        {
                            runCatching { context.startActivity(HistoryStore.openIntent(file)) }
                                .onFailure { e ->
                                    val msg = if (e is ActivityNotFoundException) {
                                        "No app can open this file type"
                                    } else {
                                        "Couldn't open file"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    onShare = item.file?.let { file ->
                        {
                            runCatching { context.startActivity(HistoryStore.shareIntent(file)) }
                                .onFailure { e ->
                                    val msg = if (e is ActivityNotFoundException) {
                                        "No app can share this file"
                                    } else {
                                        "Couldn't share file"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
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

    if (state.showClearConfirm) {
        AlertDialog(
            onDismissRequest = { onEvent(HistoryEvent.DismissClear) },
            title = { Text("Clear history?") },
            text = { Text("This removes the download log from this device.") },
            confirmButton = {
                TextButton(onClick = { onEvent(HistoryEvent.Clear) }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(HistoryEvent.DismissClear) }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun EmptyHistory(modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            tint = c.iconMuted,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = "No downloads yet",
            style = MaterialTheme.typography.titleSmall,
            color = c.textBase,
        )
        Text(
            text = "Finished and failed downloads land here, so you can pluck any of them again.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
        )
    }
}

@Composable
private fun HistoryRow(
    item: HistoryItem,
    onOpen: (() -> Unit)?,
    onShare: (() -> Unit)?,
    onPluckAgain: (() -> Unit)?,
    onOpenSourceUrl: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    val c = OcTheme.colors
    val entry = item.entry
    val audio = entry.fileName?.endsWith(".mp3", ignoreCase = true) == true ||
        entry.fileName?.endsWith(".m4a", ignoreCase = true) == true ||
        entry.fileName?.endsWith(".opus", ignoreCase = true) == true
    val statusColors = if (item.isCompleted) c.success else c.danger
    val icon = if (audio) Icons.Outlined.MusicNote else Icons.Outlined.Movie

    OcCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(OcSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = if (item.isCompleted) "Completed" else "Failed",
                tint = statusColors.fg,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(OcSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textBase,
                )
                val detail = listOfNotNull<String>(
                    entry.platform.takeIf { it.isNotBlank() },
                    if (item.isCompleted) "Completed" else "Failed",
                    if (!item.isCompleted) entry.failureKind?.takeIf { it.isNotBlank() } else null,
                    formatSize(entry.sizeBytes).takeIf { item.isCompleted },
                    formatDate(entry.downloadedAt),
                ).joinToString(" · ")
                Text(
                    text = detail,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
            if (onPluckAgain != null) {
                OcIconButton(
                    icon = Icons.Outlined.Download,
                    contentDescription = "Pluck again",
                    onClick = onPluckAgain,
                    tint = c.iconMuted,
                )
            }
            if (onOpenSourceUrl != null) {
                OcIconButton(
                    icon = Icons.Outlined.Link,
                    contentDescription = "Open source link",
                    onClick = onOpenSourceUrl,
                    tint = c.iconMuted,
                )
            }
            if (onShare != null) {
                OcIconButton(
                    icon = Icons.Outlined.Share,
                    contentDescription = "Share ${entry.title}",
                    onClick = onShare,
                    tint = c.iconMuted,
                )
            }
            if (onOpen != null) {
                OcIconButton(
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = "Open file",
                    onClick = onOpen,
                    tint = c.iconMuted,
                )
            }
            OcIconButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = "Remove from history",
                onClick = onRemove,
                tint = c.iconMuted,
            )
        }
    }
}

private fun formatSize(bytes: Long?): String? {
    if (bytes == null || bytes <= 0) return null
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) String.format(Locale.US, "%.2f GB", mb / 1024)
    else String.format(Locale.US, "%.1f MB", mb)
}

private fun formatDate(epochMs: Long): String? {
    if (epochMs <= 0) return null
    return runCatching {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochMs))
    }.getOrNull()
}
