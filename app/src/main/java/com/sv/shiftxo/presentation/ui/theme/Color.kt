package com.sv.shiftxo.presentation.ui.theme

import androidx.compose.ui.graphics.Color
import com.sv.shiftxo.domain.model.Player

// Deep minimalist dark canvas & tactile board surfaces
val BackgroundDeep = Color(0xFF0D0F14)
val SurfaceElevated = Color(0xFF161A22)
val BoardSurface = Color(0xFF12151C)
val BoardRimBorder = Color(0xFF262B36)

// Individual raised tactile cells
val CellSurface = Color(0xFF1D222C)
val CellSurfaceHighlight = Color(0xFF232936)
val CellBorder = Color(0xFF2E3544)
val CellInnerHighlight = Color(0x14FFFFFF)

// Player accent palette (vibrant emerald for X, warm amber-gold for O)
val PlayerXColor = Color(0xFF2EE58D)
val PlayerXContainer = Color(0xFF122C23)
val PlayerXOnAccent = Color(0xFF062015)

val PlayerOColor = Color(0xFFFFCA3A)
val PlayerOContainer = Color(0xFF2F2612)
val PlayerOOnAccent = Color(0xFF241A02)

// Typography & chrome
val TextPrimary = Color(0xFFF4F6FA)
val TextSecondary = Color(0xFF9BA4B5)
val TextMuted = Color(0xFF667085)
val SubtleOutline = Color(0xFF2B313F)

fun Player.accentColor(): Color = when (this) {
    Player.X -> PlayerXColor
    Player.O -> PlayerOColor
}

fun Player.containerColor(): Color = when (this) {
    Player.X -> PlayerXContainer
    Player.O -> PlayerOContainer
}

fun Player.onAccentColor(): Color = when (this) {
    Player.X -> PlayerXOnAccent
    Player.O -> PlayerOOnAccent
}
