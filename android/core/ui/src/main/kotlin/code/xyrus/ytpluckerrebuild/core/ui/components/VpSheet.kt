package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.resources.Res
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_close
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import org.jetbrains.compose.resources.stringResource

/** Modal sheet with Transfer Deck tokens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VpSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    skipPartiallyExpanded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = VpTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded),
        modifier = (if (testTag != null) modifier.testTag(testTag) else modifier)
            .statusBarsPadding()
            .exposeTestTags(),
        shape = RoundedCornerShape(topStart = VpRadius.sheet, topEnd = VpRadius.sheet),
        containerColor = c.surfaceRaised,
        contentColor = c.textPrimary,
        scrimColor = c.scrim,
        dragHandle = {
            Box(
                Modifier
                    .padding(vertical = 20.dp)
                    .size(36.dp, 4.dp)
                    .background(c.borderStrong, RoundedCornerShape(2.dp)),
            )
        },
        content = content,
    )
}

/** Title row for a sheet, with an optional close action. */
@Composable
fun VpSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClose: (() -> Unit)? = null,
) {
    val c = VpTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = VpSpacing.xxl, end = VpSpacing.md, bottom = VpSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VpSpacing.sm),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        if (onClose != null) {
            VpIconButton(
                icon = Icons.Outlined.Close,
                contentDescription = stringResource(Res.string.oc_close),
                onClick = onClose,
                tint = c.iconMuted,
            )
        }
    }
}
