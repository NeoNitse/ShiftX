package com.sv.shiftxo.presentation.state

import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player

data class GameUiState(
    val gameState: GameState = GameState(),
    val scoreX: Int = 0,
    val scoreO: Int = 0,
) {
    val remainingPiecesX: Int
        get() = (GameState.MAX_PIECES_PER_PLAYER - gameState.piecesCountFor(Player.X))
            .coerceAtLeast(0)

    val remainingPiecesO: Int
        get() = (GameState.MAX_PIECES_PER_PLAYER - gameState.piecesCountFor(Player.O))
            .coerceAtLeast(0)

    val isMovementSelectionActive: Boolean
        get() = gameState.phase == GamePhase.MOVEMENT &&
            gameState.selectedCellIndex != null &&
            !gameState.isGameOver
}
