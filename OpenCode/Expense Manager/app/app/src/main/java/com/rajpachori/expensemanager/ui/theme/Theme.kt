package com.rajpachori.expensemanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = ControlGreen,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = RowSelected,
    onPrimaryContainer = Ink,
    secondary = ControlGreenDark,
    onSecondary = androidx.compose.ui.graphics.Color.White,
    secondaryContainer = ChipBlue,
    onSecondaryContainer = Ink,
    tertiary = AccentGold,
    onTertiary = Ink,
    background = CanvasBg,
    onBackground = Ink,
    surface = CanvasBg,
    onSurface = Ink,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkMuted,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceCard,
    outline = OutlineGrey,
    outlineVariant = ChipBlue,
    error = ErrorRed,
    onError = androidx.compose.ui.graphics.Color.White,
)

private val DarkColors = darkColorScheme(
    primary = DarkControlGreen,
    onPrimary = DarkSurface,
    primaryContainer = DarkSurfaceMuted,
    onPrimaryContainer = DarkOnSurface,
    secondary = ControlGreenLight,
    onSecondary = DarkOnSurface,
    secondaryContainer = DarkSurfaceMuted,
    onSecondaryContainer = DarkOnSurface,
    tertiary = AccentGold,
    onTertiary = DarkSurface,
    background = DarkSurface,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceMuted,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainer = DarkSurfaceCard,
    surfaceContainerHigh = DarkSurfaceCard,
    outline = OutlineGrey,
    error = ErrorRed,
    onError = DarkOnSurface,
)

/**
 * Deliberately not using dynamic colour: Material You would repaint the app from
 * the user's wallpaper and drift away from the approved mockups.
 */
@Composable
fun ExpenseManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
