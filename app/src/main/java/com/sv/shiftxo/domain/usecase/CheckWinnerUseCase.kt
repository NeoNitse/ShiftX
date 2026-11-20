package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player

data class WinResult(
    val winner: Player,
    val winningLine: List<Int>,
)

class CheckWinnerUseCase {

    operator fun invoke(board: List<Player?>): WinResult? {
        if (board.size != GameState.BOARD_SIZE) return null

        for (line in WINNING_LINES) {
            val candidate = board[line[0]] ?: continue
            if (board[line[1]] == candidate && board[line[2]] == candidate) {
                return WinResult(
                    winner = candidate,
                    winningLine = line,
                )
            }
        }
        return null
    }

    companion object {
        val WINNING_LINES: List<List<Int>> = listOf(
            // Horizontal
            listOf(0, 1, 2),
            listOf(3, 4, 5),
            listOf(6, 7, 8),
            // Vertical
            listOf(0, 3, 6),
            listOf(1, 4, 7),
            listOf(2, 5, 8),
            // Diagonal
            listOf(0, 4, 8),
            listOf(2, 4, 6),
        )
    }
}
