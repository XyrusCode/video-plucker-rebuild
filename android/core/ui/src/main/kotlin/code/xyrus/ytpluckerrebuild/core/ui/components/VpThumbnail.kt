package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/**
 * Transfer thumbnail. Without a network image loader it renders a tinted poster with an icon;
 * [overlay] is the slot a future image loader (or a duration badge) can fill.
 */
@Composable
fun VpThumbnail(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    accent: Color = VpTheme.colors.accent,
    icon: ImageVector = Icons.Outlined.Movie,
    shape: Shape = RoundedCornerShape(VpRadius.md),
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val c = VpTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.30f), c.surfaceRaised),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(size / 2.6f))
        overlay()
    }
}
