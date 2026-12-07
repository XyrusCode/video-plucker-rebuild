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
 * Transfer Deck tokens: a downloader palette rather than the inherited chat palette.
 * Deep neutral canvas, layered surfaces, one interactive accent and semantic transfer states.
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
)

val VpDarkColors = VpColors(
    isDark = true,
    canvas = Color(0xFF0A0C0F),
    surface = Color(0xFF12151A),
    surfaceRaised = Color(0xFF1A1E25),
    surfaceSunken = Color(0xFF0E1116),
    surfaceSelected = Color(0xFF222834),
    textPrimary = Color(0xFFF1F4F8),
    textSecondary = Color(0xFFA3ACB9),
    textTertiary = Color(0xFF6B7480),
    textOnAccent = Color(0xFFFFFFFF),
    accent = Color(0xFF5B8CFF),
    accentContainer = Color(0xFF16264A),
    onAccentContainer = Color(0xFFA9C2FF),
    border = Color(0x14FFFFFF),
    borderStrong = Color(0x29FFFFFF),
    borderMuted = Color(0x0AFFFFFF),
    icon = Color(0xFFD7DCE3),
    iconMuted = Color(0xFF7D8794),
    scrim = Color(0x99000000),
    downloading = VpStateColors(Color(0xFF4ADE80), Color(0xFF0E2A1C), Color(0xFF1F6B42)),
    queued = VpStateColors(Color(0xFFA3ACB9), Color(0xFF1A1E25), Color(0xFF2A313B)),
    paused = VpStateColors(Color(0xFFFBBF24), Color(0xFF2A2210), Color(0xFF6B5320)),
    completed = VpStateColors(Color(0xFF7CCB9B), Color(0xFF14251C), Color(0xFF2C5A3E)),
    failed = VpStateColors(Color(0xFFF87171), Color(0xFF2C1416), Color(0xFF7A2A2E)),
    success = VpStateColors(Color(0xFF4ADE80), Color(0xFF0E2A1C), Color(0xFF1F6B42)),
    warning = VpStateColors(Color(0xFFFBBF24), Color(0xFF2A2210), Color(0xFF6B5320)),
    danger = VpStateColors(Color(0xFFF87171), Color(0xFF2C1416), Color(0xFF7A2A2E)),
    info = VpStateColors(Color(0xFF7FB0FF), Color(0xFF13233F), Color(0xFF2B4C85)),
)

val VpLightColors = VpColors(
    isDark = false,
    canvas = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFFFFFF),
    surfaceSunken = Color(0xFFEDEFF3),
    surfaceSelected = Color(0xFFE3E9F5),
    textPrimary = Color(0xFF11151A),
    textSecondary = Color(0xFF5B6472),
    textTertiary = Color(0xFF8A93A0),
    textOnAccent = Color(0xFFFFFFFF),
    accent = Color(0xFF2F5FE0),
    accentContainer = Color(0xFFE4ECFF),
    onAccentContainer = Color(0xFF1B3FA8),
    border = Color(0x140A0D12),
    borderStrong = Color(0x290A0D12),
    borderMuted = Color(0x0A0A0D12),
    icon = Color(0xFF3B4450),
    iconMuted = Color(0xFF7C8592),
    scrim = Color(0x66000000),
    downloading = VpStateColors(Color(0xFF0F7B4D), Color(0xFFE3F7EC), Color(0xFFA7DCC0)),
    queued = VpStateColors(Color(0xFF5B6472), Color(0xFFEDEFF3), Color(0xFFD6DAE1)),
    paused = VpStateColors(Color(0xFF8A5A00), Color(0xFFFFF6E0), Color(0xFFEBD49B)),
    completed = VpStateColors(Color(0xFF2E7D4F), Color(0xFFE8F5EC), Color(0xFFB7DCC5)),
    failed = VpStateColors(Color(0xFFB3261E), Color(0xFFFDECEA), Color(0xFFF2B8B5)),
    success = VpStateColors(Color(0xFF0F7B4D), Color(0xFFE3F7EC), Color(0xFFA7DCC0)),
    warning = VpStateColors(Color(0xFF8A5A00), Color(0xFFFFF6E0), Color(0xFFEBD49B)),
    danger = VpStateColors(Color(0xFFB3261E), Color(0xFFFDECEA), Color(0xFFF2B8B5)),
    info = VpStateColors(Color(0xFF1F4FB8), Color(0xFFE8F0FF), Color(0xFFB7CCF2)),
)
