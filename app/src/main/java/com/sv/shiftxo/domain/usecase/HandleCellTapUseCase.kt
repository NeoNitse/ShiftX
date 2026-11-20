package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState

class HandleCellTapUseCase(
    private val checkWinnerUseCase: CheckWinnerUseCase = CheckWinnerUseCase(),
) {

    operator fun invoke(state: GameState, cellIndex: Int): GameState {
        if (state.isGameOver) return state
        if (cellIndex !in 0 until GameState.BOARD_SIZE) return state

        return when (state.phase) {
            GamePhase.PLACEMENT -> handlePlacement(state, cellIndex)
            GamePhase.MOVEMENT -> handleMovement(state, cellIndex)
        }
    }

    private fun handlePlacement(state: GameState, cellIndex: Int): GameState {
        if (state.board[cellIndex] != null) return state
        if (state.piecesCountFor(state.currentPlayer) >= GameState.MAX_PIECES_PER_PLAYER) {
            return state
        }

        val updatedBoard = state.board.toMutableList().apply {
            this[cellIndex] = state.currentPlayer
        }.toList()

        val winResult = checkWinnerUseCase(updatedBoard)
        if (winResult != null) {
            return state.copy(
                board = updatedBoard,
                selectedCellIndex = null,
                winner = winResult.winner,
                winningLine = winResult.winningLine,
            )
        }

        val nextPlayer = state.currentPlayer.opponent()
        val nextPhase = if (updatedBoard.count { it == nextPlayer } >= GameState.MAX_PIECES_PER_PLAYER) {
            GamePhase.MOVEMENT
        } else {
            GamePhase.PLACEMENT
        }

        return state.copy(
            board = updatedBoard,
            currentPlayer = nextPlayer,
            phase = nextPhase,
            selectedCellIndex = null,
        )
    }

    private fun handleMovement(state: GameState, cellIndex: Int): GameState {
        val tappedCell = state.board[cellIndex]

        if (tappedCell == state.currentPlayer) {
            val updatedSelection = if (state.selectedCellIndex == cellIndex) {
                null
            } else {
                cellIndex
            }
            return state.copy(selectedCellIndex = updatedSelection)
        }

        if (tappedCell != null) {
            return state
        }

        val selectedIndex = state.selectedCellIndex ?: return state
        if (state.board[selectedIndex] != state.currentPlayer) {
            return state.copy(selectedCellIndex = null)
        }

        val updatedBoard = state.board.toMutableList().apply {
            this[selectedIndex] = null
            this[cellIndex] = state.currentPlayer
        }.toList()

        val winResult = checkWinnerUseCase(updatedBoard)
        if (winResult != null) {
            return state.copy(
                board = updatedBoard,
                selectedCellIndex = null,
                winner = winResult.winner,
                winningLine = winResult.winningLine,
            )
        }

        return state.copy(
            board = updatedBoard,
            currentPlayer = state.currentPlayer.opponent(),
            selectedCellIndex = null,
        )
    }
}
