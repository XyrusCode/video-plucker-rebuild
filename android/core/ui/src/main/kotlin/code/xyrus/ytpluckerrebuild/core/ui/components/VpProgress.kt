package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpMotion
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/** Thin transfer bar with an animated fill. */
@Composable
fun VpProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = VpTheme.colors.downloading.fg,
    trackColor: Color = VpTheme.colors.surfaceSunken,
    height: Dp = 4.dp,
    animated: Boolean = true,
    testTag: String? = null,
) {
    val target = progress.coerceIn(0f, 1f)
    val value by animateFloatAsState(
        targetValue = target,
        animationSpec = VpMotion.progress,
        label = "vpProgress",
    )
    val shown = if (animated) value else target
    LinearProgressIndicator(
        progress = { shown },
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .let { if (testTag != null) it.testTag(testTag) else it },
        color = color,
        trackColor = trackColor,
    )
}

/** Large circular indicator for the download detail sheet. */
@Composable
fun VpProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = VpTheme.colors.downloading.fg,
    trackColor: Color = VpTheme.colors.surfaceSunken,
    size: Dp = 120.dp,
    strokeWidth: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val target = progress.coerceIn(0f, 1f)
    val value by animateFloatAsState(
        targetValue = target,
        animationSpec = VpMotion.progress,
        label = "vpProgressRing",
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(color = trackColor, style = Stroke(width = strokeWidth.toPx()))
        }
        CircularProgressIndicator(
            progress = { value },
            modifier = Modifier.fillMaxSize(),
            color = color,
            strokeWidth = strokeWidth,
        )
        content()
    }
}
