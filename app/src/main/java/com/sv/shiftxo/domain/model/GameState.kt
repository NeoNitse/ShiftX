package com.sv.shiftxo.domain.model

data class GameState(
    val board: List<Player?> = List(BOARD_SIZE) { null },
    val currentPlayer: Player = Player.X,
    val phase: GamePhase = GamePhase.PLACEMENT,
    val selectedCellIndex: Int? = null,
    val winner: Player? = null,
    val winningLine: List<Int> = emptyList(),
    val drawReason: DrawReason? = null,
    val shiftMovesCount: Int = 0,
    val positionHistory: Map<String, Int> = emptyMap(),
    val currentPositionRepetitions: Int = 1,
    val gameMode: GameMode = GameMode.LOCAL_PVP,
    val variant: GameVariant = GameVariant.SHIFT,
    val timedOutPlayer: Player? = null,
) {
    init {
        require(board.size == BOARD_SIZE) {
            "Board must contain exactly $BOARD_SIZE cells, got ${board.size}."
        }
        require(selectedCellIndex == null || selectedCellIndex in 0 until BOARD_SIZE) {
            "selectedCellIndex must be null or in 0..${BOARD_SIZE - 1}, got $selectedCellIndex."
        }
        require(winningLine.isEmpty() || winningLine.size == MAX_PIECES_PER_PLAYER) {
            "winningLine must be empty or contain $MAX_PIECES_PER_PLAYER indices, got ${winningLine.size}."
        }
        require(shiftMovesCount >= 0) {
            "shiftMovesCount must be non-negative, got $shiftMovesCount."
        }
        require(currentPositionRepetitions >= 1) {
            "currentPositionRepetitions must be at least 1, got $currentPositionRepetitions."
        }
    }

    val isDraw: Boolean
        get() = drawReason != null

    val isGameOver: Boolean
        get() = winner != null || isDraw

    fun piecesCountFor(player: Player): Int = board.count { it == player }

    companion object {
        const val BOARD_SIZE = 9
        const val MAX_PIECES_PER_PLAYER = 3
        const val MAX_SHIFT_MOVES = 30
        const val REPETITION_DRAW_THRESHOLD = 3
    }
}
