package code.xyrus.ytpluckerrebuild.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpContentWidth
import code.xyrus.ytpluckerrebuild.core.ui.components.VpDivider
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpLeadingMark
import code.xyrus.ytpluckerrebuild.core.ui.components.VpPillTone
import code.xyrus.ytpluckerrebuild.core.ui.components.VpStatusPill
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
import code.xyrus.ytpluckerrebuild.feature.settings.resources.Res
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_back
import code.xyrus.ytpluckerrebuild.feature.settings.resources.settings_terms
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_accept
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_close
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_10_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_10_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_1_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_1_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_2_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_2_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_3_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_3_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_4_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_4_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_5_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_5_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_6_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_6_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_7_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_7_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_8_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_8_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_9_body
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_section_9_title
import code.xyrus.ytpluckerrebuild.feature.settings.resources.terms_updated
import org.jetbrains.compose.resources.stringResource

@Composable
fun TermsScreen(
    onAccept: () -> Unit,
    reviewMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = VpTheme.colors
    Scaffold(
        modifier = modifier,
        containerColor = c.canvas,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VpTopBar(
                title = stringResource(Res.string.settings_terms),
                leading = if (reviewMode) {
                    {
                        VpIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(Res.string.settings_back),
                            onClick = onAccept,
                            tint = c.iconMuted,
                            testTag = "terms_back",
                        )
                    }
                } else {
                    null
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = VpSpacing.gutter, vertical = VpSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                item { VpContentWidth { TermsHeaderCard() } }
                item { VpContentWidth { TermsBodyCard() } }
            }
            VpContentWidth {
                VpButton(
                    text = if (reviewMode) {
                        stringResource(Res.string.terms_close)
                    } else {
                        stringResource(Res.string.terms_accept)
                    },
                    onClick = onAccept,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = VpSpacing.gutter)
                        .padding(bottom = VpSpacing.sm),
                    testTag = "terms_accept",
                )
            }
            Spacer(Modifier.height(VpSpacing.sm))
        }
    }
}

@Composable
private fun TermsHeaderCard() {
    val c = VpTheme.colors
    VpCard(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(VpSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                VpLeadingMark(color = c.tertiary, icon = Icons.Outlined.Info)
                Text(
                    stringResource(Res.string.settings_terms),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
            VpStatusPill(
                text = stringResource(Res.string.terms_updated),
                tone = VpPillTone.Neutral,
            )
        }
    }
}

@Composable
private fun TermsBodyCard() {
    VpCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = VpSpacing.sm)) {
            TermSection(
                title = stringResource(Res.string.terms_section_1_title),
                body = stringResource(Res.string.terms_section_1_body),
                first = true,
            )
            TermSection(
                title = stringResource(Res.string.terms_section_2_title),
                body = stringResource(Res.string.terms_section_2_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_3_title),
                body = stringResource(Res.string.terms_section_3_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_4_title),
                body = stringResource(Res.string.terms_section_4_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_5_title),
                body = stringResource(Res.string.terms_section_5_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_6_title),
                body = stringResource(Res.string.terms_section_6_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_7_title),
                body = stringResource(Res.string.terms_section_7_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_8_title),
                body = stringResource(Res.string.terms_section_8_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_9_title),
                body = stringResource(Res.string.terms_section_9_body),
            )
            TermSection(
                title = stringResource(Res.string.terms_section_10_title),
                body = stringResource(Res.string.terms_section_10_body),
            )
        }
    }
}

@Composable
private fun TermSection(title: String, body: String, first: Boolean = false) {
    val c = VpTheme.colors
    if (!first) VpDivider()
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = VpSpacing.lg, vertical = VpSpacing.md),
        verticalArrangement = Arrangement.spacedBy(VpSpacing.xs),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textSecondary,
        )
    }
}

@Preview
@Composable
private fun TermsScreenPreview() {
    VpTheme(darkTheme = true) {
        TermsScreen(onAccept = {}, reviewMode = true)
    }
}
