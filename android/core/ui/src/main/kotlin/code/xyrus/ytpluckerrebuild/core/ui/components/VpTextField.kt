package code.xyrus.ytpluckerrebuild.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.ui.resources.Res
import code.xyrus.ytpluckerrebuild.core.ui.resources.oc_clear
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpRadius
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import org.jetbrains.compose.resources.stringResource

/** Outlined field with Transfer Deck tokens. [error] replaces [supportingText]. */
@Composable
fun VpTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    mono: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val textStyle = if (mono) VpTheme.type.mono else MaterialTheme.typography.bodyLarge
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        textStyle = textStyle,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it, style = textStyle) } },
        supportingText = (error ?: supportingText)?.let { { Text(it) } },
        isError = error != null,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(VpRadius.xl),
        colors = vpTextFieldColors(),
    )
}

/** Compact search field for list headers. */
@Composable
fun VpSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val c = VpTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                VpIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.oc_clear),
                    onClick = { onValueChange("") },
                    enabled = enabled,
                    tint = c.iconMuted,
                    iconSize = 18.dp,
                )
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(VpRadius.xl),
        colors = vpTextFieldColors().copy(
            focusedContainerColor = c.surfaceSunken,
            unfocusedContainerColor = c.surfaceSunken,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
fun vpTextFieldColors(): TextFieldColors {
    val c = VpTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        disabledTextColor = c.textTertiary,
        focusedContainerColor = c.surfaceRaised,
        unfocusedContainerColor = c.surfaceRaised,
        disabledContainerColor = c.surfaceSunken,
        errorContainerColor = c.surfaceRaised,
        cursorColor = c.accent,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.border,
        disabledBorderColor = c.borderMuted,
        errorBorderColor = c.danger.fg,
        focusedLabelColor = c.accent,
        unfocusedLabelColor = c.textSecondary,
        errorLabelColor = c.danger.fg,
        focusedPlaceholderColor = c.textTertiary,
        unfocusedPlaceholderColor = c.textTertiary,
        focusedSupportingTextColor = c.textSecondary,
        unfocusedSupportingTextColor = c.textSecondary,
        errorSupportingTextColor = c.danger.fg,
        focusedLeadingIconColor = c.iconMuted,
        unfocusedLeadingIconColor = c.iconMuted,
        focusedTrailingIconColor = c.iconMuted,
        unfocusedTrailingIconColor = c.iconMuted,
        errorTrailingIconColor = c.danger.fg,
        errorCursorColor = c.danger.fg,
        disabledPlaceholderColor = Color.Transparent,
    )
}
