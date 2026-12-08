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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import kotlinx.coroutines.launch
private data class WalkthroughPage(val step: String, val title: String, val body: String)

private val pages = listOf(
    WalkthroughPage(
        step = "01",
        title = "Pluck videos & images",
        body = "Paste any supported link, pick a quality, and download it straight to your device.",
    ),
    WalkthroughPage(
        step = "02",
        title = "Browse & pluck in-app",
        body = "Open the built-in browser to explore supported sites, then grab the video that's playing.",
    ),
    WalkthroughPage(
        step = "03",
        title = "History & sharing",
        body = "Finished downloads land in History, ready to watch or share. Send any link from other apps into Video Plucker.",
    ),
    WalkthroughPage(
        step = "04",
        title = "You're ready",
        body = "Use Settings to manage cookies, backups, updates, and beta features whenever you need them.",
    ),
)

@Composable
fun WalkthroughScreen(
    onFinish: () -> Unit,
    reviewMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    Scaffold(
        modifier = modifier,
        containerColor = VpTheme.colors.canvas,
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(VpSpacing.gutter),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onFinish) {
                    Text(if (reviewMode) "Close" else "Skip", color = VpTheme.colors.textSecondary)
                }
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
                    VpCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(VpSpacing.xl),
                            verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
                        ) {
                            StepBadge(page.step)
                            Text(
                                page.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = VpTheme.colors.textPrimary,
                            )
                            Text(
                                page.body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = VpTheme.colors.textSecondary,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (index < pages.lastIndex) {
                        VpButton(
                            text = "Next",
                            onClick = { scope.launch { pagerState.animateScrollToPage(index + 1) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        VpButton(
                            text = if (reviewMode) "Close" else "Get started",
                            onClick = onFinish,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(VpSpacing.md))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(pages.size) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = VpSpacing.xs)
                            .size(if (selected) 10.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) VpTheme.colors.accent else VpTheme.colors.border),
                    )
                }
            }
        }
    }
}

@Composable
private fun StepBadge(step: String) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(VpTheme.colors.accent),
        contentAlignment = Alignment.Center,
    ) {
        Text(step, color = VpTheme.colors.textOnAccent, fontWeight = FontWeight.Bold)
    }
}
