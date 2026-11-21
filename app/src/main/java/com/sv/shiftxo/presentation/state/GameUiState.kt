package com.sv.shiftxo.presentation.state

import com.sv.shiftxo.data.local.PlayerStats
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player

data class UiPiece(
    val id: String,
    val player: Player,
    val cellIndex: Int,
)

data class LandingPulse(
    val cellIndex: Int,
    val player: Player,
    val isMove: Boolean,
    val isDragDrop: Boolean = false,
    val sequence: Int,
)

data class GameUiState(
    val gameState: GameState = GameState(),
    val pieces: List<UiPiece> = emptyList(),
    val lastMove: LastMove? = null,
    val lastLanding: LandingPulse? = null,
    val matchConfig: MatchConfig = MatchConfig(),
    val scoreX: Int = 0,
    val scoreO: Int = 0,
    val draws: Int = 0,
    val startingPlayer: Player = Player.X,
    val isCpuThinking: Boolean = false,
    val seriesWinner: Player? = null,
    val seriesRoundsPlayed: Int = 0,
    val seriesTotalMoves: Int = 0,
    val isSoundEnabled: Boolean = true,
    val completedRounds: Int = 0,
    val playerStats: PlayerStats = PlayerStats(),
    val hasLoadedPreferences: Boolean = false,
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

    val showOnboardingHints: Boolean
        get() = completedRounds == 0

    val isCpuTurn: Boolean
        get() = matchConfig.mode == GameMode.VS_CPU &&
            gameState.currentPlayer == Player.O &&
            !gameState.isGameOver &&
            seriesWinner == null

    val isBoardInputEnabled: Boolean
        get() = !isCpuThinking && !isCpuTurn && !gameState.isGameOver && seriesWinner == null
}

fun GameState.toUiPieces(roundId: Int = 0): List<UiPiece> {
    var xCount = 0
    var oCount = 0
    return board.mapIndexedNotNull { index, player ->
        when (player) {
            Player.X -> UiPiece(
                id = "r${roundId}_X_${++xCount}",
                player = Player.X,
                cellIndex = index,
            )

            Player.O -> UiPiece(
                id = "r${roundId}_O_${++oCount}",
                player = Player.O,
                cellIndex = index,
            )

            null -> null
        }
    }
}
