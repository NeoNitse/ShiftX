package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.GameState

class ApplyTimeoutUseCase {

    operator fun invoke(state: GameState): GameState {
        if (state.isGameOver) return state

        return state.copy(
            selectedCellIndex = null,
            winner = state.currentPlayer.opponent(),
            winningLine = emptyList(),
            drawReason = null,
            timedOutPlayer = state.currentPlayer,
        )
    }
}
