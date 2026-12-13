package com.sv.shiftxo.presentation.state

import com.sv.shiftxo.data.local.PlayerStats
import com.sv.shiftxo.data.remote.OnlineRoomStatus
import com.sv.shiftxo.domain.model.DailyPuzzle
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player

enum class DailyChallengeStatus {
    IN_PROGRESS,
    SOLVED,
    FAILED,
}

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
    val isHapticsEnabled: Boolean = true,
    val reduceAnimations: Boolean = false,
    val hasSeenShiftTip: Boolean = false,
    val completedRounds: Int = 0,
    val playerStats: PlayerStats = PlayerStats(),
    val hasLoadedPreferences: Boolean = false,
    val isDailyChallengeMode: Boolean = false,
    val dailyPuzzle: DailyPuzzle? = null,
    val dailyMovesUsed: Int = 0,
    val dailyAttempts: Int = 1,
    val dailyStatus: DailyChallengeStatus = DailyChallengeStatus.IN_PROGRESS,
    val todayDateKey: String = "",
    val todayPuzzleNumber: Int = 1,
    val blitzTotalMs: Long = DEFAULT_BLITZ_TOTAL_MS,
    val blitzRemainingMs: Long = DEFAULT_BLITZ_TOTAL_MS,
    val isBlitzTimerActive: Boolean = false,
    val onlineState: OnlineUiState = OnlineUiState(),
) {
    companion object {
        const val DEFAULT_BLITZ_TOTAL_MS = 5_000L
    }
    val remainingPiecesX: Int
        get() = (GameState.MAX_PIECES_PER_PLAYER - gameState.piecesCountFor(Player.X))
            .coerceAtLeast(0)

    val remainingPiecesO: Int
        get() = (GameState.MAX_PIECES_PER_PLAYER - gameState.piecesCountFor(Player.O))
            .coerceAtLeast(0)

    val isMovementSelectionActive: Boolean
        get() = gameState.phase == GamePhase.MOVEMENT &&
            gameState.selectedCellIndex != null &&
            !gameState.isGameOver &&
            (!isDailyChallengeMode || dailyStatus == DailyChallengeStatus.IN_PROGRESS)

    val showOnboardingHints: Boolean
        get() = completedRounds == 0

    val dailyMovesRemaining: Int
        get() = ((dailyPuzzle?.maxPlayerMoves ?: DailyPuzzle.DEFAULT_MAX_MOVES) - dailyMovesUsed)
            .coerceAtLeast(0)

    val isTodayDailyCompleted: Boolean
        get() = todayDateKey.isNotEmpty() && playerStats.lastCompletedDailyDate == todayDateKey

    val isCpuTurn: Boolean
        get() = !onlineState.isOnlineMode &&
            (isDailyChallengeMode || matchConfig.mode == GameMode.VS_CPU) &&
            gameState.currentPlayer == Player.O &&
            !gameState.isGameOver &&
            seriesWinner == null &&
            (!isDailyChallengeMode || dailyStatus == DailyChallengeStatus.IN_PROGRESS)

    val isMyOnlineTurn: Boolean
        get() = onlineState.isOnlineMode &&
            onlineState.roomStatus == OnlineRoomStatus.JUGANDO &&
            !onlineState.isSubmittingMove &&
            !gameState.isGameOver &&
            onlineState.myPlayer == gameState.currentPlayer

    val isBoardInputEnabled: Boolean
        get() = if (onlineState.isOnlineMode) {
            isMyOnlineTurn
        } else {
            !isCpuThinking &&
                !isCpuTurn &&
                !gameState.isGameOver &&
                seriesWinner == null &&
                (!isDailyChallengeMode || dailyStatus == DailyChallengeStatus.IN_PROGRESS)
        }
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
