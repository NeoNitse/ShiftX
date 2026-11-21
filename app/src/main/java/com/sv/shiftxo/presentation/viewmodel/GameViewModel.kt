package com.sv.shiftxo.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.domain.usecase.CheckWinnerUseCase
import com.sv.shiftxo.domain.usecase.HandleCellTapUseCase
import com.sv.shiftxo.presentation.state.GameFeedbackEvent
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.UiPiece
import com.sv.shiftxo.presentation.state.toUiPieces
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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
    private var roundMoveCount: Int = 0

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<GameFeedbackEvent>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<GameFeedbackEvent> = _feedbackEvents.asSharedFlow()

    fun onCellTap(index: Int) {
        var eventsToEmit: List<GameFeedbackEvent> = emptyList()
        var moveCompleted = false

        _uiState.update { current ->
            eventsToEmit = emptyList()
            moveCompleted = false

            val previousState = current.gameState
            if (previousState.isGameOver) return@update current

            val updatedGameState = handleCellTapUseCase(previousState, index)
            if (updatedGameState == previousState) return@update current

            val syncResult = syncPieces(
                currentPieces = current.pieces,
                previousBoard = previousState.board,
                updatedBoard = updatedGameState.board,
                roundId = roundCounter,
                isDragDrop = false,
            )

            val landing = syncResult.landingPulse
            if (landing == null) {
                // Selection / deselection / switch in MOVEMENT phase
                eventsToEmit = listOf(GameFeedbackEvent.PieceSelected)
                return@update current.copy(gameState = updatedGameState)
            }

            moveCompleted = true
            val nextMoveStep = roundMoveCount + 1

            val winResult = if (updatedGameState.winner != null) {
                checkWinnerUseCase(updatedGameState.board)
            } else {
                null
            }
            val newWinner = winResult?.winner ?: updatedGameState.winner
            val isDrawEnded = updatedGameState.isDraw && newWinner == null

            eventsToEmit = buildList {
                if (landing.isMove) {
                    add(GameFeedbackEvent.PieceMoved(nextMoveStep))
                } else {
                    add(GameFeedbackEvent.PiecePlaced(nextMoveStep))
                }
                if (newWinner != null) {
                    add(GameFeedbackEvent.RoundWon(newWinner))
                } else if (isDrawEnded) {
                    add(GameFeedbackEvent.RoundDrawn)
                }
            }

            current.copy(
                gameState = updatedGameState,
                pieces = syncResult.pieces,
                lastLanding = landing,
                scoreX = if (newWinner == Player.X) current.scoreX + 1 else current.scoreX,
                scoreO = if (newWinner == Player.O) current.scoreO + 1 else current.scoreO,
                draws = if (isDrawEnded) current.draws + 1 else current.draws,
                completedRounds = if (newWinner != null || isDrawEnded) {
                    current.completedRounds + 1
                } else {
                    current.completedRounds
                },
            )
        }

        if (moveCompleted) {
            roundMoveCount++
        }
        eventsToEmit.forEach { _feedbackEvents.tryEmit(it) }
    }

    fun onDragPickup() {
        _feedbackEvents.tryEmit(GameFeedbackEvent.PieceSelected)
    }

    fun onDragInvalidDrop() {
        _feedbackEvents.tryEmit(GameFeedbackEvent.InvalidAction)
    }

    fun onDragMove(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return

        var eventsToEmit: List<GameFeedbackEvent> = emptyList()
        var moveCompleted = false

        _uiState.update { current ->
            eventsToEmit = emptyList()
            moveCompleted = false

            val previousState = current.gameState
            if (previousState.isGameOver || previousState.phase != GamePhase.MOVEMENT) {
                return@update current
            }
            if (previousState.board.getOrNull(fromIndex) != previousState.currentPlayer) {
                eventsToEmit = listOf(GameFeedbackEvent.InvalidAction)
                return@update current
            }

            // Select fromIndex via HandleCellTapUseCase if not already selected
            val stateWithSelection = if (previousState.selectedCellIndex == fromIndex) {
                previousState
            } else {
                handleCellTapUseCase(previousState, fromIndex)
            }

            // Perform move to toIndex via HandleCellTapUseCase
            val updatedGameState = handleCellTapUseCase(stateWithSelection, toIndex)

            if (updatedGameState.board == previousState.board) {
                eventsToEmit = listOf(GameFeedbackEvent.InvalidAction)
                return@update current
            }

            val syncResult = syncPieces(
                currentPieces = current.pieces,
                previousBoard = previousState.board,
                updatedBoard = updatedGameState.board,
                roundId = roundCounter,
                isDragDrop = true,
            )

            moveCompleted = true
            val nextMoveStep = roundMoveCount + 1

            val winResult = if (updatedGameState.winner != null) {
                checkWinnerUseCase(updatedGameState.board)
            } else {
                null
            }
            val newWinner = winResult?.winner ?: updatedGameState.winner
            val isDrawEnded = updatedGameState.isDraw && newWinner == null

            eventsToEmit = buildList {
                add(GameFeedbackEvent.PieceMoved(nextMoveStep))
                if (newWinner != null) {
                    add(GameFeedbackEvent.RoundWon(newWinner))
                } else if (isDrawEnded) {
                    add(GameFeedbackEvent.RoundDrawn)
                }
            }

            current.copy(
                gameState = updatedGameState,
                pieces = syncResult.pieces,
                lastLanding = syncResult.landingPulse ?: current.lastLanding,
                scoreX = if (newWinner == Player.X) current.scoreX + 1 else current.scoreX,
                scoreO = if (newWinner == Player.O) current.scoreO + 1 else current.scoreO,
                draws = if (isDrawEnded) current.draws + 1 else current.draws,
                completedRounds = if (newWinner != null || isDrawEnded) {
                    current.completedRounds + 1
                } else {
                    current.completedRounds
                },
            )
        }

        if (moveCompleted) {
            roundMoveCount++
        }
        eventsToEmit.forEach { _feedbackEvents.tryEmit(it) }
    }

    fun onPlayAgain() {
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            val nextStarter = current.startingPlayer.opponent()
            current.copy(
                gameState = GameState(
                    currentPlayer = nextStarter,
                    gameMode = current.gameState.gameMode,
                ),
                pieces = emptyList(),
                lastLanding = null,
                startingPlayer = nextStarter,
            )
        }
    }

    fun onResetScores() {
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = GameState(
                    currentPlayer = Player.X,
                    gameMode = current.gameState.gameMode,
                ),
                pieces = emptyList(),
                lastLanding = null,
                scoreX = 0,
                scoreO = 0,
                draws = 0,
                startingPlayer = Player.X,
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
        isDragDrop: Boolean,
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
                            isDragDrop = isDragDrop,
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
                        isDragDrop = false,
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
