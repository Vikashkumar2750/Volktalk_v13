package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
data class VdaaPalette(
    val isDark: Boolean,
    val midnight: Color,
    val midnightDeep: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighest: Color,
    val outline: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val teal: Color,
    val tealContainer: Color,
    val gold: Color,
    val goldContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val green: Color
)

/** Warm plum night palette: coral for actions, green for live audio. */
val VdaaDarkPalette = VdaaPalette(
    isDark = true,
    midnight = Color(0xFF15111F),
    midnightDeep = Color(0xFF100C18),
    surface = Color(0xFF211B2F),
    surfaceElevated = Color(0xFF2E2640),
    surfaceHighest = Color(0xFF3A3150),
    outline = Color(0xFF4A4062),
    accent = Color(0xFFFF8F66),
    accentContainer = Color(0xFF4A2A22),
    onAccent = Color(0xFF2A0F05),
    teal = Color(0xFF5FE0B0),
    tealContainer = Color(0xFF1B4337),
    gold = Color(0xFFF2C14E),
    goldContainer = Color(0xFF463718),
    textPrimary = Color(0xFFF7F3FB),
    textSecondary = Color(0xFFB9AFCB),
    textMuted = Color(0xFFA093B6),
    error = Color(0xFFFF7D8E),
    onError = Color(0xFF3A0612),
    errorContainer = Color(0xFF522433),
    green = Color(0xFF5FE0B0)
)

/** The same hues on a pale lilac canvas, darkened so text and icons keep a 4.5:1 contrast. */
val VdaaLightPalette = VdaaPalette(
    isDark = false,
    midnight = Color(0xFFF8F5FB),
    midnightDeep = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF0EAF6),
    surfaceHighest = Color(0xFFE4DBEE),
    outline = Color(0xFFD3C8E0),
    accent = Color(0xFFB93C0B),
    accentContainer = Color(0xFFFFE3D6),
    onAccent = Color(0xFFFFFFFF),
    teal = Color(0xFF08735A),
    tealContainer = Color(0xFFD2F3E7),
    gold = Color(0xFF855600),
    goldContainer = Color(0xFFFBECC8),
    textPrimary = Color(0xFF1E1730),
    textSecondary = Color(0xFF574C6B),
    textMuted = Color(0xFF6A5F7E),
    error = Color(0xFFC01F3C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE1E6),
    green = Color(0xFF08735A)
)

/**
 * Snapshot-state backed active palette updated by [VdaaTalkTheme].
 * Any Composable reading Vdaa* semantic tokens automatically recomposes when switching Dark/Light mode.
 */
internal var activeVdaaPalette by mutableStateOf(VdaaDarkPalette)

val VdaaMidnight: Color get() = activeVdaaPalette.midnight
val VdaaMidnightDeep: Color get() = activeVdaaPalette.midnightDeep
val VdaaSurface: Color get() = activeVdaaPalette.surface
val VdaaSurfaceElevated: Color get() = activeVdaaPalette.surfaceElevated
val VdaaSurfaceHighest: Color get() = activeVdaaPalette.surfaceHighest
val VdaaOutline: Color get() = activeVdaaPalette.outline

val VdaaAccent: Color get() = activeVdaaPalette.accent
val VdaaAccentContainer: Color get() = activeVdaaPalette.accentContainer
val VdaaOnAccent: Color get() = activeVdaaPalette.onAccent

val VdaaTeal: Color get() = activeVdaaPalette.teal
val VdaaTealContainer: Color get() = activeVdaaPalette.tealContainer

val VdaaGold: Color get() = activeVdaaPalette.gold
val VdaaGoldContainer: Color get() = activeVdaaPalette.goldContainer

val VdaaTextPrimary: Color get() = activeVdaaPalette.textPrimary
val VdaaTextSecondary: Color get() = activeVdaaPalette.textSecondary
val VdaaTextMuted: Color get() = activeVdaaPalette.textMuted

val VdaaError: Color get() = activeVdaaPalette.error
val VdaaOnError: Color get() = activeVdaaPalette.onError
val VdaaErrorContainer: Color get() = activeVdaaPalette.errorContainer
val VdaaGreen: Color get() = activeVdaaPalette.green

// Surfaces that stay dark in both modes, such as video stages, call screens and image scrims
val VdaaInk = Color(0xFF15111F)
val VdaaInkDeep = Color(0xFF100C18)
val VdaaInkSurface = Color(0xFF211B2F)
val VdaaLiveOnInk = Color(0xFF5FE0B0)

/** Text or icon colour that stays readable on a solid [background] of any brightness. */
fun vdaaReadableOn(background: Color): Color =
    if (background.luminance() > 0.18f) VdaaInk else Color.White

// Avatar colours. All are light enough for VdaaInk initials.
val AvatarPalette = listOf(
    Color(0xFF7B6CF6),
    Color(0xFFE0679A),
    Color(0xFF3FA7D6),
    Color(0xFFD9A13B),
    Color(0xFF4DAF7C),
    Color(0xFFB565D8)
)

// Velvet Sofa Lounge ambient & upholstery palette tokens
val VdaaVelvetCrimson = Color(0xFF9D174D)
val VdaaRoyalPlum = Color(0xFF6D28D9)
val VdaaMidnightNavy = Color(0xFF1E3A8A)
val VdaaChampagneGold = Color(0xFFD97706)
val VdaaEmeraldSilk = Color(0xFF047857)
val VdaaSunsetAmber = Color(0xFFEA580C)
val VdaaAfterHoursRed = Color(0xFF7F1D1D)

