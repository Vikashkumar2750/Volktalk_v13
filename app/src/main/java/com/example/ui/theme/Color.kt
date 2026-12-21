package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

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
    val errorContainer: Color,
    val green: Color
)

/**
 * Refined Matte Charcoal Dark Palette (#333333 canvas + lifted charcoal cards + crisp neutral borders + blue/teal accents)
 */
val VdaaDarkPalette = VdaaPalette(
    isDark = true,
    midnight = Color(0xFF333333),
    midnightDeep = Color(0xFF2B2B2B),
    surface = Color(0xFF3D3D3D),
    surfaceElevated = Color(0xFF474747),
    surfaceHighest = Color(0xFF525252),
    outline = Color(0xFF5A5A5A),
    accent = Color(0xFF3B82F6),
    accentContainer = Color(0xFF264066),
    onAccent = Color(0xFFFFFFFF),
    teal = Color(0xFF2DD4BF),
    tealContainer = Color(0xFF1E4A4A),
    gold = Color(0xFFF5BE4F),
    goldContainer = Color(0xFF4E3D1C),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFD0D7E2),
    textMuted = Color(0xFFADB6C4),
    error = Color(0xFFFF6B87),
    errorContainer = Color(0xFF592531),
    green = Color(0xFF22C55E)
)

/**
 * Crisp Daylight Light Palette (soft alabaster canvas + pure white elevated cards + subtle hairline borders)
 */
val VdaaLightPalette = VdaaPalette(
    isDark = false,
    midnight = Color(0xFFF5F7FA),
    midnightDeep = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEF2F6),
    surfaceHighest = Color(0xFFE2E8F0),
    outline = Color(0xFFD6DEE8),
    accent = Color(0xFF2563EB),
    accentContainer = Color(0xFFDBEAFE),
    onAccent = Color(0xFFFFFFFF),
    teal = Color(0xFF0D9488),
    tealContainer = Color(0xFFCCFBF1),
    gold = Color(0xFFC26D0A),
    goldContainer = Color(0xFFFEF3C7),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    green = Color(0xFF16A34A)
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
val VdaaErrorContainer: Color get() = activeVdaaPalette.errorContainer
val VdaaGreen: Color get() = activeVdaaPalette.green

// Avatar palette for persistent anonymous personas
val AvatarPalette = listOf(
    Color(0xFF2563EB),
    Color(0xFF23B9B7),
    Color(0xFFF4B942),
    Color(0xFF7C6BFF),
    Color(0xFF38BDF8),
    Color(0xFFFF7A59),
    Color(0xFF34D399),
    Color(0xFFC084FC),
    Color(0xFF60A5FA),
    Color(0xFF2DD4BF),
    Color(0xFFFBBF24)
)

// Velvet Sofa Lounge ambient & upholstery palette tokens
val VdaaVelvetCrimson = Color(0xFF9D174D)
val VdaaRoyalPlum = Color(0xFF6D28D9)
val VdaaMidnightNavy = Color(0xFF1E3A8A)
val VdaaChampagneGold = Color(0xFFD97706)
val VdaaEmeraldSilk = Color(0xFF047857)
val VdaaSunsetAmber = Color(0xFFEA580C)
val VdaaAfterHoursRed = Color(0xFF7F1D1D)

