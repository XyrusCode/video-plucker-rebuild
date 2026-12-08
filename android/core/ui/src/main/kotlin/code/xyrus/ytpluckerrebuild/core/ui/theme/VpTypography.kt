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
import code.xyrus.ytpluckerrebuild.core.ui.resources.hanken_grotesk
import code.xyrus.ytpluckerrebuild.core.ui.resources.plex_mono_medium
import code.xyrus.ytpluckerrebuild.core.ui.resources.plex_mono_regular
import code.xyrus.ytpluckerrebuild.core.ui.resources.plex_mono_semibold
import org.jetbrains.compose.resources.Font

/**
 * Hanken Grotesk, the Stitch UI face. The bundled file is a variable font, so
 * every weight entry points at the same resource with its own weight.
 */
@Composable
fun vpHankenFamily(): FontFamily = FontFamily(
    Font(Res.font.hanken_grotesk, FontWeight.Normal),
    Font(Res.font.hanken_grotesk, FontWeight.Medium),
    Font(Res.font.hanken_grotesk, FontWeight.SemiBold),
    Font(Res.font.hanken_grotesk, FontWeight.Bold),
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
    val sans = vpHankenFamily()
    val mono = vpMonoFamily()
    return remember(sans, mono) {
        VpTextStyles(
            metric = sans.style(24, 28, FontWeight.SemiBold).copy(fontFeatureSettings = "tnum"),
            metricSmall = sans.style(13, 18, FontWeight.Medium).copy(fontFeatureSettings = "tnum"),
            overline = sans.style(11, 14, FontWeight.Medium, 0.6),
            mono = mono.style(13, 18),
            monoSmall = mono.style(11, 15),
        )
    }
}

/** Hanken Grotesk Material scale, matching the Stitch type ramp. */
@Composable
fun vpMaterialTypography(): Typography {
    val sans = vpHankenFamily()
    return remember(sans) {
        Typography(
            displayLarge = sans.style(48, 58, FontWeight.Bold, -1.0),
            displayMedium = sans.style(40, 48, FontWeight.Bold, -0.8),
            displaySmall = sans.style(36, 45, FontWeight.Bold, -0.6),
            headlineLarge = sans.style(32, 40, FontWeight.Bold, -0.4),
            headlineMedium = sans.style(28, 36, FontWeight.SemiBold, -0.3),
            headlineSmall = sans.style(24, 30, FontWeight.SemiBold, -0.2),
            titleLarge = sans.style(20, 26, FontWeight.SemiBold, -0.1),
            titleMedium = sans.style(18, 24, FontWeight.SemiBold),
            titleSmall = sans.style(15, 20, FontWeight.SemiBold),
            bodyLarge = sans.style(15, 22),
            bodyMedium = sans.style(14, 20),
            bodySmall = sans.style(13, 19),
            labelLarge = sans.style(14, 20, FontWeight.Medium),
            labelMedium = sans.style(13, 18, FontWeight.Medium),
            labelSmall = sans.style(12, 16, FontWeight.Medium, 0.3),
        )
    }
}
