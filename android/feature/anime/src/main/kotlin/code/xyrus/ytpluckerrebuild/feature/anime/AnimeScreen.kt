package code.xyrus.ytpluckerrebuild.feature.anime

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSearchResult
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSite
import code.xyrus.ytpluckerrebuild.core.data.anime.Episode
import code.xyrus.ytpluckerrebuild.core.ui.components.OcBadge
import code.xyrus.ytpluckerrebuild.core.ui.components.OcCard
import code.xyrus.ytpluckerrebuild.core.ui.components.OcChip
import code.xyrus.ytpluckerrebuild.core.ui.components.OcIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.OcTextField
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.OcTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeScreen(
    state: AnimeState,
    onEvent: (AnimeEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = OcSpacing.gutter),
    ) {
        Spacer(Modifier.height(OcSpacing.sm))
        if (state.showDetail) {
            DetailHeader(
                title = state.selectedResult?.title.orEmpty(),
                onBack = { onEvent(AnimeEvent.Back) },
            )
            DetailContent(state = state, onEvent = onEvent)
        } else {
            SearchHeader(onBack = onBack)
            Spacer(Modifier.height(OcSpacing.md))
            SourceRow(
                sources = state.sources,
                selected = state.selectedSource,
                onSelect = { onEvent(AnimeEvent.SelectSource(it)) },
            )
            Spacer(Modifier.height(OcSpacing.md))
            OcTextField(
                value = state.query,
                onValueChange = { onEvent(AnimeEvent.QueryChanged(it)) },
                label = "Search anime",
                placeholder = "Search ${state.selectedSource.label}...",
                trailingIcon = {
                    OcIconButton(
                        icon = Icons.Outlined.Search,
                        contentDescription = "Search",
                        onClick = { onEvent(AnimeEvent.Search) },
                        tint = c.iconMuted,
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("anime_search_input"),
            )
            Spacer(Modifier.height(OcSpacing.md))
            SearchContent(state = state, onEvent = onEvent)
        }
        SnackbarHost(hostState = snackbarHostState)
    }
}

@Composable
private fun SearchHeader(onBack: () -> Unit) {
    val c = OcTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        OcIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            tint = c.iconBase,
        )
        Spacer(Modifier.width(OcSpacing.xs))
        Column {
            Text(
                text = "Anime",
                style = MaterialTheme.typography.headlineSmall,
                color = c.textBase,
            )
            Text(
                text = "Search a source and download episodes",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textMuted,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceRow(
    sources: List<AnimeSite>,
    selected: AnimeSite,
    onSelect: (AnimeSite) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Text(
            text = "Source",
            style = MaterialTheme.typography.labelMedium,
            color = OcTheme.colors.textMuted,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            sources.forEach { source ->
                val enabled = source != AnimeSite.ALL_ANIME
                OcChip(
                    text = source.label,
                    onClick = { if (enabled) onSelect(source) },
                    selected = source == selected,
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun SearchContent(
    state: AnimeState,
    onEvent: (AnimeEvent) -> Unit,
) {
    val c = OcTheme.colors
    when {
        state.isSearching -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(OcSpacing.lg),
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = c.bgAccent, strokeWidth = 2.dp)
            }
        }
        state.searchError != null -> {
            OcCard(modifier = Modifier.fillMaxWidth(), borderColor = c.danger.border, color = c.danger.bg) {
                Text(
                    text = state.searchError,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger.fg,
                    modifier = Modifier.padding(OcSpacing.md),
                )
            }
        }
        state.results.isEmpty() && state.query.isNotBlank() && !state.isSearching -> {
            Text(
                text = "No results yet. Tap search to look up \"${state.query}\".",
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
            )
        }
        else -> {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.results.isNotEmpty()) {
                    item {
                        Text(
                            text = "${state.results.size} results",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                        )
                    }
                }
                items(state.results, key = { "${it.site.id}:${it.id}" }) { result ->
                    SearchResultRow(result = result, onClick = { onEvent(AnimeEvent.SelectAnime(result)) })
                }
                item { Spacer(Modifier.height(OcSpacing.xl)) }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    result: AnimeSearchResult,
    onClick: () -> Unit,
) {
    val c = OcTheme.colors
    OcCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(OcSpacing.md)) {
            Text(
                text = result.title,
                style = MaterialTheme.typography.bodyLarge,
                color = c.textBase,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (result.kind.isNotBlank()) {
                Spacer(Modifier.height(OcSpacing.xs))
                OcBadge(text = result.kind.replaceFirstChar { ch -> ch.uppercase() }, colors = c.info)
            }
        }
    }
}

@Composable
private fun DetailHeader(
    title: String,
    onBack: () -> Unit,
) {
    val c = OcTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OcIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            tint = c.iconBase,
        )
        Spacer(Modifier.width(OcSpacing.xs))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.textBase,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DetailContent(
    state: AnimeState,
    onEvent: (AnimeEvent) -> Unit,
) {
    val c = OcTheme.colors
    when {
        state.isLoadingDetail -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(OcSpacing.lg),
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = c.bgAccent, strokeWidth = 2.dp)
            }
        }
        state.detailError != null -> {
            OcCard(modifier = Modifier.fillMaxWidth(), borderColor = c.danger.border, color = c.danger.bg) {
                Text(
                    text = state.detailError,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger.fg,
                    modifier = Modifier.padding(OcSpacing.md),
                )
            }
        }
        else -> {
            val episodes = state.episodes
            Text(
                text = "${episodes.size} episodes · tap download to save",
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(vertical = OcSpacing.sm),
            )
            state.actionError?.let { err ->
                OcCard(modifier = Modifier.fillMaxWidth(), borderColor = c.danger.border, color = c.danger.bg) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.danger.fg,
                        modifier = Modifier.padding(OcSpacing.md),
                    )
                }
                Spacer(Modifier.height(OcSpacing.sm))
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(episodes, key = { index, ep -> "${ep.id}-$index" }) { index, episode ->
                    EpisodeRow(
                        episode = episode,
                        resolving = state.resolvingEpisodeIndex == index,
                        onDownload = { onEvent(AnimeEvent.DownloadEpisode(index)) },
                    )
                    HorizontalDivider(color = c.borderBase)
                }
                item { Spacer(Modifier.height(OcSpacing.xl)) }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    resolving: Boolean,
    onDownload: () -> Unit,
) {
    val c = OcTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Episode ${episode.number}",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textBase,
            )
            episode.title?.takeIf { it.isNotBlank() }?.let { title ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(OcSpacing.sm))
        if (resolving) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = c.bgAccent,
                strokeWidth = 2.dp,
            )
        } else {
            OcIconButton(
                icon = Icons.Outlined.Download,
                contentDescription = "Download episode ${episode.number}",
                onClick = onDownload,
                tint = c.iconBase,
            )
        }
    }
}
