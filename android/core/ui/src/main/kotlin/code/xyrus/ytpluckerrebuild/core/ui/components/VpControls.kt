package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/** One filter option with an optional live count. */
data class VpFilter<T>(val value: T, val label: String, val count: Int? = null)

/** Scrollable filter chip row for the downloads hub. */
@Composable
fun <T> VpFilterRow(
    filters: List<VpFilter<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = VpSpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
    ) {
        filters.forEach { filter ->
            VpFilterChip(
                text = filter.label,
                count = filter.count,
                selected = filter.value == selected,
                onClick = { onSelect(filter.value) },
            )
        }
    }
}

/** Filter pill. Selected uses the accent container, not a loud fill. */
@Composable
fun VpFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    enabled: Boolean = true,
) {
    val c = VpTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.minimumInteractiveComponentSize().heightIn(min = 40.dp),
        shape = RoundedCornerShape(VpRadius.pill),
        color = if (selected) c.accentContainer else c.surface,
        contentColor = if (selected) c.onAccentContainer else c.textSecondary,
        border = BorderStroke(1.dp, if (selected) c.accent.copy(alpha = 0.4f) else c.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = VpSpacing.md, vertical = VpSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VpSpacing.xs),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null && count > 0) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) c.onAccentContainer else c.textTertiary,
                )
            }
        }
    }
}

/** Settings-style row with a trailing switch; the whole row toggles. */
@Composable
fun VpSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val c = VpTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .heightIn(min = 56.dp)
            .padding(horizontal = VpSpacing.lg, vertical = VpSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) c.textPrimary else c.textTertiary,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.textOnAccent,
                checkedTrackColor = c.accent,
                checkedBorderColor = c.accent,
                uncheckedThumbColor = c.iconMuted,
                uncheckedTrackColor = c.surfaceSunken,
                uncheckedBorderColor = c.borderStrong,
            ),
        )
    }
}

/** Generic tappable row with leading/trailing slots. */
@Composable
fun VpListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    titleColor: Color = VpTheme.colors.textPrimary,
    titleMaxLines: Int = 1,
    subtitleMaxLines: Int = 1,
    testTag: String? = null,
) {
    val c = VpTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .heightIn(min = 56.dp)
            .padding(horizontal = VpSpacing.lg, vertical = VpSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    maxLines = subtitleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke(this)
    }
}

data class VpSegment<T>(val value: T, val label: String, val testTag: String)

/** Equal-width segmented control. */
@Composable
fun <T> VpSegmentedControl(
    segments: List<VpSegment<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.surfaceSunken, RoundedCornerShape(VpRadius.md))
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        segments.forEach { segment ->
            val isSelected = segment.value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 40.dp)
                    .background(
                        if (isSelected) c.accentContainer else Color.Transparent,
                        RoundedCornerShape(VpRadius.md),
                    )
                    .then(
                        if (isSelected) {
                            Modifier.border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(VpRadius.md))
                        } else {
                            Modifier
                        },
                    )
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(segment.value) })
                    .testTag(segment.testTag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = segment.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) c.onAccentContainer else c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Small leading slot for platform marks: a colored rounded square with an icon. */
@Composable
fun VpLeadingMark(
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(VpRadius.md)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
    }
}
