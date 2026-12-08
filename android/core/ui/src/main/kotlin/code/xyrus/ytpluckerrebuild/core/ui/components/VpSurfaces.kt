package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpStateColors
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/** Bordered Transfer Deck surface. Clickable when [onClick] is provided. */
@Composable
fun VpCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = VpTheme.colors.surface,
    borderColor: Color = VpTheme.colors.border,
    shape: Shape = RoundedCornerShape(VpRadius.card),
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border) {
            Column(content = content)
        }
    } else {
        Surface(modifier = modifier, shape = shape, color = color, border = border) {
            Column(content = content)
        }
    }
}

@Composable
fun VpDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = VpTheme.colors.borderMuted)
}

/** Section overline with an optional trailing action. */
@Composable
fun VpSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = VpSpacing.gutter, vertical = VpSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
    ) {
        Text(
            text = title.uppercase(),
            style = VpTheme.type.overline,
            color = VpTheme.colors.textTertiary,
            modifier = Modifier.weight(1f),
        )
        action?.invoke(this)
    }
}

/** State pill, e.g. Running / Queued / Failed. */
@Composable
fun VpBadge(
    text: String,
    colors: VpStateColors,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(VpRadius.pill))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(VpRadius.pill))
            .padding(horizontal = VpSpacing.sm, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.xs),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = colors.fg, modifier = Modifier.size(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun VpStatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(modifier = modifier.size(size).clip(CircleShape).background(color))
}

/** Shimmering placeholder used while a list loads. */
@Composable
fun VpSkeleton(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(VpRadius.sm),
) {
    val transition = rememberInfiniteTransition(label = "vpSkeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "vpSkeletonAlpha",
    )
    Box(modifier = modifier.clip(shape).alpha(alpha).background(VpTheme.colors.surfaceRaised))
}

/** Centered, width-limited container for large screens. */
@Composable
fun VpContentWidth(
    modifier: Modifier = Modifier,
    maxWidth: Dp = VpSpacing.contentMaxWidth,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth(), content = content)
    }
}

@Composable
fun VpCaption(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = VpTheme.colors.textTertiary,
) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier)
}
