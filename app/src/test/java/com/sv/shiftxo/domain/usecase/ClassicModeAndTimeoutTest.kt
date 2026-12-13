package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ClassicModeAndTimeoutTest {

    private val handleCellTap = HandleCellTapUseCase()
    private val applyTimeout = ApplyTimeoutUseCase()
    private val computeCpuMove = ComputeCpuMoveUseCase(
        handleCellTapUseCase = handleCellTap,
        random = Random(42),
    )

    @Test
    fun `classic variant allows more than 3 pieces per player and wins without ever entering MOVEMENT`() {
        var state = GameState(variant = GameVariant.CLASSIC)

        // X: 0, 1, 5, 8 | O: 2, 3, 4
        // Final winning line for X: [2]? No -> let's play X: 0, 4, 2, 6 -> diagonal [2, 4, 6] on X's 4th piece
        state = handleCellTap(state, 0) // X (1)
        state = handleCellTap(state, 1) // O (1)
        state = handleCellTap(state, 4) // X (2)
        state = handleCellTap(state, 8) // O (2)
        state = handleCellTap(state, 2) // X (3)
        state = handleCellTap(state, 3) // O (3) -> in SHIFT this would enter MOVEMENT; CLASSIC stays PLACEMENT!

        assertEquals(GamePhase.PLACEMENT, state.phase)
        assertFalse(state.isGameOver)
        assertEquals(Player.X, state.currentPlayer)

        state = handleCellTap(state, 6) // X (4th piece) -> wins anti-diagonal [2, 4, 6]

        assertEquals(GamePhase.PLACEMENT, state.phase)
        assertTrue(state.isGameOver)
        assertEquals(Player.X, state.winner)
        assertEquals(listOf(2, 4, 6), state.winningLine)
        assertNull(state.drawReason)
        assertNull(state.timedOutPlayer)
    }

    @Test
    fun `classic variant ends in BOARD_FULL draw when all 9 cells are filled without a winner`() {
        // Known drawn 3x3 board:
        // X O X
        // X O O
        // O X X
        var state = GameState(variant = GameVariant.CLASSIC)
        val moves = listOf(0, 1, 2, 4, 3, 5, 7, 6, 8)
        for (cell in moves) {
            state = handleCellTap(state, cell)
        }

        assertEquals(GamePhase.PLACEMENT, state.phase)
        assertTrue(state.isGameOver)
        assertTrue(state.isDraw)
        assertEquals(DrawReason.BOARD_FULL, state.drawReason)
        assertNull(state.winner)
        assertTrue(state.winningLine.isEmpty())
    }

    @Test
    fun `ApplyTimeoutUseCase awards win to opponent and records timedOutPlayer`() {
        val activeState = GameState(
            board = listOf(
                Player.X, Player.O, null,
                null, Player.X, null,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.PLACEMENT,
            selectedCellIndex = 0,
            variant = GameVariant.SHIFT,
        )

        val timedOut = applyTimeout(activeState)

        assertTrue(timedOut.isGameOver)
        assertEquals(Player.O, timedOut.winner)
        assertEquals(Player.X, timedOut.timedOutPlayer)
        assertNull(timedOut.selectedCellIndex)
        assertTrue(timedOut.winningLine.isEmpty())
        assertNull(timedOut.drawReason)

        // Calling ApplyTimeoutUseCase on an already finished game is a no-op
        assertEquals(timedOut, applyTimeout(timedOut))
    }

    @Test
    fun `classic MASTER CPU takes immediate 1-move win and blocks immediate opponent threat`() {
        // 1. O has immediate win at cell 2 (O at 0, 1; X at 3, 4, 8)
        val winBoardState = GameState(
            board = listOf(
                Player.O, Player.O, null,
                Player.X, Player.X, null,
                null, null, Player.X,
            ),
            currentPlayer = Player.O,
            phase = GamePhase.PLACEMENT,
            variant = GameVariant.CLASSIC,
        )
        val winMove = computeCpuMove(winBoardState, CpuDifficulty.MASTER)
        assertNotNull(winMove)
        assertNull(winMove?.fromIndex)
        assertEquals(2, winMove?.toIndex)

        // 2. X threatens diagonal [0, 4, 8] (X at 0, 4; O at 1) -> MASTER O must block at 8
        val blockBoardState = GameState(
            board = listOf(
                Player.X, Player.O, null,
                null, Player.X, null,
                null, null, null,
            ),
            currentPlayer = Player.O,
            phase = GamePhase.PLACEMENT,
            variant = GameVariant.CLASSIC,
        )
        val blockMove = computeCpuMove(blockBoardState, CpuDifficulty.MASTER)
        assertNotNull(blockMove)
        assertNull(blockMove?.fromIndex)
        assertEquals(8, blockMove?.toIndex)
    }
}
