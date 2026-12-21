package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

val LocalVdaaDarkTheme = compositionLocalOf { true }
val LocalVdaaThemeToggle = compositionLocalOf<() -> Unit> { {} }

private fun buildDarkColorScheme(p: VdaaPalette) = darkColorScheme(
    primary = p.accent,
    onPrimary = p.onAccent,
    primaryContainer = p.accentContainer,
    onPrimaryContainer = p.textPrimary,
    secondary = p.teal,
    onSecondary = p.midnightDeep,
    secondaryContainer = p.tealContainer,
    onSecondaryContainer = p.teal,
    tertiary = p.gold,
    onTertiary = p.midnightDeep,
    tertiaryContainer = p.goldContainer,
    onTertiaryContainer = p.gold,
    background = p.midnight,
    onBackground = p.textPrimary,
    surface = p.surface,
    onSurface = p.textPrimary,
    surfaceVariant = p.surfaceElevated,
    onSurfaceVariant = p.textSecondary,
    surfaceContainerLow = p.midnightDeep,
    surfaceContainer = p.surface,
    surfaceContainerHigh = p.surfaceElevated,
    surfaceContainerHighest = p.surfaceHighest,
    outline = p.outline,
    outlineVariant = p.outline.copy(alpha = 0.5f),
    error = p.error,
    onError = Color.White,
    errorContainer = p.errorContainer,
    onErrorContainer = p.error
)

private fun buildLightColorScheme(p: VdaaPalette) = lightColorScheme(
    primary = p.accent,
    onPrimary = p.onAccent,
    primaryContainer = p.accentContainer,
    onPrimaryContainer = p.accent,
    secondary = p.teal,
    onSecondary = Color.White,
    secondaryContainer = p.tealContainer,
    onSecondaryContainer = p.teal,
    tertiary = p.gold,
    onTertiary = Color.White,
    tertiaryContainer = p.goldContainer,
    onTertiaryContainer = p.gold,
    background = p.midnight,
    onBackground = p.textPrimary,
    surface = p.surface,
    onSurface = p.textPrimary,
    surfaceVariant = p.surfaceElevated,
    onSurfaceVariant = p.textSecondary,
    surfaceContainerLow = p.midnightDeep,
    surfaceContainer = p.surface,
    surfaceContainerHigh = p.surfaceElevated,
    surfaceContainerHighest = p.surfaceHighest,
    outline = p.outline,
    outlineVariant = p.outline.copy(alpha = 0.65f),
    error = p.error,
    onError = Color.White,
    errorContainer = p.errorContainer,
    onErrorContainer = p.error
)

private val VdaaDarkColorScheme = buildDarkColorScheme(VdaaDarkPalette)
private val VdaaLightColorScheme = buildLightColorScheme(VdaaLightPalette)

private val VdaaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun VdaaTalkTheme(
    darkTheme: Boolean = true,
    onToggleTheme: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val targetPalette = if (darkTheme) VdaaDarkPalette else VdaaLightPalette
    if (activeVdaaPalette != targetPalette) {
        activeVdaaPalette = targetPalette
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalVdaaDarkTheme provides darkTheme,
        LocalVdaaThemeToggle provides onToggleTheme
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) VdaaDarkColorScheme else VdaaLightColorScheme,
            typography = VdaaTypography,
            shapes = VdaaShapes,
            content = content
        )
    }
}
