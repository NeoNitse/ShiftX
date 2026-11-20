package com.sv.shiftxo.presentation.ui.theme

import androidx.compose.ui.graphics.Color
import com.sv.shiftxo.domain.model.Player

// Deep minimalist dark canvas & tactile hardware surfaces
val BackgroundDeep = Color(0xFF0C0E13)
val SurfaceElevated = Color(0xFF161A23)
val SurfaceElevatedTop = Color(0xFF1C212C)
val SurfaceElevatedBottom = Color(0xFF131720)

// Matte physical board chassis
val BoardSurface = Color(0xFF141820)
val BoardSurfaceTop = Color(0xFF1D222D)
val BoardSurfaceBottom = Color(0xFF10131A)
val BoardRimHighlight = Color(0xFF394154)
val BoardRimShadow = Color(0xFF171B24)
val BoardRimBorder = Color(0xFF282F3D)

// Recessed tactile board wells
val CellSurface = Color(0xFF12161E)
val CellWellTop = Color(0xFF0A0D12)
val CellWellBottom = Color(0xFF171C26)
val CellSurfaceHighlight = Color(0xFF1A202B)
val CellBorder = Color(0xFF262D3B)
val CellBottomLipHighlight = Color(0x1FFFFFFF)

// Player X — vibrant emerald tactile resin
val PlayerXColor = Color(0xFF2EE58D)
val PlayerXHighlight = Color(0xFF7BFFBE)
val PlayerXShade = Color(0xFF12B266)
val PlayerXDeep = Color(0xFF0B5C35)
val PlayerXContainer = Color(0xFF122C23)
val PlayerXOnAccent = Color(0xFF062015)

// Player O — warm golden-amber tactile resin
val PlayerOColor = Color(0xFFFFCA3A)
val PlayerOHighlight = Color(0xFFFFE999)
val PlayerOShade = Color(0xFFE09710)
val PlayerODeep = Color(0xFF7A4E04)
val PlayerOContainer = Color(0xFF2F2612)
val PlayerOOnAccent = Color(0xFF241A02)

// Typography & chrome
val TextPrimary = Color(0xFFF4F6FA)
val TextSecondary = Color(0xFF9BA4B5)
val TextMuted = Color(0xFF667085)
val SubtleOutline = Color(0xFF2B3242)
val CardTopRim = Color(0x1AFFFFFF)

fun Player.accentColor(): Color = when (this) {
    Player.X -> PlayerXColor
    Player.O -> PlayerOColor
}

fun Player.highlightColor(): Color = when (this) {
    Player.X -> PlayerXHighlight
    Player.O -> PlayerOHighlight
}

fun Player.shadeColor(): Color = when (this) {
    Player.X -> PlayerXShade
    Player.O -> PlayerOShade
}

fun Player.deepColor(): Color = when (this) {
    Player.X -> PlayerXDeep
    Player.O -> PlayerODeep
}

fun Player.containerColor(): Color = when (this) {
    Player.X -> PlayerXContainer
    Player.O -> PlayerOContainer
}

fun Player.onAccentColor(): Color = when (this) {
    Player.X -> PlayerXOnAccent
    Player.O -> PlayerOOnAccent
}
