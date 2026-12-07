package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/**
 * Sparkline of recent transfer speed samples. Empty or single-sample lists draw a flat line,
 * so the graph never jumps or divides by zero.
 */
@Composable
fun VpSpeedGraph(
    samples: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = VpTheme.colors.downloading.fg,
    height: Dp = 72.dp,
) {
    val track = VpTheme.colors.surfaceSunken
    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val w = size.width
        val h = size.height
        drawLine(track, Offset(0f, h), Offset(w, h), strokeWidth = 1f)
        if (samples.isEmpty()) return@Canvas

        val max = (samples.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val step = if (samples.size == 1) w else w / (samples.size - 1)
        val points = samples.mapIndexed { index, value ->
            Offset(
                x = index * step,
                y = h - (value / max).coerceIn(0f, 1f) * (h - 4f),
            )
        }

        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
            moveTo(points.first().x, h)
            lineTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, h)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent)),
        )
        drawPath(path = line, color = color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}
