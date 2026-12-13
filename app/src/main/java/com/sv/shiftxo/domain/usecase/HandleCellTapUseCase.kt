package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player

class HandleCellTapUseCase(
    private val checkWinnerUseCase: CheckWinnerUseCase = CheckWinnerUseCase(),
) {

    operator fun invoke(state: GameState, cellIndex: Int): GameState {
        if (state.isGameOver) return state
        if (cellIndex !in 0 until GameState.BOARD_SIZE) return state

        if (state.variant == GameVariant.CLASSIC) {
            return handleClassicPlacement(state, cellIndex)
        }

        return when (state.phase) {
            GamePhase.PLACEMENT -> handlePlacement(state, cellIndex)
            GamePhase.MOVEMENT -> handleMovement(state, cellIndex)
        }
    }

    private fun handleClassicPlacement(state: GameState, cellIndex: Int): GameState {
        if (state.board[cellIndex] != null) return state

        val updatedBoard = state.board.toMutableList().apply {
            this[cellIndex] = state.currentPlayer
        }.toList()

        val winResult = checkWinnerUseCase(updatedBoard)
        if (winResult != null) {
            return state.copy(
                board = updatedBoard,
                phase = GamePhase.PLACEMENT,
                selectedCellIndex = null,
                winner = winResult.winner,
                winningLine = winResult.winningLine,
                drawReason = null,
                timedOutPlayer = null,
            )
        }

        if (updatedBoard.none { it == null }) {
            return state.copy(
                board = updatedBoard,
                phase = GamePhase.PLACEMENT,
                selectedCellIndex = null,
                winner = null,
                winningLine = emptyList(),
                drawReason = DrawReason.BOARD_FULL,
                timedOutPlayer = null,
            )
        }

        return state.copy(
            board = updatedBoard,
            currentPlayer = state.currentPlayer.opponent(),
            phase = GamePhase.PLACEMENT,
            selectedCellIndex = null,
            drawReason = null,
            timedOutPlayer = null,
        )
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
                drawReason = null,
            )
        }

        val nextPlayer = state.currentPlayer.opponent()
        val nextPhase = if (updatedBoard.count { it == nextPlayer } >= GameState.MAX_PIECES_PER_PLAYER) {
            GamePhase.MOVEMENT
        } else {
            GamePhase.PLACEMENT
        }

        val initialHistory = if (nextPhase == GamePhase.MOVEMENT) {
            mapOf(positionKey(updatedBoard, nextPlayer) to 1)
        } else {
            state.positionHistory
        }

        return state.copy(
            board = updatedBoard,
            currentPlayer = nextPlayer,
            phase = nextPhase,
            selectedCellIndex = null,
            positionHistory = initialHistory,
            currentPositionRepetitions = 1,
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

        val nextShiftMovesCount = state.shiftMovesCount + 1

        // Victory always takes precedence over draw conditions (even on move 30 or 3rd repetition)
        val winResult = checkWinnerUseCase(updatedBoard)
        if (winResult != null) {
            return state.copy(
                board = updatedBoard,
                selectedCellIndex = null,
                winner = winResult.winner,
                winningLine = winResult.winningLine,
                drawReason = null,
                shiftMovesCount = nextShiftMovesCount,
            )
        }

        val nextPlayer = state.currentPlayer.opponent()
        val updatedHistory = state.positionHistory.toMutableMap()
        if (updatedHistory.isEmpty() && state.shiftMovesCount == 0) {
            val startingKey = positionKey(state.board, state.currentPlayer)
            updatedHistory[startingKey] = 1
        }

        val nextKey = positionKey(updatedBoard, nextPlayer)
        val occurrences = (updatedHistory[nextKey] ?: 0) + 1
        updatedHistory[nextKey] = occurrences

        val drawReason = when {
            occurrences >= GameState.REPETITION_DRAW_THRESHOLD -> DrawReason.THREEFOLD_REPETITION
            nextShiftMovesCount >= GameState.MAX_SHIFT_MOVES -> DrawReason.MOVE_LIMIT
            else -> null
        }

        return state.copy(
            board = updatedBoard,
            currentPlayer = nextPlayer,
            selectedCellIndex = null,
            drawReason = drawReason,
            shiftMovesCount = nextShiftMovesCount,
            positionHistory = updatedHistory.toMap(),
            currentPositionRepetitions = occurrences,
        )
    }

    private fun positionKey(board: List<Player?>, nextPlayer: Player): String {
        return buildString(GameState.BOARD_SIZE + 2) {
            for (cell in board) {
                append(
                    when (cell) {
                        Player.X -> 'X'
                        Player.O -> 'O'
                        null -> '.'
                    },
                )
            }
            append('|')
            append(nextPlayer.name)
        }
    }
}
