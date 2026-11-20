package com.sv.shiftxo.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.domain.usecase.CheckWinnerUseCase
import com.sv.shiftxo.domain.usecase.HandleCellTapUseCase
import com.sv.shiftxo.presentation.state.GameUiState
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

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    fun onCellTap(index: Int) {
        _uiState.update { current ->
            val previousState = current.gameState
            if (previousState.isGameOver) return@update current

            val updatedGameState = handleCellTapUseCase(previousState, index)
            if (updatedGameState == previousState) return@update current

            val winResult = if (updatedGameState.winner != null) {
                checkWinnerUseCase(updatedGameState.board)
            } else {
                null
            }
            val newWinner = winResult?.winner ?: updatedGameState.winner

            current.copy(
                gameState = updatedGameState,
                scoreX = if (newWinner == Player.X) current.scoreX + 1 else current.scoreX,
                scoreO = if (newWinner == Player.O) current.scoreO + 1 else current.scoreO,
            )
        }
    }

    fun onPlayAgain() {
        _uiState.update { current ->
            current.copy(
                gameState = GameState(gameMode = current.gameState.gameMode),
            )
        }
    }

    fun onResetScores() {
        _uiState.update { current ->
            GameUiState(
                gameState = GameState(gameMode = current.gameState.gameMode),
                scoreX = 0,
                scoreO = 0,
            )
        }
    }
}
