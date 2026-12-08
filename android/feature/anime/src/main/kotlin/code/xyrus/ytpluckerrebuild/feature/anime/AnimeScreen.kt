package code.xyrus.ytpluckerrebuild.feature.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSearchResult
import code.xyrus.ytpluckerrebuild.core.data.anime.AnimeSite
import code.xyrus.ytpluckerrebuild.core.data.anime.Episode
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpEmptyState
import code.xyrus.ytpluckerrebuild.core.ui.components.VpErrorState
import code.xyrus.ytpluckerrebuild.core.ui.components.VpFilterChip
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpLoadingState
import code.xyrus.ytpluckerrebuild.core.ui.components.VpPillTone
import code.xyrus.ytpluckerrebuild.core.ui.components.VpSectionHeader
import code.xyrus.ytpluckerrebuild.core.ui.components.VpStatusPill
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTextField
import code.xyrus.ytpluckerrebuild.core.ui.components.VpThumbnail
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

@Composable
fun AnimeScreen(
    state: AnimeState,
    onEvent: (AnimeEvent) -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            VpTopBar(
                title = if (state.showDetail) {
                    state.selectedResult?.title.orEmpty()
                } else {
                    stringResource(R.string.anime_title)
                },
                subtitle = if (state.showDetail) null else stringResource(R.string.anime_subtitle),
                leading = {
                    VpIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.anime_back),
                        onClick = {
                            if (state.showDetail) onEvent(AnimeEvent.Back) else onBack()
                        },
                        tint = VpTheme.colors.iconMuted,
                        testTag = "anime_back",
                    )
                },
            )
            if (state.showDetail) {
                DetailContent(state = state, onEvent = onEvent)
            } else {
                SearchPane(state = state, onEvent = onEvent)
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchPane(
    state: AnimeState,
    onEvent: (AnimeEvent) -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = VpSpacing.gutter)) {
        Spacer(Modifier.height(VpSpacing.md))
        VpCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(VpSpacing.md),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                VpTextField(
                    value = state.query,
                    onValueChange = { onEvent(AnimeEvent.QueryChanged(it)) },
                    label = stringResource(R.string.anime_search_label),
                    placeholder = stringResource(R.string.anime_search_placeholder, state.selectedSource.label),
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onEvent(AnimeEvent.Search) }),
                    modifier = Modifier.fillMaxWidth().testTag("anime_search_input"),
                )
                SourceRow(
                    sources = state.sources,
                    selected = state.selectedSource,
                    onSelect = { onEvent(AnimeEvent.SelectSource(it)) },
                )
            }
        }
        Spacer(Modifier.height(VpSpacing.sm))
        SearchContent(state = state, onEvent = onEvent)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceRow(
    sources: List<AnimeSite>,
    selected: AnimeSite,
    onSelect: (AnimeSite) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(VpSpacing.xs)) {
        Text(
            text = stringResource(R.string.anime_source),
            style = VpTheme.type.overline,
            color = VpTheme.colors.textTertiary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
        ) {
            sources.forEach { source ->
                val enabled = source != AnimeSite.ALLANIME
                VpFilterChip(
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
    val c = VpTheme.colors
    when {
        state.isSearching -> VpLoadingState(modifier = Modifier.fillMaxWidth())
        state.searchError != null -> VpErrorState(
            title = stringResource(R.string.anime_search_failed),
            message = state.searchError,
            onRetry = { onEvent(AnimeEvent.Search) },
        )
        state.results.isEmpty() && state.query.isNotBlank() -> VpEmptyState(
            icon = Icons.Outlined.Search,
            title = stringResource(R.string.anime_no_results, state.query),
            modifier = Modifier.fillMaxWidth(),
        )
        state.results.isEmpty() -> VpEmptyState(
            icon = Icons.Outlined.Movie,
            title = stringResource(R.string.anime_find_title),
            message = stringResource(R.string.anime_find_body),
            modifier = Modifier.fillMaxWidth(),
        )
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = VpSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
        ) {
            item(key = "count") {
                Text(
                    text = stringResource(R.string.anime_results_on, state.results.size, state.selectedSource.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
            itemsIndexed(state.results, key = { _, result -> "${result.site.id}:${result.id}" }) { _, result ->
                SearchResultRow(result = result, onClick = { onEvent(AnimeEvent.SelectAnime(result)) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchResultRow(
    result: AnimeSearchResult,
    onClick: () -> Unit,
) {
    val c = VpTheme.colors
    VpCard(
        modifier = Modifier.fillMaxWidth().testTag("anime_result_${result.id}"),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(VpSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
        ) {
            VpThumbnail(
                size = 56.dp,
                accent = c.accent,
                icon = Icons.Outlined.Movie,
                imageUrl = result.poster,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
            ) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                ) {
                    VpStatusPill(text = result.site.label, tone = VpPillTone.Primary)
                    if (result.kind.isNotBlank()) {
                        VpStatusPill(
                            text = result.kind.replaceFirstChar { it.uppercase() },
                            tone = VpPillTone.Tertiary,
                        )
                    }
                }
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.iconMuted)
        }
    }
}

@Composable
private fun DetailContent(
    state: AnimeState,
    onEvent: (AnimeEvent) -> Unit,
) {
    val c = VpTheme.colors
    when {
        state.isLoadingDetail -> VpLoadingState(modifier = Modifier.fillMaxWidth())
        state.detailError != null -> VpErrorState(
            title = stringResource(R.string.anime_detail_failed),
            message = state.detailError,
            onRetry = { onEvent(AnimeEvent.Back) },
            retryLabel = stringResource(R.string.anime_back),
        )
        else -> {
            val seasons = state.detail?.seasons.orEmpty()
            val showSeasonHeaders = seasons.size > 1
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = VpSpacing.sm, bottom = VpSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
            ) {
                item(key = "detail-hero") {
                    DetailHero(
                        title = state.detail?.title ?: state.selectedResult?.title.orEmpty(),
                        poster = state.selectedResult?.poster,
                        siteLabel = state.selectedResult?.let { it.site.label },
                        kind = state.detail?.kind ?: state.selectedResult?.kind,
                    )
                }
                item(key = "episodes-count") {
                    Text(
                        text = stringResource(R.string.anime_episodes_count, state.episodes.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        modifier = Modifier.padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.sm),
                    )
                }
                state.actionError?.let { error ->
                    item(key = "action-error") {
                        VpCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter),
                            color = c.danger.bg,
                            borderColor = c.danger.border,
                        ) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.danger.fg,
                                modifier = Modifier.padding(VpSpacing.md),
                            )
                        }
                    }
                }
                var offset = 0
                seasons.forEach { season ->
                    val seasonOffset = offset
                    if (showSeasonHeaders) {
                        item(key = "season-${season.number}") {
                            VpSectionHeader(title = stringResource(R.string.anime_season, season.number))
                        }
                    }
                    itemsIndexed(
                        items = season.episodes,
                        key = { index, episode -> "${season.number}-${episode.id}-$index" },
                    ) { index, episode ->
                        EpisodeRow(
                            episode = episode,
                            resolving = state.resolvingEpisodeIndex == seasonOffset + index,
                            onDownload = { onEvent(AnimeEvent.DownloadEpisode(seasonOffset + index)) },
                        )
                    }
                    offset += season.episodes.size
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHero(
    title: String,
    poster: String?,
    siteLabel: String?,
    kind: String?,
) {
    val c = VpTheme.colors
    VpCard(modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(VpSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
        ) {
            VpThumbnail(
                size = 96.dp,
                accent = c.accent,
                icon = Icons.Outlined.Movie,
                imageUrl = poster,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.sm),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
                ) {
                    siteLabel?.takeIf { it.isNotBlank() }?.let {
                        VpStatusPill(text = it, tone = VpPillTone.Primary)
                    }
                    kind?.takeIf { it.isNotBlank() }?.let {
                        VpStatusPill(
                            text = it.replaceFirstChar { ch -> ch.uppercase() },
                            tone = VpPillTone.Tertiary,
                        )
                    }
                }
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
    val c = VpTheme.colors
    VpCard(modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = VpSpacing.md, vertical = VpSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 32.dp, minHeight = 32.dp)
                    .background(c.surfaceSunken, RoundedCornerShape(VpRadius.sm))
                    .border(
                        1.dp,
                        if (resolving) c.accent else c.borderStrong,
                        RoundedCornerShape(VpRadius.sm),
                    )
                    .padding(horizontal = VpSpacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = episode.number,
                    style = VpTheme.type.monoSmall,
                    color = if (resolving) c.accent else c.textSecondary,
                    maxLines = 1,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.anime_episode, episode.number),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                episode.title?.takeIf { it.isNotBlank() }?.let { title ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (resolving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = c.accent,
                    strokeWidth = 2.dp,
                )
            } else {
                VpIconButton(
                    icon = Icons.Outlined.Download,
                    contentDescription = stringResource(R.string.anime_download_episode, episode.number),
                    onClick = onDownload,
                    tint = c.accent,
                    testTag = "anime_download_${episode.number}",
                )
            }
        }
    }
}
