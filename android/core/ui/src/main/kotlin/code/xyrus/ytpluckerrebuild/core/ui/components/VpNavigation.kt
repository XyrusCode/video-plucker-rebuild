package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme

/**
 * Screen header. Consumes the status bar inset itself.
 * [title] and [subtitle] are single line; [actions] sit on the trailing edge.
 */
@Composable
fun VpTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    applyStatusBarInset: Boolean = true,
) {
    val c = VpTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.surfaceSunken)
            .then(if (applyStatusBarInset) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(start = if (leading == null) VpSpacing.gutter else VpSpacing.xs, end = VpSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading?.invoke()
            Column(modifier = Modifier.weight(1f).padding(start = if (leading == null) 0.dp else VpSpacing.xs)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        VpDivider()
    }
}

/** One bottom-navigation destination. [badgeCount] shows a count badge when positive. */
data class VpNavItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0,
)

/** Bottom navigation with an optional active-transfer badge. */
@Composable
fun VpBottomBar(
    items: List<VpNavItem>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    NavigationBar(
        modifier = modifier,
        containerColor = c.surfaceSunken,
        contentColor = c.textSecondary,
        tonalElevation = 0.dp,
    ) {
        items.forEach { item ->
            NavigationBarItem(
                selected = item.key == selectedKey,
                onClick = { onSelect(item.key) },
                modifier = Modifier.testTag(item.testTag),
                icon = {
                    BadgedBox(
                        badge = {
                            if (item.badgeCount > 0) {
                                Badge(
                                    containerColor = c.tertiary,
                                    contentColor = c.tertiaryContainer,
                                ) {
                                    Text(if (item.badgeCount > 99) "99+" else item.badgeCount.toString())
                                }
                            }
                        },
                    ) {
                        Icon(item.icon, contentDescription = null)
                    }
                },
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = c.accent,
                    selectedTextColor = c.textPrimary,
                    indicatorColor = c.accentContainer,
                    unselectedIconColor = c.iconMuted,
                    unselectedTextColor = c.textSecondary,
                ),
            )
        }
    }
}
