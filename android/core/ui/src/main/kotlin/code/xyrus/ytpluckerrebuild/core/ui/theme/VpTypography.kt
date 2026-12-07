package code.xyrus.ytpluckerrebuild.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import code.xyrus.ytpluckerrebuild.core.ui.resources.Res
import code.xyrus.ytpluckerrebuild.core.ui.resources.inter_medium
import code.xyrus.ytpluckerrebuild.core.ui.resources.inter_regular
import code.xyrus.ytpluckerrebuild.core.ui.resources.inter_semibold
import code.xyrus.ytpluckerrebuild.core.ui.resources.plex_mono_medium
import code.xyrus.ytpluckerrebuild.core.ui.resources.plex_mono_regular
import code.xyrus.ytpluckerrebuild.core.ui.resources.plex_mono_semibold
import org.jetbrains.compose.resources.Font

/** Inter, the UI face. */
@Composable
fun vpInterFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_semibold, FontWeight.SemiBold),
    Font(Res.font.inter_semibold, FontWeight.Bold),
)

/** IBM Plex Mono for URLs, file names, sizes and speeds. */
@Composable
fun vpMonoFamily(): FontFamily = FontFamily(
    Font(Res.font.plex_mono_regular, FontWeight.Normal),
    Font(Res.font.plex_mono_medium, FontWeight.Medium),
    Font(Res.font.plex_mono_semibold, FontWeight.SemiBold),
    Font(Res.font.plex_mono_semibold, FontWeight.Bold),
)

private fun FontFamily.style(
    size: Int,
    line: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Double = 0.0,
) = TextStyle(
    fontFamily = this,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

/** Downloader-specific text roles on top of the Material scale. */
@Immutable
data class VpTextStyles(
    /** Large percentage or count, tabular so digits do not jump. */
    val metric: TextStyle = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum",
    ),
    /** Speed, ETA, size and other small live numbers. */
    val metricSmall: TextStyle = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
    /** Section overline. */
    val overline: TextStyle = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.6.sp,
    ),
    val mono: TextStyle = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    val monoSmall: TextStyle = TextStyle(fontSize = 11.sp, lineHeight = 15.sp),
)

@Composable
fun vpTextStyles(): VpTextStyles {
    val inter = vpInterFamily()
    val mono = vpMonoFamily()
    return remember(inter, mono) {
        VpTextStyles(
            metric = inter.style(24, 28, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"),
            metricSmall = inter.style(13, 18, FontWeight.Medium).copy(fontFeatureSettings = "tnum"),
            overline = inter.style(11, 14, FontWeight.Medium, 0.6),
            mono = mono.style(13, 18),
            monoSmall = mono.style(11, 15),
        )
    }
}

/** Inter-based Material scale. */
@Composable
fun vpMaterialTypography(): Typography {
    val inter = vpInterFamily()
    return remember(inter) {
        Typography(
            displayLarge = inter.style(36, 42, FontWeight.SemiBold, -0.5),
            displayMedium = inter.style(32, 38, FontWeight.SemiBold, -0.4),
            displaySmall = inter.style(28, 34, FontWeight.SemiBold, -0.3),
            headlineLarge = inter.style(26, 32, FontWeight.SemiBold, -0.3),
            headlineMedium = inter.style(24, 30, FontWeight.SemiBold, -0.2),
            headlineSmall = inter.style(20, 26, FontWeight.SemiBold, -0.1),
            titleLarge = inter.style(18, 24, FontWeight.SemiBold),
            titleMedium = inter.style(16, 22, FontWeight.SemiBold),
            titleSmall = inter.style(14, 20, FontWeight.Medium),
            bodyLarge = inter.style(15, 22),
            bodyMedium = inter.style(14, 20),
            bodySmall = inter.style(12, 16),
            labelLarge = inter.style(14, 18, FontWeight.Medium),
            labelMedium = inter.style(12, 16, FontWeight.Medium),
            labelSmall = inter.style(11, 14, FontWeight.Medium, 0.3),
        )
    }
}
