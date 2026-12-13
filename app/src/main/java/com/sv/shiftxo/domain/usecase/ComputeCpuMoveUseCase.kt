package com.sv.shiftxo.domain.usecase

import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.CpuMove
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class ComputeCpuMoveUseCase(
    private val handleCellTapUseCase: HandleCellTapUseCase = HandleCellTapUseCase(),
    private val random: Random = Random.Default,
) {

    operator fun invoke(state: GameState, difficulty: CpuDifficulty): CpuMove? {
        val cleanState = if (state.selectedCellIndex != null) {
            state.copy(selectedCellIndex = null)
        } else {
            state
        }

        if (cleanState.isGameOver) return null

        if (cleanState.variant == GameVariant.CLASSIC) {
            return computeClassicMove(cleanState, difficulty)
        }

        val legalMoves = generateLegalMoves(cleanState)
        if (legalMoves.isEmpty()) return null

        val cpuPlayer = cleanState.currentPlayer

        return when (difficulty) {
            CpuDifficulty.EASY -> computeEasyMove(cleanState, legalMoves, cpuPlayer)
            CpuDifficulty.MEDIUM -> computeMediumMove(cleanState, legalMoves, cpuPlayer)
            CpuDifficulty.HARD -> computeHardMove(cleanState, legalMoves, cpuPlayer)
            CpuDifficulty.MASTER -> computeMasterMove(cleanState, legalMoves, cpuPlayer)
        }
    }

    private fun computeClassicMove(state: GameState, difficulty: CpuDifficulty): CpuMove? {
        val emptyCells = buildList(GameState.BOARD_SIZE) {
            for (i in 0 until GameState.BOARD_SIZE) {
                if (state.board[i] == null) add(i)
            }
        }
        if (emptyCells.isEmpty()) return null

        val legalMoves = emptyCells.map { CpuMove(fromIndex = null, toIndex = it) }
        val cpuPlayer = state.currentPlayer
        val opponent = cpuPlayer.opponent()

        return when (difficulty) {
            CpuDifficulty.EASY -> {
                val winning = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
                if (winning.isNotEmpty() && random.nextDouble() < EASY_TACTICAL_PROBABILITY) {
                    return pickRandom(winning)
                }
                val blocking = findClassicBlockingMoves(state.board, emptyCells, opponent)
                if (blocking.isNotEmpty() && random.nextDouble() < EASY_TACTICAL_PROBABILITY) {
                    return pickRandom(blocking)
                }
                pickRandom(legalMoves)
            }

            CpuDifficulty.MEDIUM -> {
                val winning = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
                if (winning.isNotEmpty()) return pickRandom(winning)

                val blocking = findClassicBlockingMoves(state.board, emptyCells, opponent)
                if (blocking.isNotEmpty()) return pickRandom(blocking)

                if (random.nextDouble() < CLASSIC_MEDIUM_TACTICAL_PROBABILITY) {
                    pickBestClassicMinimaxMove(state, legalMoves, cpuPlayer, allowSecondBest = false)
                } else {
                    pickRandom(legalMoves)
                }
            }

            CpuDifficulty.HARD -> {
                val winning = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
                if (winning.isNotEmpty()) return pickRandom(winning)

                val blocking = findClassicBlockingMoves(state.board, emptyCells, opponent)
                if (blocking.isNotEmpty()) return pickRandom(blocking)

                pickBestClassicMinimaxMove(
                    state = state,
                    legalMoves = legalMoves,
                    cpuPlayer = cpuPlayer,
                    allowSecondBest = random.nextDouble() < CLASSIC_HARD_SUBOPTIMAL_PROBABILITY,
                )
            }

            CpuDifficulty.MASTER -> {
                val winning = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
                if (winning.isNotEmpty()) return pickRandom(winning)

                pickBestClassicMinimaxMove(state, legalMoves, cpuPlayer, allowSecondBest = false)
            }
        }
    }

    private fun findClassicBlockingMoves(
        board: List<Player?>,
        emptyCells: List<Int>,
        opponent: Player,
    ): List<CpuMove> {
        return emptyCells
            .filter { cell -> completesLine(board, fromIndex = null, toIndex = cell, player = opponent) }
            .map { CpuMove(fromIndex = null, toIndex = it) }
    }

    private fun pickBestClassicMinimaxMove(
        state: GameState,
        legalMoves: List<CpuMove>,
        cpuPlayer: Player,
        allowSecondBest: Boolean,
    ): CpuMove {
        val boardArray = state.board.toTypedArray()
        val opponent = cpuPlayer.opponent()
        val scored = legalMoves.map { move ->
            boardArray[move.toIndex] = cpuPlayer
            val score = classicMinimax(
                board = boardArray,
                depth = 1,
                alpha = NEG_INF,
                beta = POS_INF,
                isMaximizing = false,
                cpuPlayer = cpuPlayer,
                opponent = opponent,
            )
            boardArray[move.toIndex] = null
            ScoredMove(move = move, score = score)
        }.sortedByDescending { it.score }

        val bestScore = scored.first().score
        if (allowSecondBest) {
            val secondTier = scored.filter { it.score < bestScore && it.score >= 0 }
            if (secondTier.isNotEmpty()) {
                val secondBestScore = secondTier.first().score
                val candidates = secondTier.filter { it.score == secondBestScore }
                return pickRandom(candidates).move
            }
        }

        val bestMoves = scored.filter { it.score == bestScore }
        return pickRandom(bestMoves).move
    }

    private fun classicMinimax(
        board: Array<Player?>,
        depth: Int,
        alpha: Int,
        beta: Int,
        isMaximizing: Boolean,
        cpuPlayer: Player,
        opponent: Player,
    ): Int {
        val winner = detectWinnerFast(board)
        if (winner != null) {
            return if (winner == cpuPlayer) {
                CLASSIC_WIN_SCORE - depth
            } else {
                -CLASSIC_WIN_SCORE + depth
            }
        }

        var hasEmpty = false
        for (i in 0 until GameState.BOARD_SIZE) {
            if (board[i] == null) {
                hasEmpty = true
                break
            }
        }
        if (!hasEmpty) return 0

        var currentAlpha = alpha
        var currentBeta = beta

        if (isMaximizing) {
            var best = NEG_INF
            for (i in 0 until GameState.BOARD_SIZE) {
                if (board[i] != null) continue
                board[i] = cpuPlayer
                val eval = classicMinimax(
                    board = board,
                    depth = depth + 1,
                    alpha = currentAlpha,
                    beta = currentBeta,
                    isMaximizing = false,
                    cpuPlayer = cpuPlayer,
                    opponent = opponent,
                )
                board[i] = null
                best = max(best, eval)
                currentAlpha = max(currentAlpha, eval)
                if (currentBeta <= currentAlpha) break
            }
            return best
        } else {
            var best = POS_INF
            for (i in 0 until GameState.BOARD_SIZE) {
                if (board[i] != null) continue
                board[i] = opponent
                val eval = classicMinimax(
                    board = board,
                    depth = depth + 1,
                    alpha = currentAlpha,
                    beta = currentBeta,
                    isMaximizing = true,
                    cpuPlayer = cpuPlayer,
                    opponent = opponent,
                )
                board[i] = null
                best = min(best, eval)
                currentBeta = min(currentBeta, eval)
                if (currentBeta <= currentAlpha) break
            }
            return best
        }
    }

    private fun detectWinnerFast(board: Array<Player?>): Player? {
        for (line in CheckWinnerUseCase.WINNING_LINES) {
            val first = board[line[0]] ?: continue
            if (board[line[1]] == first && board[line[2]] == first) {
                return first
            }
        }
        return null
    }

    private fun computeEasyMove(
        state: GameState,
        legalMoves: List<CpuMove>,
        cpuPlayer: Player,
    ): CpuMove {
        val winningMoves = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
        if (winningMoves.isNotEmpty()) {
            return if (random.nextDouble() < EASY_TACTICAL_PROBABILITY) {
                pickRandom(winningMoves)
            } else {
                pickRandom(legalMoves)
            }
        }

        val opponent = cpuPlayer.opponent()
        if (hasDirectLineThreat(state, opponent)) {
            val safeMoves = filterSafeMoves(state, legalMoves, opponent)
            if (safeMoves.isNotEmpty() && random.nextDouble() < EASY_TACTICAL_PROBABILITY) {
                return pickRandom(safeMoves)
            }
        }

        return pickRandom(legalMoves)
    }

    private fun computeMediumMove(
        state: GameState,
        legalMoves: List<CpuMove>,
        cpuPlayer: Player,
    ): CpuMove {
        val winningMoves = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
        if (winningMoves.isNotEmpty()) {
            return pickRandom(winningMoves)
        }

        val opponent = cpuPlayer.opponent()
        val safeMoves = filterSafeMoves(state, legalMoves, opponent)
        val hasThreat = safeMoves.size < legalMoves.size && safeMoves.isNotEmpty()

        val candidateMoves = if (hasThreat && random.nextDouble() < MEDIUM_BLOCK_PROBABILITY) {
            safeMoves
        } else {
            legalMoves
        }

        val scoredMoves = evaluateMovesAtDepth(
            state = state,
            moves = candidateMoves,
            maxDepth = MEDIUM_DEPTH,
            cpuPlayer = cpuPlayer,
        ).sortedByDescending { it.score }

        val safeTop = scoredMoves.filter { it.score > LOSS_THRESHOLD }
        val pool = if (safeTop.isNotEmpty()) safeTop.take(3) else scoredMoves.take(3)
        return pickRandom(pool).move
    }

    private fun computeHardMove(
        state: GameState,
        legalMoves: List<CpuMove>,
        cpuPlayer: Player,
    ): CpuMove {
        val winningMoves = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
        if (winningMoves.isNotEmpty()) {
            return pickRandom(winningMoves)
        }

        val opponent = cpuPlayer.opponent()
        val safeMoves = filterSafeMoves(state, legalMoves, opponent)
        val candidateMoves = if (safeMoves.isNotEmpty()) safeMoves else legalMoves

        val scoredMoves = evaluateMovesAtDepth(
            state = state,
            moves = candidateMoves,
            maxDepth = HARD_DEPTH,
            cpuPlayer = cpuPlayer,
        ).sortedByDescending { it.score }

        val bestScore = scoredMoves.first().score
        val bestMoves = scoredMoves.filter { it.score == bestScore }

        val secondTierMoves = scoredMoves.filter { it.score < bestScore }
        if (secondTierMoves.isNotEmpty() && random.nextDouble() < HARD_SECOND_BEST_PROBABILITY) {
            val secondBestScore = secondTierMoves.first().score
            val safeSecondCandidates = secondTierMoves
                .filter { it.score == secondBestScore }
                .filter { !opponentCanWinImmediately(applyMove(state, it.move), opponent) }

            if (safeSecondCandidates.isNotEmpty()) {
                return pickRandom(safeSecondCandidates).move
            }
        }

        return pickRandom(bestMoves).move
    }

    private fun computeMasterMove(
        state: GameState,
        legalMoves: List<CpuMove>,
        cpuPlayer: Player,
    ): CpuMove {
        val winningMoves = findImmediateWinningMoves(state, legalMoves, cpuPlayer)
        if (winningMoves.isNotEmpty()) {
            return pickRandom(winningMoves)
        }

        val orderedMoves = orderMoves(state, legalMoves, cpuPlayer)
        var bestScore = NEG_INF
        val bestMoves = mutableListOf<CpuMove>()

        for (move in orderedMoves) {
            val nextState = applyMove(state, move)
            // Use (bestScore - 1) as alpha floor so exact ties at bestScore are never pruned away
            val alphaFloor = if (bestScore > NEG_INF + 1) bestScore - 1 else NEG_INF
            val score = alphaBeta(
                state = nextState,
                depth = 1,
                maxDepth = MASTER_DEPTH,
                alpha = alphaFloor,
                beta = POS_INF,
                isMaximizing = false,
                cpuPlayer = cpuPlayer,
            )

            if (score > bestScore) {
                bestScore = score
                bestMoves.clear()
                bestMoves.add(move)
            } else if (score == bestScore) {
                bestMoves.add(move)
            }
        }

        return pickRandom(bestMoves)
    }

    private data class ScoredMove(
        val move: CpuMove,
        val score: Int,
    )

    private fun evaluateMovesAtDepth(
        state: GameState,
        moves: List<CpuMove>,
        maxDepth: Int,
        cpuPlayer: Player,
    ): List<ScoredMove> {
        val orderedMoves = orderMoves(state, moves, cpuPlayer)
        return orderedMoves.map { move ->
            val nextState = applyMove(state, move)
            val score = alphaBeta(
                state = nextState,
                depth = 1,
                maxDepth = maxDepth,
                alpha = NEG_INF,
                beta = POS_INF,
                isMaximizing = false,
                cpuPlayer = cpuPlayer,
            )
            ScoredMove(move = move, score = score)
        }
    }

    private fun alphaBeta(
        state: GameState,
        depth: Int,
        maxDepth: Int,
        alpha: Int,
        beta: Int,
        isMaximizing: Boolean,
        cpuPlayer: Player,
    ): Int {
        val winner = state.winner
        if (winner != null) {
            return if (winner == cpuPlayer) {
                WIN_SCORE - depth
            } else {
                -WIN_SCORE + depth
            }
        }

        if (state.isDraw) {
            val positional = evaluateHeuristic(state, cpuPlayer)
            return if (positional > 0) DRAW_AVOIDANCE_PENALTY else 0
        }

        if (depth >= maxDepth) {
            return evaluateHeuristic(state, cpuPlayer)
        }

        val legalMoves = generateLegalMoves(state)
        if (legalMoves.isEmpty()) {
            return evaluateHeuristic(state, cpuPlayer)
        }

        val orderedMoves = orderMoves(state, legalMoves, state.currentPlayer)
        var currentAlpha = alpha
        var currentBeta = beta

        if (isMaximizing) {
            var maxEval = NEG_INF
            for (move in orderedMoves) {
                val nextState = applyMove(state, move)
                val eval = alphaBeta(
                    state = nextState,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    alpha = currentAlpha,
                    beta = currentBeta,
                    isMaximizing = false,
                    cpuPlayer = cpuPlayer,
                )
                maxEval = max(maxEval, eval)
                currentAlpha = max(currentAlpha, eval)
                if (currentBeta <= currentAlpha) break
            }
            return maxEval
        } else {
            var minEval = POS_INF
            for (move in orderedMoves) {
                val nextState = applyMove(state, move)
                val eval = alphaBeta(
                    state = nextState,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    alpha = currentAlpha,
                    beta = currentBeta,
                    isMaximizing = true,
                    cpuPlayer = cpuPlayer,
                )
                minEval = min(minEval, eval)
                currentBeta = min(currentBeta, eval)
                if (currentBeta <= currentAlpha) break
            }
            return minEval
        }
    }

    private fun evaluateHeuristic(state: GameState, cpuPlayer: Player): Int {
        val board = state.board
        val opponent = cpuPlayer.opponent()

        var cpuThreats = 0
        var oppThreats = 0
        var cpuSingles = 0
        var oppSingles = 0

        for (line in CheckWinnerUseCase.WINNING_LINES) {
            var cpuCount = 0
            var oppCount = 0
            for (idx in line) {
                when (board[idx]) {
                    cpuPlayer -> cpuCount++
                    opponent -> oppCount++
                    else -> Unit
                }
            }
            when {
                cpuCount == 2 && oppCount == 0 -> cpuThreats++
                oppCount == 2 && cpuCount == 0 -> oppThreats++
                cpuCount == 1 && oppCount == 0 -> cpuSingles++
                oppCount == 1 && cpuCount == 0 -> oppSingles++
            }
        }

        var score = 0
        score += cpuThreats * 32
        score -= oppThreats * 36
        score += cpuSingles * 4
        score -= oppSingles * 4

        // Double-threat (fork) tactical bonus
        if (cpuThreats >= 2) score += 48
        if (oppThreats >= 2) score -= 54

        // Center control bonus (especially strong in PLACEMENT)
        val centerBonus = if (state.phase == GamePhase.PLACEMENT) 14 else 6
        when (board[CENTER_INDEX]) {
            cpuPlayer -> score += centerBonus
            opponent -> score -= centerBonus
            else -> Unit
        }

        // Tempo advantage for player to move
        score += if (state.currentPlayer == cpuPlayer) 6 else -6

        return score
    }

    private fun orderMoves(
        state: GameState,
        moves: List<CpuMove>,
        mover: Player,
    ): List<CpuMove> {
        if (moves.size <= 1) return moves
        val opponent = mover.opponent()
        val board = state.board

        return moves.sortedByDescending { move ->
            var priority = 0
            if (completesLine(board, move.fromIndex, move.toIndex, mover)) {
                priority += 1000
            }
            if (blocksOpponentTwoInRow(board, move.toIndex, opponent)) {
                priority += 250
            }
            if (move.toIndex == CENTER_INDEX) {
                priority += 30
            } else if (move.toIndex == 0 || move.toIndex == 2 || move.toIndex == 6 || move.toIndex == 8) {
                priority += 12
            }
            priority
        }
    }

    private fun completesLine(
        board: List<Player?>,
        fromIndex: Int?,
        toIndex: Int,
        player: Player,
    ): Boolean {
        for (line in CheckWinnerUseCase.WINNING_LINES) {
            if (toIndex !in line) continue
            var matches = true
            for (idx in line) {
                val occupant = when (idx) {
                    toIndex -> player
                    fromIndex -> null
                    else -> board[idx]
                }
                if (occupant != player) {
                    matches = false
                    break
                }
            }
            if (matches) return true
        }
        return false
    }

    private fun blocksOpponentTwoInRow(
        board: List<Player?>,
        toIndex: Int,
        opponent: Player,
    ): Boolean {
        for (line in CheckWinnerUseCase.WINNING_LINES) {
            if (toIndex !in line) continue
            var oppCount = 0
            for (idx in line) {
                if (idx != toIndex && board[idx] == opponent) {
                    oppCount++
                }
            }
            if (oppCount == 2) return true
        }
        return false
    }

    private fun hasDirectLineThreat(state: GameState, player: Player): Boolean {
        val board = state.board
        for (line in CheckWinnerUseCase.WINNING_LINES) {
            var count = 0
            var emptyCount = 0
            for (idx in line) {
                when (board[idx]) {
                    player -> count++
                    null -> emptyCount++
                    else -> Unit
                }
            }
            if (count == 2 && emptyCount == 1) return true
        }
        return false
    }

    private fun generateLegalMoves(state: GameState): List<CpuMove> {
        val board = state.board
        val player = state.currentPlayer

        return when (state.phase) {
            GamePhase.PLACEMENT -> {
                if (state.piecesCountFor(player) >= GameState.MAX_PIECES_PER_PLAYER) {
                    return emptyList()
                }
                val moves = ArrayList<CpuMove>(GameState.BOARD_SIZE)
                for (i in 0 until GameState.BOARD_SIZE) {
                    if (board[i] == null) {
                        moves.add(CpuMove(fromIndex = null, toIndex = i))
                    }
                }
                moves
            }

            GamePhase.MOVEMENT -> {
                val ownIndices = ArrayList<Int>(GameState.MAX_PIECES_PER_PLAYER)
                val emptyIndices = ArrayList<Int>(GameState.MAX_PIECES_PER_PLAYER)
                for (i in 0 until GameState.BOARD_SIZE) {
                    when (board[i]) {
                        player -> ownIndices.add(i)
                        null -> emptyIndices.add(i)
                        else -> Unit
                    }
                }
                val moves = ArrayList<CpuMove>(ownIndices.size * emptyIndices.size)
                for (from in ownIndices) {
                    for (to in emptyIndices) {
                        moves.add(CpuMove(fromIndex = from, toIndex = to))
                    }
                }
                moves
            }
        }
    }

    private fun applyMove(state: GameState, move: CpuMove): GameState {
        return if (move.fromIndex == null) {
            handleCellTapUseCase(state, move.toIndex)
        } else {
            val selected = handleCellTapUseCase(state, move.fromIndex)
            handleCellTapUseCase(selected, move.toIndex)
        }
    }

    private fun findImmediateWinningMoves(
        state: GameState,
        legalMoves: List<CpuMove>,
        player: Player,
    ): List<CpuMove> {
        return legalMoves.filter { move ->
            applyMove(state, move).winner == player
        }
    }

    private fun filterSafeMoves(
        state: GameState,
        legalMoves: List<CpuMove>,
        opponent: Player,
    ): List<CpuMove> {
        return legalMoves.filter { move ->
            val afterMove = applyMove(state, move)
            !opponentCanWinImmediately(afterMove, opponent)
        }
    }

    private fun opponentCanWinImmediately(stateAfterCpuMove: GameState, opponent: Player): Boolean {
        if (stateAfterCpuMove.isGameOver) return false
        if (stateAfterCpuMove.currentPlayer != opponent) return false

        val opponentMoves = generateLegalMoves(stateAfterCpuMove)
        for (oppMove in opponentMoves) {
            if (applyMove(stateAfterCpuMove, oppMove).winner == opponent) {
                return true
            }
        }
        return false
    }

    private fun <T> pickRandom(items: List<T>): T {
        return if (items.size == 1) {
            items[0]
        } else {
            items[random.nextInt(items.size)]
        }
    }

    companion object {
        private const val CENTER_INDEX = 4
        private const val WIN_SCORE = 1000
        private const val LOSS_THRESHOLD = -900
        private const val DRAW_AVOIDANCE_PENALTY = -15
        private const val NEG_INF = -100_000
        private const val POS_INF = 100_000

        private const val MEDIUM_DEPTH = 2
        private const val HARD_DEPTH = 4
        private const val MASTER_DEPTH = 6

        private const val EASY_TACTICAL_PROBABILITY = 0.30
        private const val MEDIUM_BLOCK_PROBABILITY = 0.75
        private const val HARD_SECOND_BEST_PROBABILITY = 0.15

        private const val CLASSIC_WIN_SCORE = 100
        private const val CLASSIC_MEDIUM_TACTICAL_PROBABILITY = 0.55
        private const val CLASSIC_HARD_SUBOPTIMAL_PROBABILITY = 0.18
    }
}
