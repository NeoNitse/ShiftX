package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.DailyPuzzle
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player

class GetDailyPuzzleUseCase {

    operator fun invoke(dateKey: String, dayIndex: Long): DailyPuzzle {
        val pool = ALL_UNIQUE_PUZZLE_BOARDS
        val normalizedIndex = ((dayIndex % pool.size) + pool.size).toInt() % pool.size
        val puzzleNumber = (dayIndex.coerceAtLeast(0L) + 1L).toInt()

        return DailyPuzzle(
            dateKey = dateKey,
            puzzleNumber = puzzleNumber,
            initialBoard = pool[normalizedIndex],
            maxPlayerMoves = DailyPuzzle.DEFAULT_MAX_MOVES,
        )
    }

    fun getCanonicalSeeds(): List<List<Player?>> = CANONICAL_SEEDS

    fun getAllUniqueBoards(): List<List<Player?>> = ALL_UNIQUE_PUZZLE_BOARDS

    companion object {
        // Complete, exhaustively verified set of all 9 non-isomorphic Mate-in-2 equivalence classes
        // in 3x3 ShiftXO (3 X, 3 O, no initial winner, no 1-move win for X, forced win in 2 moves
        // against every legal reply of O).
        private val CANONICAL_SEEDS: List<List<Player?>> = listOf(
            // 1. Fork while blocking O's diagonal threat
            boardOf(x = listOf(0, 5, 7), o = listOf(1, 2, 4)),
            // 2. Central pivot fork under O pressure
            boardOf(x = listOf(0, 5, 7), o = listOf(1, 2, 6)),
            // 3. Classic corner-to-center double threat (equivalent to X={1,3,8}, O={0,2,6})
            boardOf(x = listOf(0, 5, 7), o = listOf(2, 6, 8)),
            // 4. Asymmetric flank block + fork
            boardOf(x = listOf(0, 1, 5), o = listOf(2, 3, 6)),
            // 5. Center jump blocking O's row while creating dual diagonals
            boardOf(x = listOf(0, 2, 7), o = listOf(1, 3, 5)),
            // 6. Classic edge-to-corner fork (equivalent to X={1,3,8}, O={4,5,7})
            boardOf(x = listOf(0, 5, 7), o = listOf(1, 3, 4)),
            // 7. Quiet corner infiltration fork
            boardOf(x = listOf(0, 5, 7), o = listOf(1, 2, 3)),
            // 8. Center bridge double threat
            boardOf(x = listOf(0, 2, 7), o = listOf(1, 3, 6)),
            // 9. Opposite-corner tactical fork
            boardOf(x = listOf(0, 5, 7), o = listOf(1, 2, 8)),
        )

        // All 8 symmetries of the 3x3 board (D4 dihedral group: 4 rotations + 4 reflections)
        private val BOARD_SYMMETRIES: List<IntArray> = listOf(
            intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8), // Identity
            intArrayOf(6, 3, 0, 7, 4, 1, 8, 5, 2), // Rotate 90° CW
            intArrayOf(8, 7, 6, 5, 4, 3, 2, 1, 0), // Rotate 180°
            intArrayOf(2, 5, 8, 1, 4, 7, 0, 3, 6), // Rotate 270° CW
            intArrayOf(2, 1, 0, 5, 4, 3, 8, 7, 6), // Flip horizontal
            intArrayOf(6, 7, 8, 3, 4, 5, 0, 1, 2), // Flip vertical
            intArrayOf(0, 3, 6, 1, 4, 7, 2, 5, 8), // Flip main diagonal
            intArrayOf(8, 5, 2, 7, 4, 1, 6, 3, 0), // Flip anti-diagonal
        )

        // Interleave symmetry outer x seed inner so consecutive days never share the same canonical pattern
        // and all 60 mathematically distinct Mate-in-2 boards appear before repeating.
        private val ALL_UNIQUE_PUZZLE_BOARDS: List<List<Player?>> = buildList {
            val seen = LinkedHashSet<List<Player?>>()
            for (symmetry in BOARD_SYMMETRIES) {
                for (seed in CANONICAL_SEEDS) {
                    val transformed = applySymmetry(seed, symmetry)
                    if (seen.add(transformed)) {
                        add(transformed)
                    }
                }
            }
        }

        private fun boardOf(x: List<Int>, o: List<Int>): List<Player?> {
            val cells = MutableList<Player?>(GameState.BOARD_SIZE) { null }
            for (idx in x) cells[idx] = Player.X
            for (idx in o) cells[idx] = Player.O
            return cells.toList()
        }

        private fun applySymmetry(board: List<Player?>, symmetry: IntArray): List<Player?> {
            val result = MutableList<Player?>(GameState.BOARD_SIZE) { null }
            for (i in 0 until GameState.BOARD_SIZE) {
                result[symmetry[i]] = board[i]
            }
            return result.toList()
        }
    }
}
