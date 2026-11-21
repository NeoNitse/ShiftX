package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GetDailyPuzzleUseCaseTest {

    private val handleCellTap = HandleCellTapUseCase()
    private val checkWinner = CheckWinnerUseCase()
    private val getDailyPuzzle = GetDailyPuzzleUseCase()

    @Test
    fun `every canonical seed has exact 3v3 setup no 1-move win and a forced win in 2 moves`() {
        val seeds = getDailyPuzzle.getCanonicalSeeds()
        assertTrue("Expected at least 9 canonical seeds", seeds.size >= 9)

        seeds.forEachIndexed { index, board ->
            assertForcedWinInTwo(
                board = board,
                label = "canonical seed #$index",
            )
        }
    }

    @Test
    fun `same dateKey and dayIndex deterministically returns the exact same puzzle`() {
        val first = getDailyPuzzle(dateKey = "2026-11-20", dayIndex = 323L)
        val second = getDailyPuzzle(dateKey = "2026-11-20", dayIndex = 323L)

        assertEquals(first, second)
        assertEquals("2026-11-20", first.dateKey)
        assertEquals(324, first.puzzleNumber)
        assertEquals(2, first.maxPlayerMoves)

        val initialState = first.toInitialGameState()
        assertEquals(GamePhase.MOVEMENT, initialState.phase)
        assertEquals(Player.X, initialState.currentPlayer)
        assertFalse(initialState.isGameOver)
    }

    @Test
    fun `30 consecutive daily puzzles are varied and every single one has a forced win in 2 moves`() {
        val boards = mutableListOf<List<Player?>>()

        for (day in 0L until 30L) {
            val dateKey = "2026-01-%02d".format(day + 1L)
            val puzzle = getDailyPuzzle(dateKey = dateKey, dayIndex = day)

            assertEquals((day + 1L).toInt(), puzzle.puzzleNumber)
            assertForcedWinInTwo(
                board = puzzle.initialBoard,
                label = "day $day ($dateKey)",
            )

            if (boards.isNotEmpty()) {
                assertNotEquals(
                    "Consecutive daily puzzles should not repeat on day $day",
                    boards.last(),
                    puzzle.initialBoard,
                )
            }
            boards.add(puzzle.initialBoard)
        }

        assertEquals("All 30 consecutive puzzles should be distinct", 30, boards.toSet().size)
    }

    @Test
    fun `entire symmetry-expanded pool of 60 boards passes mathematical mate-in-2 verification`() {
        val allBoards = getDailyPuzzle.getAllUniqueBoards()
        assertEquals(60, allBoards.size)
        assertEquals(60, allBoards.toSet().size)

        allBoards.forEachIndexed { idx, board ->
            assertForcedWinInTwo(board = board, label = "pool board #$idx")
        }
    }

    private fun assertForcedWinInTwo(board: List<Player?>, label: String) {
        assertEquals("$label: board size must be 9", GameState.BOARD_SIZE, board.size)
        assertEquals("$label: X must have 3 pieces", 3, board.count { it == Player.X })
        assertEquals("$label: O must have 3 pieces", 3, board.count { it == Player.O })
        assertNull("$label: board must not have an initial winner", checkWinner(board))

        val startState = GameState(
            board = board,
            currentPlayer = Player.X,
            phase = GamePhase.MOVEMENT,
        )

        val xFirstMoves = legalMovementMoves(startState, Player.X)
        assertEquals("$label: X must have 9 legal movement moves", 9, xFirstMoves.size)

        // Verify X cannot win immediately on move 1
        for ((fromX, toX) in xFirstMoves) {
            val afterX1 = applyMove(startState, fromX, toX)
            assertFalse(
                "$label: X should NOT win in 1 move ($fromX -> $toX)",
                afterX1.winner == Player.X,
            )
        }

        // Verify there exists at least one legal X move such that:
        // - O has NO immediate winning reply, AND
        // - After EVERY legal O reply, X has at least one immediate winning 2nd move.
        val hasForcedWin = xFirstMoves.any { (fromX, toX) ->
            val afterX1 = applyMove(startState, fromX, toX)
            if (afterX1.isGameOver) return@any false

            val oReplies = legalMovementMoves(afterX1, Player.O)
            if (oReplies.isEmpty()) return@any false

            oReplies.all { (fromO, toO) ->
                val afterO1 = applyMove(afterX1, fromO, toO)
                if (afterO1.winner == Player.O || afterO1.isDraw) return@all false

                val xSecondMoves = legalMovementMoves(afterO1, Player.X)
                xSecondMoves.any { (fromX2, toX2) ->
                    applyMove(afterO1, fromX2, toX2).winner == Player.X
                }
            }
        }

        assertTrue("$label: must have a forced win in 2 moves for X", hasForcedWin)
    }

    private fun legalMovementMoves(state: GameState, player: Player): List<Pair<Int, Int>> {
        val own = state.board.indices.filter { state.board[it] == player }
        val empty = state.board.indices.filter { state.board[it] == null }
        return own.flatMap { from -> empty.map { to -> from to to } }
    }

    private fun applyMove(state: GameState, from: Int, to: Int): GameState {
        val selected = handleCellTap(state, from)
        return handleCellTap(selected, to)
    }
}
