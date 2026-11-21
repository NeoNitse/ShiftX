package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.CpuMove
import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ComputeCpuMoveUseCaseTest {

    private val handleCellTap = HandleCellTapUseCase()

    private fun createUseCase(seed: Long = 42L): ComputeCpuMoveUseCase {
        return ComputeCpuMoveUseCase(
            handleCellTapUseCase = handleCellTap,
            random = Random(seed),
        )
    }

    private fun applyCpuMove(state: GameState, move: CpuMove): GameState {
        return if (move.fromIndex == null) {
            handleCellTap(state, move.toIndex)
        } else {
            val selected = handleCellTap(state, move.fromIndex)
            handleCellTap(selected, move.toIndex)
        }
    }

    @Test
    fun `returns null when game is already over by win or draw`() {
        val wonState = GameState(
            board = listOf(
                Player.X, Player.X, Player.X,
                Player.O, Player.O, null,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.PLACEMENT,
            winner = Player.X,
            winningLine = listOf(0, 1, 2),
        )
        val drawState = GameState(
            board = listOf(
                Player.X, Player.O, Player.O,
                Player.O, Player.X, Player.X,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
            drawReason = DrawReason.MOVE_LIMIT,
            shiftMovesCount = GameState.MAX_SHIFT_MOVES,
        )

        val computeCpuMove = createUseCase()
        for (difficulty in CpuDifficulty.entries) {
            assertNull("Expected null for won state on $difficulty", computeCpuMove(wonState, difficulty))
            assertNull("Expected null for draw state on $difficulty", computeCpuMove(drawState, difficulty))
        }
    }

    @Test
    fun `always returns a valid legal move in PLACEMENT and MOVEMENT for all difficulties`() {
        val placementState = GameState(
            board = listOf(
                Player.X, null, null,
                null, Player.O, null,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.PLACEMENT,
        )
        // Include a pre-selected cell to verify internal selection sanitization
        val movementState = GameState(
            board = listOf(
                Player.X, Player.O, Player.O,
                Player.O, Player.X, Player.X,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
            selectedCellIndex = 0,
        )

        for (difficulty in CpuDifficulty.entries) {
            val computeCpuMove = createUseCase(seed = 42L)

            val placementMove = computeCpuMove(placementState, difficulty)
            assertNotNull("Expected legal placement move for $difficulty", placementMove)
            placementMove!!
            assertNull(placementMove.fromIndex)
            assertTrue(placementMove.toIndex in 0 until GameState.BOARD_SIZE)
            assertNull(placementState.board[placementMove.toIndex])

            val afterPlacement = applyCpuMove(placementState, placementMove)
            assertEquals(Player.X, afterPlacement.board[placementMove.toIndex])

            val movementMove = computeCpuMove(movementState, difficulty)
            assertNotNull("Expected legal movement move for $difficulty", movementMove)
            movementMove!!
            assertNotNull(movementMove.fromIndex)
            assertEquals(Player.X, movementState.board[movementMove.fromIndex!!])
            assertNull(movementState.board[movementMove.toIndex])
            assertNotEquals(movementMove.fromIndex, movementMove.toIndex)

            val cleanMovementState = movementState.copy(selectedCellIndex = null)
            val afterMovement = applyCpuMove(cleanMovementState, movementMove)
            assertNull(afterMovement.board[movementMove.fromIndex!!])
            assertEquals(Player.X, afterMovement.board[movementMove.toIndex])
        }
    }

    @Test
    fun `MEDIUM HARD and MASTER take immediate winning move in PLACEMENT`() {
        // X: 0, 1 | O: 3, 4 -> X wins immediately by placing at 2
        val state = GameState(
            board = listOf(
                Player.X, Player.X, null,
                Player.O, Player.O, null,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.PLACEMENT,
        )

        val expected = CpuMove(fromIndex = null, toIndex = 2)
        for (difficulty in listOf(CpuDifficulty.MEDIUM, CpuDifficulty.HARD, CpuDifficulty.MASTER)) {
            val move = createUseCase(seed = 42L)(state, difficulty)
            assertEquals("Expected immediate placement win on $difficulty", expected, move)
        }
    }

    @Test
    fun `MEDIUM HARD and MASTER take immediate winning move in MOVEMENT`() {
        // X O O (0, 1, 2)
        // O X X (3, 4, 5)
        // . . . (6, 7, 8)
        // Only immediate winning move for X is 5 -> 8 (diagonal [0, 4, 8])
        val state = GameState(
            board = listOf(
                Player.X, Player.O, Player.O,
                Player.O, Player.X, Player.X,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
        )

        val expected = CpuMove(fromIndex = 5, toIndex = 8)
        for (difficulty in listOf(CpuDifficulty.MEDIUM, CpuDifficulty.HARD, CpuDifficulty.MASTER)) {
            val move = createUseCase(seed = 42L)(state, difficulty)
            assertEquals("Expected immediate movement win on $difficulty", expected, move)
        }
    }

    @Test
    fun `HARD and MASTER block opponent immediate win threat in PLACEMENT and MOVEMENT`() {
        // 1. PLACEMENT: X threatens [0, 1, 2], O must place at 2
        val placementThreat = GameState(
            board = listOf(
                Player.X, Player.X, null,
                null, Player.O, null,
                null, null, null,
            ),
            currentPlayer = Player.O,
            phase = GamePhase.PLACEMENT,
        )

        // 2. MOVEMENT: O at {0, 1, 5} threatens [0, 1, 2] on cell 2; X at {3, 4, 8} has no win and must land on 2
        val movementThreat = GameState(
            board = listOf(
                Player.O, Player.O, null,
                Player.X, Player.X, Player.O,
                null, null, Player.X,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
        )

        for (difficulty in listOf(CpuDifficulty.HARD, CpuDifficulty.MASTER)) {
            val placementMove = createUseCase(seed = 42L)(placementThreat, difficulty)
            assertEquals("Expected placement block on $difficulty", CpuMove(null, 2), placementMove)

            val movementMove = createUseCase(seed = 42L)(movementThreat, difficulty)
            assertNotNull("Expected movement block on $difficulty", movementMove)
            assertEquals("Expected movement block landing on cell 2 for $difficulty", 2, movementMove!!.toIndex)
        }
    }

    @Test
    fun `MASTER avoids threefold repetition draw when winning alternative exists`() {
        // X O O (0, 1, 2)
        // O X X (3, 4, 5)
        // . . . (6, 7, 8)
        // Moving 5 -> 7 yields "XOOOX..X.|O"; pre-seed it with 2 occurrences so 5 -> 7 causes immediate draw,
        // while 5 -> 8 wins immediately [0, 4, 8].
        val state = GameState(
            board = listOf(
                Player.X, Player.O, Player.O,
                Player.O, Player.X, Player.X,
                null, null, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
            shiftMovesCount = 4,
            positionHistory = mapOf("XOOOX..X.|O" to 2),
        )

        val repeatingResult = applyCpuMove(state, CpuMove(fromIndex = 5, toIndex = 7))
        assertTrue(repeatingResult.isDraw)
        assertEquals(DrawReason.THREEFOLD_REPETITION, repeatingResult.drawReason)

        val masterMove = createUseCase(seed = 42L)(state, CpuDifficulty.MASTER)
        assertEquals(CpuMove(fromIndex = 5, toIndex = 8), masterMove)

        val resultingState = applyCpuMove(state, masterMove!!)
        assertFalse(resultingState.isDraw)
        assertEquals(Player.X, resultingState.winner)
        assertEquals(listOf(0, 4, 8), resultingState.winningLine)
    }

    @Test
    fun `MASTER avoids threefold repetition draw via Alpha-Beta when no 1-move win exists`() {
        // X O O (0, 1, 2)
        // O . X (3, 4, 5)
        // . X . (6, 7, 8)
        // Neither player has a 1-move win. Moving X: 5 -> 8 yields "XOOO...XX|O", which triggers
        // immediate THREEFOLD_REPETITION draw; MASTER must explore deeper and pick a non-drawing move.
        val state = GameState(
            board = listOf(
                Player.X, Player.O, Player.O,
                Player.O, null, Player.X,
                null, Player.X, null,
            ),
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
            shiftMovesCount = 4,
            positionHistory = mapOf("XOOO...XX|O" to 2),
        )

        val repeatingResult = applyCpuMove(state, CpuMove(fromIndex = 5, toIndex = 8))
        assertTrue(repeatingResult.isDraw)
        assertEquals(DrawReason.THREEFOLD_REPETITION, repeatingResult.drawReason)

        val masterMove = createUseCase(seed = 42L)(state, CpuDifficulty.MASTER)
        assertNotNull(masterMove)
        assertNotEquals(CpuMove(fromIndex = 5, toIndex = 8), masterMove)

        val resultingState = applyCpuMove(state, masterMove!!)
        assertFalse("MASTER should avoid unnecessary repetition draw", resultingState.isDraw)
    }

    @Test
    fun `MASTER vs HARD full automated match finishes cleanly without exceptions or infinite loops`() {
        val computeCpuMove = createUseCase(seed = 42L)
        var state = GameState()
        var movesPlayed = 0
        val maxPossibleMoves = GameState.MAX_PIECES_PER_PLAYER * 2 + GameState.MAX_SHIFT_MOVES

        while (!state.isGameOver && movesPlayed <= maxPossibleMoves) {
            val difficulty = if (state.currentPlayer == Player.X) {
                CpuDifficulty.MASTER
            } else {
                CpuDifficulty.HARD
            }
            val move = computeCpuMove(state, difficulty)
            assertNotNull("Move should not be null before game over at step $movesPlayed", move)

            val nextState = applyCpuMove(state, move!!)
            assertNotEquals("State must progress on step $movesPlayed", state.board, nextState.board)

            state = nextState
            movesPlayed++
        }

        assertTrue("Match must finish cleanly in win or draw", state.isGameOver)
        assertTrue(
            "End state must be either a winner or a draw",
            state.winner != null || state.isDraw,
        )
        assertTrue("Moves played ($movesPlayed) exceeded legal upper bound", movesPlayed <= maxPossibleMoves)
    }

    @Test
    fun `MASTER computes movement phase decision well under 100 ms`() {
        // Balanced non-immediate-win MOVEMENT position requiring full depth-6 Alpha-Beta search
        val state = GameState(
            board = listOf(
                Player.X, Player.O, null,
                null, Player.X, Player.O,
                Player.O, Player.X, null,
            ),
            currentPlayer = Player.O,
            phase = GamePhase.MOVEMENT,
            shiftMovesCount = 2,
        )

        val computeCpuMove = createUseCase(seed = 42L)
        // Warm up once to avoid cold classloading skew
        assertNotNull(computeCpuMove(state, CpuDifficulty.MASTER))

        val startNanos = System.nanoTime()
        val move = computeCpuMove(state, CpuDifficulty.MASTER)
        val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L

        assertNotNull(move)
        assertTrue("Expected MASTER move under 100 ms, took ${elapsedMs} ms", elapsedMs < 100L)
    }
}
