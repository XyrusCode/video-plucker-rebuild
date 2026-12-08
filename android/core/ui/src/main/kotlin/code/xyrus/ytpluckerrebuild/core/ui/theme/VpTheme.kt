package code.xyrus.ytpluckerrebuild.core.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import code.xyrus.ytpluckerrebuild.core.domain.ThemeMode

/** 4dp based spacing scale, tuned for dense transfer lists. */
@Immutable
object VpSpacing {
    val none: Dp = 0.dp
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
    val huge: Dp = 48.dp

    /** Horizontal gutter for screen content. */
    val gutter: Dp = 16.dp

    /** Max readable width of single-pane content on large screens. */
    val contentMaxWidth: Dp = 840.dp
}

@Immutable
object VpRadius {
    val xs: Dp = 4.dp
    val sm: Dp = 6.dp
    val md: Dp = 8.dp
    val lg: Dp = 10.dp
    val xl: Dp = 14.dp
    val xxl: Dp = 18.dp
    val card: Dp = 18.dp
    val sheet: Dp = 18.dp
    val pill: Dp = 999.dp
}

/** Shared motion vocabulary. Progress is linear-ish; surfaces enter with the standard curve. */
@Immutable
object VpMotion {
    const val FAST: Int = 150
    const val BASE: Int = 250
    const val SLOW: Int = 360

    val progress: AnimationSpec<Float> = tween(SLOW, easing = LinearOutSlowInEasing)
    val enter: AnimationSpec<Float> = tween(BASE, easing = FastOutSlowInEasing)
    val quick: AnimationSpec<Float> = tween(FAST, easing = FastOutSlowInEasing)
}

/** Resolves the user's theme choice (System / Light / Dark). */
@Composable
fun ThemeMode.isDarkMode(): Boolean = when (this) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

val LocalVpColors = staticCompositionLocalOf { VpDarkColors }
val LocalVpTextStyles = staticCompositionLocalOf { VpTextStyles() }

/** Entry point for Transfer Deck tokens. */
object VpTheme {
    val colors: VpColors
        @Composable @ReadOnlyComposable
        get() = LocalVpColors.current

    val type: VpTextStyles
        @Composable @ReadOnlyComposable
        get() = LocalVpTextStyles.current

    val spacing: VpSpacing get() = VpSpacing
    val radius: VpRadius get() = VpRadius
    val motion: VpMotion get() = VpMotion
}

/**
 * Transfer Deck theme. Dark-first by default, with a complete light palette.
 */
@Composable
fun VpTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) VpDarkColors else VpLightColors
    CompositionLocalProvider(
        LocalVpColors provides colors,
        LocalVpTextStyles provides vpTextStyles(),
    ) {
        MaterialTheme(
            colorScheme = colors.toMaterialScheme(),
            typography = vpMaterialTypography(),
            shapes = VpShapes,
            content = content,
        )
    }
}

private val VpShapes = Shapes(
    extraSmall = RoundedCornerShape(VpRadius.xs),
    small = RoundedCornerShape(VpRadius.sm),
    medium = RoundedCornerShape(VpRadius.md),
    large = RoundedCornerShape(VpRadius.lg),
    extraLarge = RoundedCornerShape(VpRadius.sheet),
)

private fun VpColors.toMaterialScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = textOnAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        secondary = secondary,
        onSecondary = surface,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = surface,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = canvas,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceSunken,
        onSurfaceVariant = textSecondary,
        surfaceTint = accent,
        inverseSurface = textPrimary,
        inverseOnSurface = canvas,
        error = danger.fg,
        onError = textOnAccent,
        errorContainer = danger.bg,
        onErrorContainer = danger.fg,
        outline = borderStrong,
        outlineVariant = border,
        scrim = scrim,
        surfaceBright = surfaceRaised,
        surfaceDim = surfaceSunken,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = surface,
        surfaceContainer = surface,
        surfaceContainerHigh = surfaceRaised,
        surfaceContainerHighest = surfaceSelected,
    )
}
