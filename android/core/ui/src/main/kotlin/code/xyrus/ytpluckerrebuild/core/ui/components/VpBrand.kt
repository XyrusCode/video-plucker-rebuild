package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/** Brand lockup: cobalt download tile, wordmark and an optional version chip. */
@Composable
fun VpBrandLockup(
    modifier: Modifier = Modifier,
    title: String = "Video Plucker",
    version: String? = null,
) {
    val c = VpTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(c.accent, RoundedCornerShape(VpRadius.lg)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Download,
                contentDescription = null,
                tint = c.textOnAccent,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (version != null) {
            Text(
                text = version,
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
                maxLines = 1,
                modifier = Modifier
                    .background(c.surfaceRaised, RoundedCornerShape(VpRadius.md))
                    .border(1.dp, c.borderStrong, RoundedCornerShape(VpRadius.md))
                    .padding(horizontal = VpSpacing.sm, vertical = 1.dp),
            )
        }
    }
}

/** Tones for a small status pill; each maps to a semantic container pair. */
enum class VpPillTone { Primary, Secondary, Tertiary, Danger, Neutral }

/** Small labelled pill, e.g. "Transfer hub", "3 bookmarks", "2 in queue". */
@Composable
fun VpStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: VpPillTone = VpPillTone.Neutral,
    icon: ImageVector? = null,
) {
    val c = VpTheme.colors
    val (fg, bg, border) = when (tone) {
        VpPillTone.Primary -> Triple(c.onAccentContainer, c.accentContainer, c.accent.copy(alpha = 0.4f))
        VpPillTone.Secondary -> Triple(c.onSecondaryContainer, c.secondaryContainer, c.secondary.copy(alpha = 0.4f))
        VpPillTone.Tertiary -> Triple(c.onTertiaryContainer, c.tertiaryContainer, c.tertiary.copy(alpha = 0.4f))
        VpPillTone.Danger -> Triple(c.danger.fg, c.danger.bg, c.danger.border)
        VpPillTone.Neutral -> Triple(c.textSecondary, c.surfaceRaised, c.border)
    }
    Row(
        modifier = modifier
            .background(bg, RoundedCornerShape(VpRadius.pill))
            .border(1.dp, border, RoundedCornerShape(VpRadius.pill))
            .padding(horizontal = VpSpacing.sm, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.xs),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
