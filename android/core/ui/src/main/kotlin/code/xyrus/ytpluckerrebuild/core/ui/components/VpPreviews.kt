package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

@Preview
@Composable
private fun VpTransferRowPreview() {
    VpTheme(darkTheme = true) {
        VpCard(modifier = Modifier.fillMaxWidth().padding(VpSpacing.lg)) {
            Row(
                modifier = Modifier.padding(VpSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                VpThumbnail(accent = VpTheme.colors.downloading.fg)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Algebra basics in 12 minutes", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "YouTube · 84 MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = VpTheme.colors.textSecondary,
                    )
                    Spacer(Modifier.height(VpSpacing.sm))
                    VpProgressBar(progress = 0.62f)
                    Spacer(Modifier.height(VpSpacing.xs))
                    Row(horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm)) {
                        Text("62%", style = VpTheme.type.metricSmall)
                        Text("1.8 MB/s", style = VpTheme.type.metricSmall, color = VpTheme.colors.textSecondary)
                        Text("ETA 0:42", style = VpTheme.type.metricSmall, color = VpTheme.colors.textSecondary)
                    }
                }
                VpBadge("Running", VpTheme.colors.downloading, icon = Icons.Outlined.Download)
            }
        }
    }
}

@Preview
@Composable
private fun VpActionsPreview() {
    VpTheme(darkTheme = true) {
        Row(
            modifier = Modifier.padding(VpSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VpButton("Start", onClick = {})
            VpButton("Pause", onClick = {}, variant = VpButtonVariant.Secondary, leadingIcon = Icons.Outlined.Pause)
            VpButton("Later", onClick = {}, variant = VpButtonVariant.Ghost)
        }
    }
}

@Preview
@Composable
private fun VpFiltersPreview() {
    VpTheme(darkTheme = false) {
        Column {
            VpFilterRow(
                filters = listOf(
                    VpFilter("all", "All", 6),
                    VpFilter("active", "Active", 2),
                    VpFilter("queued", "Queued"),
                    VpFilter("done", "Completed"),
                ),
                selected = "active",
                onSelect = {},
            )
            Spacer(Modifier.height(VpSpacing.md))
            VpBadge("Paused", VpTheme.colors.paused)
        }
    }
}

@Preview
@Composable
private fun VpBrandPreview() {
    VpTheme(darkTheme = true) {
        Column(modifier = Modifier.padding(VpSpacing.lg), verticalArrangement = Arrangement.spacedBy(VpSpacing.md)) {
            VpBrandLockup(version = "v0.4")
            Row(horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm)) {
                VpStatusPill("Transfer hub", tone = VpPillTone.Secondary)
                VpStatusPill("2 in queue", tone = VpPillTone.Tertiary)
                VpStatusPill("Failed", tone = VpPillTone.Danger)
            }
        }
    }
}
