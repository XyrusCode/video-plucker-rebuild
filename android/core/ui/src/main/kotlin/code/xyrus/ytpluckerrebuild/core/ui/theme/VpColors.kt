package code.xyrus.ytpluckerrebuild.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Foreground, background and border triple for a semantic state. */
@Immutable
data class VpStateColors(
    val fg: Color,
    val bg: Color,
    val border: Color,
)

/**
 * Stitch "Cobalt & Obsidian" tokens: a split-complementary palette of cobalt,
 * teal and amber on obsidian-indigo surfaces, with no gradients.
 */
@Immutable
data class VpColors(
    val isDark: Boolean,
    // Surfaces
    val canvas: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSunken: Color,
    val surfaceSelected: Color,
    // Text
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textOnAccent: Color,
    // Accent
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    // Lines and icons
    val border: Color,
    val borderStrong: Color,
    val borderMuted: Color,
    val icon: Color,
    val iconMuted: Color,
    val scrim: Color,
    // Transfer states
    val downloading: VpStateColors,
    val queued: VpStateColors,
    val paused: VpStateColors,
    val completed: VpStateColors,
    val failed: VpStateColors,
    // General semantics
    val success: VpStateColors,
    val warning: VpStateColors,
    val danger: VpStateColors,
    val info: VpStateColors,
    // Supporting accents
    val secondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
)

val VpDarkColors = VpColors(
    isDark = true,
    canvas = Color(0xFF0B0D14),
    surface = Color(0xFF171B2B),
    surfaceRaised = Color(0xFF20263B),
    surfaceSunken = Color(0xFF111420),
    surfaceSelected = Color(0xFF2A324D),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFA3B1CC),
    textTertiary = Color(0xFF6B7A99),
    textOnAccent = Color(0xFFFFFFFF),
    accent = Color(0xFF4F7DFF),
    accentContainer = Color(0xFF1A2B5C),
    onAccentContainer = Color(0xFFDBEAFE),
    border = Color(0xFF262D45),
    borderStrong = Color(0xFF343D5C),
    borderMuted = Color(0xFF1D2236),
    icon = Color(0xFFC3CCE0),
    iconMuted = Color(0xFF6B7A99),
    scrim = Color(0x99000000),
    downloading = VpStateColors(Color(0xFF5EEAD4), Color(0xFF113836), Color(0x6614B8A6)),
    queued = VpStateColors(Color(0xFFFCD34D), Color(0xFF3D2B10), Color(0x66F59E0B)),
    paused = VpStateColors(Color(0xFFFBBF24), Color(0xFF2A2210), Color(0x66F59E0B)),
    completed = VpStateColors(Color(0xFF22C55E), Color(0xFF123622), Color(0x3322C55E)),
    failed = VpStateColors(Color(0xFFF43F5E), Color(0xFF3B1520), Color(0x66F43F5E)),
    success = VpStateColors(Color(0xFF22C55E), Color(0xFF123622), Color(0x3322C55E)),
    warning = VpStateColors(Color(0xFFFCD34D), Color(0xFF3D2B10), Color(0x66F59E0B)),
    danger = VpStateColors(Color(0xFFF43F5E), Color(0xFF3B1520), Color(0x66F43F5E)),
    info = VpStateColors(Color(0xFFDBEAFE), Color(0xFF1A2B5C), Color(0x664F7DFF)),
    secondary = Color(0xFF14B8A6),
    secondaryContainer = Color(0xFF113836),
    onSecondaryContainer = Color(0xFF5EEAD4),
    tertiary = Color(0xFFF59E0B),
    tertiaryContainer = Color(0xFF3D2B10),
    onTertiaryContainer = Color(0xFFFCD34D),
)

val VpLightColors = VpColors(
    isDark = false,
    canvas = Color(0xFFF4F6FB),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFFFFFF),
    surfaceSunken = Color(0xFFEDF0F7),
    surfaceSelected = Color(0xFFE2E8F5),
    textPrimary = Color(0xFF0F1420),
    textSecondary = Color(0xFF4A5568),
    textTertiary = Color(0xFF6B7A99),
    textOnAccent = Color(0xFFFFFFFF),
    accent = Color(0xFF2F5FE0),
    accentContainer = Color(0xFFE1E9FF),
    onAccentContainer = Color(0xFF12265C),
    border = Color(0xFFDDE3EF),
    borderStrong = Color(0xFFC4CCDC),
    borderMuted = Color(0xFFE9EDF5),
    icon = Color(0xFF3A4557),
    iconMuted = Color(0xFF76839A),
    scrim = Color(0x66000000),
    downloading = VpStateColors(Color(0xFF0F766E), Color(0xFFD5F5F0), Color(0x9914B8A6)),
    queued = VpStateColors(Color(0xFF92400E), Color(0xFFFEF0D6), Color(0x99F59E0B)),
    paused = VpStateColors(Color(0xFF92400E), Color(0xFFFEF0D6), Color(0x99F59E0B)),
    completed = VpStateColors(Color(0xFF15803D), Color(0xFFDCFCE7), Color(0x9916A34A)),
    failed = VpStateColors(Color(0xFFB3261E), Color(0xFFFDECEA), Color(0x99F43F5E)),
    success = VpStateColors(Color(0xFF15803D), Color(0xFFDCFCE7), Color(0x9916A34A)),
    warning = VpStateColors(Color(0xFF92400E), Color(0xFFFEF0D6), Color(0x99F59E0B)),
    danger = VpStateColors(Color(0xFFB3261E), Color(0xFFFDECEA), Color(0x99F43F5E)),
    info = VpStateColors(Color(0xFF1F4FB8), Color(0xFFE8F0FF), Color(0x991F4FB8)),
    secondary = Color(0xFF0F766E),
    secondaryContainer = Color(0xFFD5F5F0),
    onSecondaryContainer = Color(0xFF0B4F4A),
    tertiary = Color(0xFFB45309),
    tertiaryContainer = Color(0xFFFEF0D6),
    onTertiaryContainer = Color(0xFF6B3D08),
)
