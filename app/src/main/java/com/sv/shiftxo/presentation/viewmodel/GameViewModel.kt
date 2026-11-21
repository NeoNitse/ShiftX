package com.sv.shiftxo.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.domain.usecase.CheckWinnerUseCase
import com.sv.shiftxo.domain.usecase.HandleCellTapUseCase
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.UiPiece
import com.sv.shiftxo.presentation.state.toUiPieces
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class GameViewModel(
    private val checkWinnerUseCase: CheckWinnerUseCase,
    private val handleCellTapUseCase: HandleCellTapUseCase,
) : ViewModel() {

    constructor() : this(CheckWinnerUseCase())

    private constructor(checkWinnerUseCase: CheckWinnerUseCase) : this(
        checkWinnerUseCase = checkWinnerUseCase,
        handleCellTapUseCase = HandleCellTapUseCase(checkWinnerUseCase),
    )

    private var roundCounter: Int = 0
    private var landingCounter: Int = 0

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    fun onCellTap(index: Int) {
        _uiState.update { current ->
            val previousState = current.gameState
            if (previousState.isGameOver) return@update current

            val updatedGameState = handleCellTapUseCase(previousState, index)
            if (updatedGameState == previousState) return@update current

            val syncResult = syncPieces(
                currentPieces = current.pieces,
                previousBoard = previousState.board,
                updatedBoard = updatedGameState.board,
                roundId = roundCounter,
            )

            val winResult = if (updatedGameState.winner != null) {
                checkWinnerUseCase(updatedGameState.board)
            } else {
                null
            }
            val newWinner = winResult?.winner ?: updatedGameState.winner

            current.copy(
                gameState = updatedGameState,
                pieces = syncResult.pieces,
                lastLanding = syncResult.landingPulse ?: current.lastLanding,
                scoreX = if (newWinner == Player.X) current.scoreX + 1 else current.scoreX,
                scoreO = if (newWinner == Player.O) current.scoreO + 1 else current.scoreO,
                completedRounds = if (newWinner != null) current.completedRounds + 1 else current.completedRounds,
            )
        }
    }

    fun onPlayAgain() {
        roundCounter++
        _uiState.update { current ->
            current.copy(
                gameState = GameState(gameMode = current.gameState.gameMode),
                pieces = emptyList(),
                lastLanding = null,
            )
        }
    }

    fun onResetScores() {
        roundCounter++
        _uiState.update { current ->
            current.copy(
                gameState = GameState(gameMode = current.gameState.gameMode),
                pieces = emptyList(),
                lastLanding = null,
                scoreX = 0,
                scoreO = 0,
            )
        }
    }

    fun onToggleSound() {
        _uiState.update { current ->
            current.copy(isSoundEnabled = !current.isSoundEnabled)
        }
    }

    private data class PieceSyncResult(
        val pieces: List<UiPiece>,
        val landingPulse: LandingPulse?,
    )

    private fun syncPieces(
        currentPieces: List<UiPiece>,
        previousBoard: List<Player?>,
        updatedBoard: List<Player?>,
        roundId: Int,
    ): PieceSyncResult {
        if (previousBoard == updatedBoard) {
            return PieceSyncResult(pieces = currentPieces, landingPulse = null)
        }

        val removedIndices = mutableListOf<Int>()
        val addedIndices = mutableListOf<Int>()

        for (i in updatedBoard.indices) {
            val previous = previousBoard[i]
            val next = updatedBoard[i]
            if (previous != next) {
                if (previous != null && next == null) removedIndices.add(i)
                if (previous == null && next != null) addedIndices.add(i)
            }
        }

        // Movement: preserve exact piece identity and update only its cellIndex
        if (removedIndices.size == 1 && addedIndices.size == 1) {
            val fromIndex = removedIndices.first()
            val toIndex = addedIndices.first()
            val movedPlayer = updatedBoard[toIndex]
            if (movedPlayer != null) {
                var moved = false
                val updated = currentPieces.map { piece ->
                    if (!moved && piece.cellIndex == fromIndex && piece.player == movedPlayer) {
                        moved = true
                        piece.copy(cellIndex = toIndex)
                    } else {
                        piece
                    }
                }
                if (moved) {
                    return PieceSyncResult(
                        pieces = updated,
                        landingPulse = LandingPulse(
                            cellIndex = toIndex,
                            player = movedPlayer,
                            isMove = true,
                            sequence = ++landingCounter,
                        ),
                    )
                }
            }
        }

        // Placement: append a newly minted tracked piece with stable id
        if (removedIndices.isEmpty() && addedIndices.size == 1) {
            val toIndex = addedIndices.first()
            val addedPlayer = updatedBoard[toIndex]
            if (addedPlayer != null) {
                val sequence = currentPieces.count { it.player == addedPlayer } + 1
                val newPiece = UiPiece(
                    id = "r${roundId}_${addedPlayer.name}_$sequence",
                    player = addedPlayer,
                    cellIndex = toIndex,
                )
                return PieceSyncResult(
                    pieces = currentPieces + newPiece,
                    landingPulse = LandingPulse(
                        cellIndex = toIndex,
                        player = addedPlayer,
                        isMove = false,
                        sequence = ++landingCounter,
                    ),
                )
            }
        }

        // Fallback synchronization if state ever diverged unexpectedly
        return PieceSyncResult(
            pieces = GameState(board = updatedBoard).toUiPieces(roundId = roundId),
            landingPulse = null,
        )
    }
}
