package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.resources.Res
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_cancel
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_retry
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import org.jetbrains.compose.resources.stringResource

/** Centered icon + title + message with an optional action. */
@Composable
fun VpEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val c = VpTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = VpSpacing.xxl, vertical = VpSpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(c.accentContainer, RoundedCornerShape(VpRadius.xl)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(26.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            textAlign = TextAlign.Center,
        )
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
        action?.invoke()
    }
}

@Composable
fun VpErrorState(
    title: String,
    message: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(Res.string.oc_retry),
    retryTestTag: String = "error_retry_button",
) {
    VpEmptyState(
        icon = Icons.Outlined.CloudOff,
        title = title,
        message = message,
        modifier = modifier,
        action = {
            VpButton(
                text = retryLabel,
                onClick = onRetry,
                variant = VpButtonVariant.Secondary,
                leadingIcon = Icons.Outlined.Refresh,
                size = VpButtonSize.Compact,
                testTag = retryTestTag,
            )
        },
    )
}

/** Centered spinner with an optional label, for initial loads. */
@Composable
fun VpLoadingState(modifier: Modifier = Modifier, label: String? = null) {
    val c = VpTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(VpSpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = c.accent, strokeWidth = 2.dp)
        if (label != null) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
    }
}

/** Confirmation dialog; [destructive] colors the confirm action as danger. */
@Composable
fun VpConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    dismissLabel: String = stringResource(Res.string.oc_cancel),
    testTagPrefix: String = "confirm",
) {
    val c = VpTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.exposeTestTags().testTag("${testTagPrefix}_dialog"),
        containerColor = c.surfaceRaised,
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        shape = RoundedCornerShape(VpRadius.xxl),
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("${testTagPrefix}_confirm_button")) {
                Text(confirmLabel, color = if (destructive) c.danger.fg else c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("${testTagPrefix}_cancel_button")) {
                Text(dismissLabel, color = c.textSecondary)
            }
        },
    )
}

/** Message dialog with a single acknowledge action. */
@Composable
fun VpInfoDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "info",
) {
    val c = VpTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.exposeTestTags().testTag("${testTagPrefix}_dialog"),
        containerColor = c.surfaceRaised,
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        shape = RoundedCornerShape(VpRadius.xxl),
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("${testTagPrefix}_confirm_button")) {
                Text(confirmLabel, color = c.accent)
            }
        },
    )
}
