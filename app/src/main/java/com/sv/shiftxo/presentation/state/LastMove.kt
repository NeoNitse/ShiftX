package com.sv.shiftxo.presentation.state

import com.sv.shiftxo.domain.model.Player

data class LastMove(
    val pieceId: String,
    val fromIndex: Int?,
    val toIndex: Int,
    val player: Player,
    val isWinningMove: Boolean = false,
)
