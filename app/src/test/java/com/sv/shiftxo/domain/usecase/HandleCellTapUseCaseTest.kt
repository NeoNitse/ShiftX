package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.GameMode
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandleCellTapUseCaseTest {

    private val handleCellTap = HandleCellTapUseCase()

    @Test
    fun `initial placement puts X piece switches turn to O and stays in PLACEMENT`() {
        val initial = GameState()

        val afterFirstTap = handleCellTap(initial, 4)

        assertEquals(Player.X, afterFirstTap.board[4])
        assertEquals(1, afterFirstTap.piecesCountFor(Player.X))
        assertEquals(0, afterFirstTap.piecesCountFor(Player.O))
        assertEquals(Player.O, afterFirstTap.currentPlayer)
        assertEquals(GamePhase.PLACEMENT, afterFirstTap.phase)
        assertNull(afterFirstTap.selectedCellIndex)
        assertNull(afterFirstTap.winner)
        assertTrue(afterFirstTap.winningLine.isEmpty())
        assertEquals(GameMode.LOCAL_PVP, afterFirstTap.gameMode)
    }

    @Test
    fun `win during placement phase for X immediately ends game with winning line`() {
        // X: 0, 1 | O: 3, 4 -> X places at 2 and wins [0, 1, 2]
        var state = GameState()
        state = handleCellTap(state, 0) // X
        state = handleCellTap(state, 3) // O
        state = handleCellTap(state, 1) // X
        state = handleCellTap(state, 4) // O
        state = handleCellTap(state, 2) // X wins

        assertTrue(state.isGameOver)
        assertEquals(Player.X, state.winner)
        assertEquals(listOf(0, 1, 2), state.winningLine)
        assertEquals(GamePhase.PLACEMENT, state.phase)
        assertNull(state.selectedCellIndex)
    }

    @Test
    fun `win during placement phase for O on 6th placement immediately ends game`() {
        // X: 0, 1, 5 | O: 2, 4 -> O places at 6 and wins diagonal [2, 4, 6]
        var state = GameState()
        state = handleCellTap(state, 0) // X
        state = handleCellTap(state, 2) // O
        state = handleCellTap(state, 1) // X
        state = handleCellTap(state, 4) // O
        state = handleCellTap(state, 5) // X (3 pieces, no win)
        assertEquals(GamePhase.PLACEMENT, state.phase)
        assertEquals(Player.O, state.currentPlayer)

        state = handleCellTap(state, 6) // O places 3rd piece and wins

        assertTrue(state.isGameOver)
        assertEquals(Player.O, state.winner)
        assertEquals(listOf(2, 4, 6), state.winningLine)
        assertEquals(GamePhase.PLACEMENT, state.phase)
    }

    @Test
    fun `transition to MOVEMENT happens only after both players have placed 3 pieces`() {
        // Placement sequence without a winner:
        // X: 0, 4, 5 | O: 1, 2, 3
        // Board after 6 placements:
        // X O O
        // O X X
        // . . .
        var state = GameState()
        state = handleCellTap(state, 0) // X (1)
        state = handleCellTap(state, 1) // O (1)
        state = handleCellTap(state, 4) // X (2)
        state = handleCellTap(state, 2) // O (2)
        state = handleCellTap(state, 5) // X (3) -> O still only has 2 pieces

        assertEquals(GamePhase.PLACEMENT, state.phase)
        assertEquals(Player.O, state.currentPlayer)
        assertFalse(state.isGameOver)

        state = handleCellTap(state, 3) // O (3) -> both players now have 3 pieces

        assertEquals(GamePhase.MOVEMENT, state.phase)
        assertEquals(Player.X, state.currentPlayer)
        assertEquals(3, state.piecesCountFor(Player.X))
        assertEquals(3, state.piecesCountFor(Player.O))
        assertNull(state.selectedCellIndex)
        assertFalse(state.isGameOver)
    }

    @Test
    fun `movement phase supports selecting deselecting and switching own piece`() {
        val movementState = createMovementState(currentPlayer = Player.X)

        // Select own piece at 0
        val selected = handleCellTap(movementState, 0)
        assertEquals(0, selected.selectedCellIndex)
        assertEquals(Player.X, selected.currentPlayer)

        // Switch selection to another own piece at 4
        val switched = handleCellTap(selected, 4)
        assertEquals(4, switched.selectedCellIndex)
        assertEquals(Player.X, switched.currentPlayer)

        // Tap selected piece again to deselect
        val deselected = handleCellTap(switched, 4)
        assertNull(deselected.selectedCellIndex)
        assertEquals(Player.X, deselected.currentPlayer)
        assertEquals(movementState.board, deselected.board)
    }

    @Test
    fun `movement phase allows free movement to any non-adjacent empty cell`() {
        // X at 0, 4, 5 | O at 1, 2, 3 | empty: 6, 7, 8
        // Move X from top-left corner (0) to bottom-right corner (8) — non-adjacent!
        var state = createMovementState(currentPlayer = Player.X)

        state = handleCellTap(state, 0) // Select X at 0
        assertEquals(0, state.selectedCellIndex)

        state = handleCellTap(state, 8) // Move X to non-adjacent empty cell 8

        assertNull(state.board[0])
        assertEquals(Player.X, state.board[8])
        assertEquals(3, state.piecesCountFor(Player.X))
        assertEquals(3, state.piecesCountFor(Player.O))
        assertNull(state.selectedCellIndex)
        assertEquals(Player.O, state.currentPlayer)
        assertEquals(GamePhase.MOVEMENT, state.phase)
        assertFalse(state.isGameOver)
    }

    @Test
    fun `invalid taps are rejected and leave state unchanged`() {
        // 1. Out of bounds indices
        val initial = GameState()
        assertEquals(initial, handleCellTap(initial, -1))
        assertEquals(initial, handleCellTap(initial, 9))

        // 2. Tapping occupied cell during PLACEMENT (opponent or own)
        val afterX = handleCellTap(initial, 4) // X at 4, O's turn
        assertEquals(afterX, handleCellTap(afterX, 4)) // O taps X's cell
        val afterO = handleCellTap(afterX, 0) // O at 0, X's turn
        assertEquals(afterO, handleCellTap(afterO, 4)) // X taps own cell
        assertEquals(afterO, handleCellTap(afterO, 0)) // X taps O's cell

        // 3. Tapping empty cell in MOVEMENT without selecting a piece first
        val movementState = createMovementState(currentPlayer = Player.X)
        assertEquals(movementState, handleCellTap(movementState, 6))

        // 4. Tapping opponent piece in MOVEMENT (without selection and with selection)
        assertEquals(movementState, handleCellTap(movementState, 1)) // O's piece
        val withSelection = handleCellTap(movementState, 0) // Select X's piece at 0
        assertEquals(withSelection, handleCellTap(withSelection, 1)) // Tap O's piece -> keeps selection

        // 5. Any tap after game is over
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
        assertEquals(wonState, handleCellTap(wonState, 5))
        assertEquals(wonState, handleCellTap(wonState, 0))
    }

    @Test
    fun `win during movement phase records winner and winning line and blocks further taps`() {
        // Board:
        // X O O   (0, 1, 2)
        // O X X   (3, 4, 5)
        // . . .   (6, 7, 8)
        // X moves from 5 to 8 -> diagonal [0, 4, 8] wins!
        var state = createMovementState(currentPlayer = Player.X)

        state = handleCellTap(state, 5) // Select X at 5
        state = handleCellTap(state, 8) // Move X to 8 -> wins [0, 4, 8]

        assertTrue(state.isGameOver)
        assertEquals(Player.X, state.winner)
        assertEquals(listOf(0, 4, 8), state.winningLine)
        assertNull(state.board[5])
        assertEquals(Player.X, state.board[8])
        assertNull(state.selectedCellIndex)
        assertEquals(GamePhase.MOVEMENT, state.phase)

        // Further taps are ignored
        val afterExtraTap = handleCellTap(state, 6)
        assertEquals(state, afterExtraTap)
    }

    @Test
    fun `full match flow from empty board through placement and movement to O victory`() {
        var state = GameState(gameMode = GameMode.VS_CPU)

        // Placement (no winner):
        // X: 0, 4, 5 | O: 1, 2, 3
        state = handleCellTap(state, 0) // X
        state = handleCellTap(state, 1) // O
        state = handleCellTap(state, 4) // X
        state = handleCellTap(state, 2) // O
        state = handleCellTap(state, 5) // X
        state = handleCellTap(state, 3) // O -> enters MOVEMENT, X's turn
        assertEquals(GamePhase.MOVEMENT, state.phase)
        assertEquals(Player.X, state.currentPlayer)

        // X moves 0 -> 7 (frees cell 0!)
        // Board becomes:
        // . O O
        // O X X
        // . X .
        state = handleCellTap(state, 0)
        state = handleCellTap(state, 7)
        assertEquals(Player.O, state.currentPlayer)
        assertFalse(state.isGameOver)

        // O moves 3 -> 0 -> wins top row [0, 1, 2]!
        state = handleCellTap(state, 3)
        state = handleCellTap(state, 0)

        assertTrue(state.isGameOver)
        assertEquals(Player.O, state.winner)
        assertEquals(listOf(0, 1, 2), state.winningLine)
        assertEquals(GameMode.VS_CPU, state.gameMode)
    }

    private fun createMovementState(currentPlayer: Player): GameState {
        // X O O
        // O X X
        // . . .
        return GameState(
            board = listOf(
                Player.X, Player.O, Player.O,
                Player.O, Player.X, Player.X,
                null, null, null,
            ),
            currentPlayer = currentPlayer,
            phase = GamePhase.MOVEMENT,
        )
    }
}
