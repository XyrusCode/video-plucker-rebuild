package code.xyrus.ytpluckerrebuild.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.components.VpBrandLockup
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonSize
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButtonVariant
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpContentWidth
import code.xyrus.ytpluckerrebuild.core.ui.components.VpLeadingMark
import code.xyrus.ytpluckerrebuild.core.ui.components.VpPillTone
import code.xyrus.ytpluckerrebuild.core.ui.components.VpStatusPill
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import code.xyrus.ytpluckerrebuild.feature.settings.resources.Res
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_close
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_get_started
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_next
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_1_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_1_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_2_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_2_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_3_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_3_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_4_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_page_4_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_skip
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_step_1
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_step_2
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_step_3
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_step_4
import code.xyrus.ytpluckerrebuild.feature.settings.resources.walkthrough_step_of
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private data class WalkthroughPage(
    val step: String,
    val title: String,
    val body: String,
    val icon: ImageVector,
)

@Composable
fun WalkthroughScreen(
    onFinish: () -> Unit,
    reviewMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    val pages = listOf(
        WalkthroughPage(
            step = stringResource(Res.string.walkthrough_step_1),
            title = stringResource(Res.string.walkthrough_page_1_title),
            body = stringResource(Res.string.walkthrough_page_1_body),
            icon = Icons.Outlined.PlayArrow,
        ),
        WalkthroughPage(
            step = stringResource(Res.string.walkthrough_step_2),
            title = stringResource(Res.string.walkthrough_page_2_title),
            body = stringResource(Res.string.walkthrough_page_2_body),
            icon = Icons.Outlined.Language,
        ),
        WalkthroughPage(
            step = stringResource(Res.string.walkthrough_step_3),
            title = stringResource(Res.string.walkthrough_page_3_title),
            body = stringResource(Res.string.walkthrough_page_3_body),
            icon = Icons.Outlined.History,
        ),
        WalkthroughPage(
            step = stringResource(Res.string.walkthrough_step_4),
            title = stringResource(Res.string.walkthrough_page_4_title),
            body = stringResource(Res.string.walkthrough_page_4_body),
            icon = Icons.Outlined.CheckCircle,
        ),
    )
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val stepDescription = stringResource(Res.string.walkthrough_step_of, pagerState.currentPage + 1, pages.size)

    Scaffold(
        modifier = modifier,
        containerColor = c.canvas,
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(VpSpacing.gutter),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VpBrandLockup(modifier = Modifier.weight(1f))
                VpButton(
                    text = if (reviewMode) {
                        stringResource(Res.string.walkthrough_close)
                    } else {
                        stringResource(Res.string.walkthrough_skip)
                    },
                    onClick = onFinish,
                    variant = VpButtonVariant.Ghost,
                    size = VpButtonSize.Compact,
                    testTag = "walkthrough_skip",
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
            ) { index ->
                val page = pages[index]
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(VpSpacing.lg),
                ) {
                    Spacer(Modifier.weight(1f))
                    VpContentWidth {
                        VpCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(VpSpacing.xl),
                                verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
                                ) {
                                    VpLeadingMark(color = c.accent, icon = page.icon)
                                    VpStatusPill(text = page.step, tone = VpPillTone.Primary)
                                }
                                Text(
                                    page.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = c.textPrimary,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(
                                    page.body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    VpContentWidth {
                        VpButton(
                            text = when {
                                index < pages.lastIndex -> stringResource(Res.string.walkthrough_next)
                                reviewMode -> stringResource(Res.string.walkthrough_close)
                                else -> stringResource(Res.string.walkthrough_get_started)
                            },
                            onClick = {
                                if (index < pages.lastIndex) {
                                    scope.launch { pagerState.animateScrollToPage(index + 1) }
                                } else {
                                    onFinish()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = if (index == pages.lastIndex) "walkthrough_finish" else "walkthrough_next",
                        )
                    }
                }
            }

            Spacer(Modifier.height(VpSpacing.md))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = stepDescription },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(pages.size) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = VpSpacing.xs)
                            .size(width = if (selected) 20.dp else 6.dp, height = 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) c.accent else c.border),
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun WalkthroughScreenPreview() {
    VpTheme(darkTheme = false) {
        WalkthroughScreen(onFinish = {}, reviewMode = true)
    }
}
