package code.xyrus.ytpluckerrebuild.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import code.xyrus.ytpluckerrebuild.core.ui.components.VpButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpCard
import code.xyrus.ytpluckerrebuild.core.ui.components.VpIconButton
import code.xyrus.ytpluckerrebuild.core.ui.components.VpTopBar
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpSpacing
import code.xyrus.ytpluckerrebuild.core.ui.theme.VpTheme
@Composable
fun TermsScreen(
    onAccept: () -> Unit,
    reviewMode: Boolean,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = VpTheme.colors.canvas,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            VpTopBar(
                title = "Terms of Use",
                leading = if (reviewMode) {
                    {
                        VpIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            onClick = onAccept,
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
                contentPadding = PaddingValues(VpSpacing.gutter),
                verticalArrangement = Arrangement.spacedBy(VpSpacing.md),
            ) {
                item {
                    VpCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(VpSpacing.lg), verticalArrangement = Arrangement.spacedBy(VpSpacing.md)) {
                            Text(
                                "Last updated: August 2026",
                                style = MaterialTheme.typography.bodySmall,
                                color = VpTheme.colors.textSecondary,
                            )
                            TermSection(
                                title = "1. Acceptance of Terms",
                                body = "By using Video Plucker (\"the App\"), you agree to these Terms of Use. If you do not agree, do not use the App.",
                            )
                            TermSection(
                                title = "2. Description of Service",
                                body = "Video Plucker is a media download tool that allows users to download videos, images, and " +
                                    "audio from websites that make such content publicly available. The App uses open-source " +
                                    "tools (yt-dlp and ffmpeg) to facilitate downloads.",
                            )
                            TermSection(
                                title = "3. User Responsibilities",
                                body = "You are solely responsible for ensuring that your use of the App complies with all applicable laws and" +
                                    "regulations, including copyright laws, in your jurisdiction. You agree that:\n\n• The App is for personal," +
                                    "non-commercial use only.\n• You will not use the App to download copyrighted content without permission from the" +
                                    "copyright holder.\n• You will not redistribute downloaded content in violation of copyright or other" +
                                    "intellectual property rights.\n• You will not use the App to download content from platforms that explicitly" +
                                    "prohibit downloading in their terms of service.",
                            )
                            TermSection(
                                title = "4. Copyright and Intellectual Property",
                                body = "The App does not host, store, or distribute any content. All content downloaded through the App is obtained" +
                                    "directly from the source website. The App is a tool, and the developers do not control or endorse the content" +
                                    "users choose to download.\n\nIf you are a copyright holder and believe your rights have been infringed, please" +
                                    "contact the platform hosting the content directly.",
                            )
                            TermSection(
                                title = "5. Disclaimer of Warranties",
                                body = "The App is provided \"as is\" without any warranty, express or implied. The developers make no guarantees" +
                                    "regarding:\n\n• The availability or reliability of the App.\n• The legality of downloading specific content in" +
                                    "your jurisdiction.\n• The accuracy or completeness of downloaded files.\n• Compatibility with all websites or" +
                                    "content types.",
                            )
                            TermSection(
                                title = "6. Limitation of Liability",
                                body = "To the fullest extent permitted by law, the developers of Video Plucker shall not be liable for any direct," +
                                    "indirect, incidental, special, consequential, or exemplary damages arising from your use of the App.",
                            )
                            TermSection(
                                title = "7. Third-Party Services",
                                body = "The App integrates with third-party services and websites. The developers are not responsible for the content," +
                                    "terms, or privacy practices of any third-party services.",
                            )
                            TermSection(
                                title = "8. Updates and Changes",
                                body = "The App may automatically check for and download updates. Continued use of the App after an update constitutes" +
                                    "acceptance of any changes to these Terms.",
                            )
                            TermSection(
                                title = "9. Open Source",
                                body = "Video Plucker is open-source software. You may view, modify, and distribute the source code under the terms of" +
                                    "the project's license.",
                            )
                            TermSection(
                                title = "10. Contact",
                                body = "For questions about these Terms, open an issue on the project's GitHub repository at" +
                                    "github.com/XyrusCode/video-plucker-rebuild.",
                            )
                        }
                    }
                }
            }
            VpButton(
                text = if (reviewMode) "Close" else "I Accept",
                onClick = onAccept,
                modifier = Modifier.fillMaxWidth().padding(VpSpacing.gutter),
            )
            Spacer(Modifier.height(VpSpacing.sm))
        }
    }
}

@Composable
private fun TermSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(VpSpacing.xs)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = VpTheme.colors.textPrimary,
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = VpTheme.colors.textSecondary,
        )
    }
}
