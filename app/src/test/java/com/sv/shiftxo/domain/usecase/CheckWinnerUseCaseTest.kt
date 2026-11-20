package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CheckWinnerUseCaseTest {

    private val checkWinner = CheckWinnerUseCase()

    @Test
    fun `empty board returns null`() {
        val board = List<Player?>(GameState.BOARD_SIZE) { null }
        assertNull(checkWinner(board))
    }

    @Test
    fun `non-winning board with 3 pieces per player returns null`() {
        // X O X
        // O X O
        // . . .
        val board = listOf(
            Player.X, Player.O, Player.X,
            Player.O, Player.X, Player.O,
            null, null, null,
        )
        assertNull(checkWinner(board))
    }

    @Test
    fun `all 8 winning lines are detected for player X`() {
        for (expectedLine in CheckWinnerUseCase.WINNING_LINES) {
            val board = MutableList<Player?>(GameState.BOARD_SIZE) { null }
            expectedLine.forEach { index -> board[index] = Player.X }

            val result = checkWinner(board)

            assertEquals(WinResult(Player.X, expectedLine), result)
        }
    }

    @Test
    fun `all 8 winning lines are detected for player O`() {
        for (expectedLine in CheckWinnerUseCase.WINNING_LINES) {
            val board = MutableList<Player?>(GameState.BOARD_SIZE) { null }
            expectedLine.forEach { index -> board[index] = Player.O }

            val result = checkWinner(board)

            assertEquals(WinResult(Player.O, expectedLine), result)
        }
    }

    @Test
    fun `board with invalid size returns null`() {
        val shortBoard = listOf(Player.X, Player.X, Player.X)
        assertNull(checkWinner(shortBoard))
    }
}
