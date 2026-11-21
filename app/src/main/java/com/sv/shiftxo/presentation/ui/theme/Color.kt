package com.sv.shiftxo.presentation.ui.theme

import androidx.compose.ui.graphics.Color
import com.sv.shiftxo.domain.model.Player

// Deep minimalist dark canvas & tactile hardware surfaces
val BackgroundDeep = Color(0xFF0C0E13)
val SurfaceElevated = Color(0xFF161A23)
val SurfaceElevatedTop = Color(0xFF1C212C)
val SurfaceElevatedBottom = Color(0xFF131720)

// Matte physical board chassis (deep obsidian contrast frame)
val BoardSurface = Color(0xFF10131B)
val BoardSurfaceTop = Color(0xFF161B25)
val BoardSurfaceBottom = Color(0xFF0B0E15)
val BoardRimHighlight = Color(0xFF3A4357)
val BoardRimShadow = Color(0xFF171B24)
val BoardRimBorder = Color(0xFF282F3D)

// Tactile graphite-slate board cells (crisp contrast against matte obsidian chassis)
val CellSurface = Color(0xFF1E2534)
val CellWellTop = Color(0xFF1A202E)
val CellWellBottom = Color(0xFF242C3E)
val CellSurfaceHighlight = Color(0xFF263044)
val CellBorder = Color(0xFF39445C)
val CellIdleRimTop = Color(0xFF3A455E)
val CellIdleRimBottom = Color(0xFF4F5D7A)
val CellBottomLipHighlight = Color(0x36DCE8FF)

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
val TextPrimary = Color(0xFFF6F8FC)
val TextHudBright = Color(0xFFCBD5E1)
val TextScoreInactive = Color(0xFFD6DDE9)
val TextSecondary = Color(0xFFB8C4D4)
val TextMuted = Color(0xFF8E9BB0)
val SubtleOutline = Color(0xFF2E3648)
val CardTopRim = Color(0x1FFFFFFF)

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
