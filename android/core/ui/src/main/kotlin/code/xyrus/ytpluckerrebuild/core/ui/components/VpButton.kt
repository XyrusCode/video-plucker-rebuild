package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

enum class VpButtonVariant { Primary, Secondary, Ghost, Danger, Tonal }

enum class VpButtonSize { Regular, Compact }

/**
 * Transfer Deck button. Primary = accent fill, Secondary = outlined surface,
 * Ghost = text only, Danger = destructive fill, Tonal = accent container.
 */
@Composable
fun VpButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: VpButtonVariant = VpButtonVariant.Primary,
    size: VpButtonSize = VpButtonSize.Regular,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    testTag: String? = null,
) {
    val c = VpTheme.colors
    val (container, content) = when (variant) {
        VpButtonVariant.Primary -> c.accent to c.textOnAccent
        VpButtonVariant.Secondary -> c.surface to c.textPrimary
        VpButtonVariant.Ghost -> Color.Transparent to c.textSecondary
        VpButtonVariant.Danger -> c.danger.fg to c.textOnAccent
        VpButtonVariant.Tonal -> c.accentContainer to c.onAccentContainer
    }
    val border = when (variant) {
        VpButtonVariant.Secondary -> BorderStroke(1.dp, c.borderStrong)
        else -> null
    }
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(VpRadius.lg),
        border = border,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = if (variant == VpButtonVariant.Ghost) Color.Transparent else c.surfaceSunken,
            disabledContentColor = c.textTertiary,
        ),
        elevation = null,
        contentPadding = PaddingValues(
            horizontal = if (size == VpButtonSize.Compact) VpSpacing.md else VpSpacing.lg,
            vertical = VpSpacing.xs,
        ),
        modifier = modifier.heightIn(min = if (size == VpButtonSize.Compact) 40.dp else 48.dp).let {
            if (testTag != null) it.testTag(testTag) else it
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
        ) {
            when {
                loading -> CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = content,
                )
                leadingIcon != null -> Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 48dp touch target icon button. */
@Composable
fun VpIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = VpTheme.colors.icon,
    iconSize: Dp = 22.dp,
    testTag: String? = null,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = tint,
            disabledContentColor = VpTheme.colors.textTertiary,
        ),
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
    }
}

/** Primary add action for the downloads hub. */
@Composable
fun VpFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = VpTheme.colors.accent,
    content: Color = VpTheme.colors.textOnAccent,
    testTag: String? = null,
) {
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.let { if (testTag != null) it.testTag(testTag) else it },
        containerColor = container,
        contentColor = content,
        shape = RoundedCornerShape(VpRadius.xxl),
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}
