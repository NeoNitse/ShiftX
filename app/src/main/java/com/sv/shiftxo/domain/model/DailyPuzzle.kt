package com.sv.shiftxo.domain.model

data class DailyPuzzle(
    val dateKey: String,
    val puzzleNumber: Int,
    val initialBoard: List<Player?>,
    val maxPlayerMoves: Int = DEFAULT_MAX_MOVES,
) {
    init {
        require(initialBoard.size == GameState.BOARD_SIZE) {
            "DailyPuzzle board must have ${GameState.BOARD_SIZE} cells, got ${initialBoard.size}."
        }
        require(maxPlayerMoves > 0) {
            "maxPlayerMoves must be positive, got $maxPlayerMoves."
        }
    }

    fun toInitialGameState(): GameState {
        return GameState(
            board = initialBoard,
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
            gameMode = GameMode.VS_CPU,
        )
    }

    companion object {
        const val DEFAULT_MAX_MOVES = 2
    }
}
