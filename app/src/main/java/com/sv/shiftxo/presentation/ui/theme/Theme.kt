package com.sv.shiftxo.presentation.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ShiftXODarkColorScheme = darkColorScheme(
    primary = PlayerXColor,
    onPrimary = PlayerXOnAccent,
    primaryContainer = PlayerXContainer,
    onPrimaryContainer = PlayerXColor,
    secondary = PlayerOColor,
    onSecondary = PlayerOOnAccent,
    secondaryContainer = PlayerOContainer,
    onSecondaryContainer = PlayerOColor,
    background = BackgroundDeep,
    onBackground = TextPrimary,
    surface = SurfaceElevated,
    onSurface = TextPrimary,
    surfaceVariant = CellSurface,
    onSurfaceVariant = TextSecondary,
    outline = SubtleOutline,
    outlineVariant = CellBorder,
)

@Composable
fun ShiftXOTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ShiftXODarkColorScheme,
        typography = ShiftXOTypography,
        content = content,
    )
}
