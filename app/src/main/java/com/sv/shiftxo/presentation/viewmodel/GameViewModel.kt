package com.sv.shiftxo.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.sv.shiftxo.data.local.CpuRoundOutcome
import com.sv.shiftxo.data.local.DailyDateInfo
import com.sv.shiftxo.data.local.DailyDateProvider
import com.sv.shiftxo.data.local.InMemoryShiftStatsRepository
import com.sv.shiftxo.data.local.ShiftStatsRepository
import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.DailyPuzzle
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.domain.usecase.CheckWinnerUseCase
import com.sv.shiftxo.domain.usecase.ComputeCpuMoveUseCase
import com.sv.shiftxo.domain.usecase.GetDailyPuzzleUseCase
import com.sv.shiftxo.domain.usecase.HandleCellTapUseCase
import com.sv.shiftxo.presentation.state.DailyChallengeStatus
import com.sv.shiftxo.presentation.state.GameFeedbackEvent
import com.sv.shiftxo.presentation.state.GameMode
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.LastMove
import com.sv.shiftxo.presentation.state.MatchConfig
import com.sv.shiftxo.presentation.state.MatchSeries
import com.sv.shiftxo.presentation.state.UiPiece
import com.sv.shiftxo.presentation.state.toUiPieces
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

class GameViewModel(
    private val checkWinnerUseCase: CheckWinnerUseCase,
    private val handleCellTapUseCase: HandleCellTapUseCase,
    private val computeCpuMoveUseCase: ComputeCpuMoveUseCase,
    private val repository: ShiftStatsRepository = InMemoryShiftStatsRepository(),
    private val getDailyPuzzleUseCase: GetDailyPuzzleUseCase = GetDailyPuzzleUseCase(),
    private val dateProvider: DailyDateProvider = DailyDateProvider(),
) : ViewModel() {

    constructor(
        repository: ShiftStatsRepository = InMemoryShiftStatsRepository(),
    ) : this(
        checkWinnerUseCase = CheckWinnerUseCase(),
        repository = repository,
    )

    private constructor(
        checkWinnerUseCase: CheckWinnerUseCase,
        repository: ShiftStatsRepository,
    ) : this(
        checkWinnerUseCase = checkWinnerUseCase,
        handleCellTapUseCase = HandleCellTapUseCase(checkWinnerUseCase),
        repository = repository,
    )

    private constructor(
        checkWinnerUseCase: CheckWinnerUseCase,
        handleCellTapUseCase: HandleCellTapUseCase,
        repository: ShiftStatsRepository,
    ) : this(
        checkWinnerUseCase = checkWinnerUseCase,
        handleCellTapUseCase = handleCellTapUseCase,
        computeCpuMoveUseCase = ComputeCpuMoveUseCase(handleCellTapUseCase),
        repository = repository,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var cpuTurnJob: Job? = null

    private var roundCounter: Int = 0
    private var landingCounter: Int = 0
    private var roundMoveCount: Int = 0
    private var activeDailyDateInfo: DailyDateInfo = dateProvider.currentDateInfo()

    private val _uiState = MutableStateFlow(
        GameUiState(
            todayDateKey = activeDailyDateInfo.todayDateKey,
            todayPuzzleNumber = getDailyPuzzleUseCase(
                dateKey = activeDailyDateInfo.todayDateKey,
                dayIndex = activeDailyDateInfo.dayIndex,
            ).puzzleNumber,
        ),
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _feedbackEvents = MutableSharedFlow<GameFeedbackEvent>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<GameFeedbackEvent> = _feedbackEvents.asSharedFlow()

    init {
        observePlayerStats()
        loadInitialPreferences()
    }

    private fun observePlayerStats() {
        scope.launch {
            repository.statsFlow.collect { stats ->
                _uiState.update { current ->
                    current.copy(playerStats = stats)
                }
            }
        }
    }

    private fun loadInitialPreferences() {
        scope.launch {
            val prefs = repository.preferencesFlow.first()
            val restoredMode = GameMode.entries.firstOrNull { it.name == prefs.lastMode }
                ?: GameMode.VS_CPU
            val restoredDifficulty = CpuDifficulty.entries.firstOrNull { it.name == prefs.lastDifficulty }
                ?: CpuDifficulty.EASY
            val restoredSeries = MatchSeries.entries.firstOrNull { it.name == prefs.lastSeries }
                ?: MatchSeries.BEST_OF_3
            val restoredConfig = MatchConfig(
                mode = restoredMode,
                cpuDifficulty = restoredDifficulty,
                series = restoredSeries,
            )

            _uiState.update { current ->
                val isBoardPristine = !current.isDailyChallengeMode &&
                    current.pieces.isEmpty() &&
                    current.scoreX == 0 &&
                    current.scoreO == 0
                current.copy(
                    matchConfig = if (isBoardPristine) restoredConfig else current.matchConfig,
                    gameState = if (isBoardPristine) {
                        current.gameState.copy(gameMode = restoredConfig.mode.toDomainMode())
                    } else {
                        current.gameState
                    },
                    isSoundEnabled = prefs.isSoundEnabled,
                    isHapticsEnabled = prefs.isHapticsEnabled,
                    reduceAnimations = prefs.reduceAnimations,
                    hasSeenShiftTip = prefs.hasSeenShiftTip,
                    completedRounds = if (prefs.hasCompletedFirstRound) {
                        maxOf(current.completedRounds, 1)
                    } else {
                        current.completedRounds
                    },
                    hasLoadedPreferences = true,
                )
            }
        }
    }

    fun startNewMatch(config: MatchConfig) {
        cancelCpuTurn()
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = GameState(
                    currentPlayer = Player.X,
                    gameMode = config.mode.toDomainMode(),
                ),
                pieces = emptyList(),
                lastMove = null,
                lastLanding = null,
                matchConfig = config,
                scoreX = 0,
                scoreO = 0,
                draws = 0,
                startingPlayer = Player.X,
                isCpuThinking = false,
                seriesWinner = null,
                seriesRoundsPlayed = 0,
                seriesTotalMoves = 0,
                isDailyChallengeMode = false,
                dailyPuzzle = null,
                dailyMovesUsed = 0,
                dailyAttempts = 1,
                dailyStatus = DailyChallengeStatus.IN_PROGRESS,
            )
        }
        scope.launch {
            repository.saveMatchConfig(
                mode = config.mode.name,
                difficulty = config.cpuDifficulty.name,
                series = config.series.name,
            )
        }
    }

    fun startDailyChallenge() {
        cancelCpuTurn()
        val dateInfo = dateProvider.currentDateInfo()
        activeDailyDateInfo = dateInfo
        val puzzle = getDailyPuzzleUseCase(
            dateKey = dateInfo.todayDateKey,
            dayIndex = dateInfo.dayIndex,
        )
        val initialState = puzzle.toInitialGameState()
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = initialState,
                pieces = initialState.toUiPieces(roundId = roundCounter),
                lastMove = null,
                lastLanding = null,
                isCpuThinking = false,
                seriesWinner = null,
                isDailyChallengeMode = true,
                dailyPuzzle = puzzle,
                dailyMovesUsed = 0,
                dailyAttempts = 1,
                dailyStatus = DailyChallengeStatus.IN_PROGRESS,
                todayDateKey = dateInfo.todayDateKey,
                todayPuzzleNumber = puzzle.puzzleNumber,
            )
        }
    }

    fun retryDailyChallenge() {
        cancelCpuTurn()
        val puzzle = _uiState.value.dailyPuzzle ?: return
        val initialState = puzzle.toInitialGameState()
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = initialState,
                pieces = initialState.toUiPieces(roundId = roundCounter),
                lastMove = null,
                lastLanding = null,
                isCpuThinking = false,
                dailyMovesUsed = 0,
                dailyAttempts = current.dailyAttempts + 1,
                dailyStatus = DailyChallengeStatus.IN_PROGRESS,
            )
        }
    }

    fun onRematchSeries() {
        startNewMatch(_uiState.value.matchConfig)
    }

    fun startSeriesWithDifficulty(difficulty: CpuDifficulty) {
        startNewMatch(_uiState.value.matchConfig.copy(cpuDifficulty = difficulty))
    }

    fun onResetStats() {
        scope.launch {
            repository.resetStats()
        }
    }

    fun onExitToHome() {
        cancelCpuTurn()
        refreshDailyMetadata()
    }

    private fun refreshDailyMetadata() {
        val dateInfo = dateProvider.currentDateInfo()
        activeDailyDateInfo = dateInfo
        val puzzleNumber = getDailyPuzzleUseCase(
            dateKey = dateInfo.todayDateKey,
            dayIndex = dateInfo.dayIndex,
        ).puzzleNumber
        _uiState.update { current ->
            current.copy(
                todayDateKey = dateInfo.todayDateKey,
                todayPuzzleNumber = puzzleNumber,
            )
        }
    }

    fun onCellTap(index: Int) {
        val snapshot = _uiState.value
        if (isHumanInputBlocked(snapshot)) return
        val wasMovementPhase = snapshot.gameState.phase == GamePhase.MOVEMENT && !snapshot.isDailyChallengeMode
        val changed = applyCellTapInternal(index)
        if (changed) {
            if (wasMovementPhase) {
                markShiftTipSeenIfNeeded()
            }
            scheduleCpuTurnIfNeeded()
        }
    }

    fun onDragPickup() {
        val snapshot = _uiState.value
        if (isHumanInputBlocked(snapshot)) return
        if (!snapshot.isDailyChallengeMode && snapshot.gameState.phase == GamePhase.MOVEMENT) {
            markShiftTipSeenIfNeeded()
        }
        _feedbackEvents.tryEmit(GameFeedbackEvent.PieceSelected)
    }

    fun onDismissShiftTip() {
        markShiftTipSeenIfNeeded()
    }

    private fun markShiftTipSeenIfNeeded() {
        if (_uiState.value.hasSeenShiftTip) return
        _uiState.update { current ->
            if (current.hasSeenShiftTip) current else current.copy(hasSeenShiftTip = true)
        }
        scope.launch {
            repository.markShiftTipSeen()
        }
    }

    fun onDragInvalidDrop() {
        if (isHumanInputBlocked(_uiState.value)) return
        _feedbackEvents.tryEmit(GameFeedbackEvent.InvalidAction)
    }

    fun onDragMove(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        if (isHumanInputBlocked(_uiState.value)) return

        var eventsToEmit: List<GameFeedbackEvent> = emptyList()
        var moveCompleted = false
        var completedRoundStats: CompletedRoundStats? = null
        var dailySolvedInfo: DailyDateInfo? = null

        _uiState.update { current ->
            eventsToEmit = emptyList()
            moveCompleted = false
            completedRoundStats = null
            dailySolvedInfo = null

            if (isHumanInputBlocked(current)) return@update current

            val previousState = current.gameState
            if (previousState.phase != GamePhase.MOVEMENT) {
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

            if (current.isDailyChallengeMode) {
                val dailyOutcome = evaluateDailyChallengeStep(
                    current = current,
                    mover = previousState.currentPlayer,
                    newWinner = newWinner,
                    isDrawEnded = isDrawEnded,
                )
                eventsToEmit = buildList {
                    add(GameFeedbackEvent.PieceMoved(nextMoveStep))
                    dailyOutcome.terminalEvent?.let { add(it) }
                }
                if (dailyOutcome.newlySolved) {
                    dailySolvedInfo = activeDailyDateInfo
                }
                val recordedLastMove = syncResult.movedPieceId?.let { pieceId ->
                    syncResult.landingPulse?.let { landing ->
                        LastMove(
                            pieceId = pieceId,
                            fromIndex = syncResult.fromIndex,
                            toIndex = landing.cellIndex,
                            player = landing.player,
                            isWinningMove = dailyOutcome.status == DailyChallengeStatus.SOLVED,
                        )
                    }
                }
                return@update current.copy(
                    gameState = updatedGameState,
                    pieces = syncResult.pieces,
                    lastMove = recordedLastMove ?: current.lastMove,
                    lastLanding = syncResult.landingPulse ?: current.lastLanding,
                    dailyMovesUsed = dailyOutcome.movesUsed,
                    dailyStatus = dailyOutcome.status,
                    completedRounds = if (dailyOutcome.newlySolved) {
                        current.completedRounds + 1
                    } else {
                        current.completedRounds
                    },
                )
            }

            eventsToEmit = buildList {
                add(GameFeedbackEvent.PieceMoved(nextMoveStep))
                if (newWinner != null) {
                    val isCpuDefeat = current.matchConfig.mode == GameMode.VS_CPU && newWinner == Player.O
                    add(if (isCpuDefeat) GameFeedbackEvent.RoundLost else GameFeedbackEvent.RoundWon(newWinner))
                } else if (isDrawEnded) {
                    add(GameFeedbackEvent.RoundDrawn)
                }
            }

            val newScoreX = if (newWinner == Player.X) current.scoreX + 1 else current.scoreX
            val newScoreO = if (newWinner == Player.O) current.scoreO + 1 else current.scoreO
            val seriesWinner = resolveSeriesWinner(
                currentSeriesWinner = current.seriesWinner,
                targetWins = current.matchConfig.series.targetWins,
                scoreX = newScoreX,
                scoreO = newScoreO,
            )
            val roundEnded = newWinner != null || isDrawEnded
            if (roundEnded) {
                completedRoundStats = CompletedRoundStats(
                    mode = current.matchConfig.mode,
                    difficulty = current.matchConfig.cpuDifficulty,
                    winner = newWinner,
                    humanWonCpuSeries = current.seriesWinner == null &&
                        seriesWinner == Player.X &&
                        current.matchConfig.mode == GameMode.VS_CPU,
                )
            }

            val recordedLastMove = syncResult.movedPieceId?.let { pieceId ->
                syncResult.landingPulse?.let { landing ->
                    LastMove(
                        pieceId = pieceId,
                        fromIndex = syncResult.fromIndex,
                        toIndex = landing.cellIndex,
                        player = landing.player,
                        isWinningMove = newWinner != null,
                    )
                }
            }

            current.copy(
                gameState = updatedGameState,
                pieces = syncResult.pieces,
                lastMove = recordedLastMove ?: current.lastMove,
                lastLanding = syncResult.landingPulse ?: current.lastLanding,
                scoreX = newScoreX,
                scoreO = newScoreO,
                draws = if (isDrawEnded) current.draws + 1 else current.draws,
                seriesWinner = seriesWinner,
                seriesRoundsPlayed = if (roundEnded) current.seriesRoundsPlayed + 1 else current.seriesRoundsPlayed,
                seriesTotalMoves = current.seriesTotalMoves + 1,
                completedRounds = if (roundEnded) {
                    current.completedRounds + 1
                } else {
                    current.completedRounds
                },
            )
        }

        if (moveCompleted) {
            roundMoveCount++
        }
        completedRoundStats?.let { persistCompletedRound(it) }
        dailySolvedInfo?.let { persistDailyChallengeSolved(it) }
        eventsToEmit.forEach { _feedbackEvents.tryEmit(it) }

        if (moveCompleted) {
            scheduleCpuTurnIfNeeded()
        }
    }

    fun onPlayAgain() {
        cancelCpuTurn()
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            val nextStarter = current.startingPlayer.opponent()
            current.copy(
                gameState = GameState(
                    currentPlayer = nextStarter,
                    gameMode = current.matchConfig.mode.toDomainMode(),
                ),
                pieces = emptyList(),
                lastMove = null,
                lastLanding = null,
                startingPlayer = nextStarter,
                isCpuThinking = false,
            )
        }
        scheduleCpuTurnIfNeeded()
    }

    fun onResetScores() {
        cancelCpuTurn()
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = GameState(
                    currentPlayer = Player.X,
                    gameMode = current.matchConfig.mode.toDomainMode(),
                ),
                pieces = emptyList(),
                lastMove = null,
                lastLanding = null,
                scoreX = 0,
                scoreO = 0,
                draws = 0,
                startingPlayer = Player.X,
                isCpuThinking = false,
                seriesWinner = null,
                seriesRoundsPlayed = 0,
                seriesTotalMoves = 0,
            )
        }
    }

    fun onToggleSound() {
        var updatedSoundEnabled = true
        _uiState.update { current ->
            updatedSoundEnabled = !current.isSoundEnabled
            current.copy(isSoundEnabled = updatedSoundEnabled)
        }
        scope.launch {
            repository.saveSoundEnabled(updatedSoundEnabled)
        }
    }

    fun onToggleHaptics() {
        var updatedHapticsEnabled = true
        _uiState.update { current ->
            updatedHapticsEnabled = !current.isHapticsEnabled
            current.copy(isHapticsEnabled = updatedHapticsEnabled)
        }
        scope.launch {
            repository.saveHapticsEnabled(updatedHapticsEnabled)
        }
    }

    fun onToggleReduceAnimations() {
        var updatedReduce = false
        _uiState.update { current ->
            updatedReduce = !current.reduceAnimations
            current.copy(reduceAnimations = updatedReduce)
        }
        scope.launch {
            repository.saveReduceAnimations(updatedReduce)
        }
    }

    override fun onCleared() {
        cancelCpuTurn()
        scope.cancel()
        super.onCleared()
    }

    private data class CompletedRoundStats(
        val mode: GameMode,
        val difficulty: CpuDifficulty,
        val winner: Player?,
        val humanWonCpuSeries: Boolean,
    )

    private fun persistCompletedRound(info: CompletedRoundStats) {
        scope.launch {
            repository.markFirstRoundCompleted()
            when (info.mode) {
                GameMode.VS_CPU -> {
                    val outcome = when (info.winner) {
                        Player.X -> CpuRoundOutcome.WIN
                        Player.O -> CpuRoundOutcome.LOSS
                        null -> CpuRoundOutcome.DRAW
                    }
                    repository.recordCpuRoundResult(
                        difficulty = info.difficulty.name,
                        outcome = outcome,
                    )
                    if (info.humanWonCpuSeries) {
                        repository.recordCpuSeriesWin()
                    }
                }

                GameMode.LOCAL_TWO_PLAYERS -> {
                    repository.recordLocalRound()
                }
            }
        }
    }

    private data class DailyStepOutcome(
        val movesUsed: Int,
        val status: DailyChallengeStatus,
        val terminalEvent: GameFeedbackEvent?,
        val newlySolved: Boolean,
    )

    private fun evaluateDailyChallengeStep(
        current: GameUiState,
        mover: Player,
        newWinner: Player?,
        isDrawEnded: Boolean,
    ): DailyStepOutcome {
        val maxMoves = current.dailyPuzzle?.maxPlayerMoves ?: DailyPuzzle.DEFAULT_MAX_MOVES
        if (mover == Player.X) {
            val nextMoves = current.dailyMovesUsed + 1
            return when {
                newWinner == Player.X && nextMoves <= maxMoves -> DailyStepOutcome(
                    movesUsed = nextMoves,
                    status = DailyChallengeStatus.SOLVED,
                    terminalEvent = GameFeedbackEvent.RoundWon(Player.X),
                    newlySolved = true,
                )

                newWinner == Player.O || isDrawEnded || nextMoves >= maxMoves -> DailyStepOutcome(
                    movesUsed = nextMoves,
                    status = DailyChallengeStatus.FAILED,
                    terminalEvent = GameFeedbackEvent.RoundLost,
                    newlySolved = false,
                )

                else -> DailyStepOutcome(
                    movesUsed = nextMoves,
                    status = DailyChallengeStatus.IN_PROGRESS,
                    terminalEvent = null,
                    newlySolved = false,
                )
            }
        } else {
            return if (newWinner == Player.O || isDrawEnded) {
                DailyStepOutcome(
                    movesUsed = current.dailyMovesUsed,
                    status = DailyChallengeStatus.FAILED,
                    terminalEvent = GameFeedbackEvent.RoundLost,
                    newlySolved = false,
                )
            } else {
                DailyStepOutcome(
                    movesUsed = current.dailyMovesUsed,
                    status = DailyChallengeStatus.IN_PROGRESS,
                    terminalEvent = null,
                    newlySolved = false,
                )
            }
        }
    }

    private fun persistDailyChallengeSolved(dateInfo: DailyDateInfo) {
        scope.launch {
            repository.markFirstRoundCompleted()
            repository.recordDailyChallengeCompleted(
                todayDateKey = dateInfo.todayDateKey,
                yesterdayDateKey = dateInfo.yesterdayDateKey,
            )
        }
    }

    private fun isHumanInputBlocked(state: GameUiState): Boolean {
        if (state.isCpuThinking) return true
        if (state.seriesWinner != null) return true
        if (state.gameState.isGameOver) return true
        if (state.isDailyChallengeMode) {
            if (state.dailyStatus != DailyChallengeStatus.IN_PROGRESS) return true
            if (state.gameState.currentPlayer == Player.O) return true
            return false
        }
        if (state.matchConfig.mode == GameMode.VS_CPU && state.gameState.currentPlayer == Player.O) {
            return true
        }
        return false
    }

    private fun applyCellTapInternal(index: Int): Boolean {
        var eventsToEmit: List<GameFeedbackEvent> = emptyList()
        var moveCompleted = false
        var stateChanged = false
        var completedRoundStats: CompletedRoundStats? = null
        var dailySolvedInfo: DailyDateInfo? = null

        _uiState.update { current ->
            eventsToEmit = emptyList()
            moveCompleted = false
            stateChanged = false
            completedRoundStats = null
            dailySolvedInfo = null

            val previousState = current.gameState
            if (previousState.isGameOver || current.seriesWinner != null) return@update current
            if (current.isDailyChallengeMode && current.dailyStatus != DailyChallengeStatus.IN_PROGRESS) {
                return@update current
            }

            val updatedGameState = handleCellTapUseCase(previousState, index)
            if (updatedGameState == previousState) return@update current

            stateChanged = true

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

            if (current.isDailyChallengeMode) {
                val dailyOutcome = evaluateDailyChallengeStep(
                    current = current,
                    mover = landing.player,
                    newWinner = newWinner,
                    isDrawEnded = isDrawEnded,
                )
                eventsToEmit = buildList {
                    if (landing.isMove) {
                        add(GameFeedbackEvent.PieceMoved(nextMoveStep))
                    } else {
                        add(GameFeedbackEvent.PiecePlaced(nextMoveStep))
                    }
                    dailyOutcome.terminalEvent?.let { add(it) }
                }
                if (dailyOutcome.newlySolved) {
                    dailySolvedInfo = activeDailyDateInfo
                }
                val recordedLastMove = syncResult.movedPieceId?.let { pieceId ->
                    LastMove(
                        pieceId = pieceId,
                        fromIndex = syncResult.fromIndex,
                        toIndex = landing.cellIndex,
                        player = landing.player,
                        isWinningMove = dailyOutcome.status == DailyChallengeStatus.SOLVED,
                    )
                }
                return@update current.copy(
                    gameState = updatedGameState,
                    pieces = syncResult.pieces,
                    lastMove = recordedLastMove ?: current.lastMove,
                    lastLanding = landing,
                    dailyMovesUsed = dailyOutcome.movesUsed,
                    dailyStatus = dailyOutcome.status,
                    completedRounds = if (dailyOutcome.newlySolved) {
                        current.completedRounds + 1
                    } else {
                        current.completedRounds
                    },
                )
            }

            eventsToEmit = buildList {
                if (landing.isMove) {
                    add(GameFeedbackEvent.PieceMoved(nextMoveStep))
                } else {
                    add(GameFeedbackEvent.PiecePlaced(nextMoveStep))
                }
                if (newWinner != null) {
                    val isCpuDefeat = current.matchConfig.mode == GameMode.VS_CPU && newWinner == Player.O
                    add(if (isCpuDefeat) GameFeedbackEvent.RoundLost else GameFeedbackEvent.RoundWon(newWinner))
                } else if (isDrawEnded) {
                    add(GameFeedbackEvent.RoundDrawn)
                }
            }

            val newScoreX = if (newWinner == Player.X) current.scoreX + 1 else current.scoreX
            val newScoreO = if (newWinner == Player.O) current.scoreO + 1 else current.scoreO
            val seriesWinner = resolveSeriesWinner(
                currentSeriesWinner = current.seriesWinner,
                targetWins = current.matchConfig.series.targetWins,
                scoreX = newScoreX,
                scoreO = newScoreO,
            )
            val roundEnded = newWinner != null || isDrawEnded
            if (roundEnded) {
                completedRoundStats = CompletedRoundStats(
                    mode = current.matchConfig.mode,
                    difficulty = current.matchConfig.cpuDifficulty,
                    winner = newWinner,
                    humanWonCpuSeries = current.seriesWinner == null &&
                        seriesWinner == Player.X &&
                        current.matchConfig.mode == GameMode.VS_CPU,
                )
            }

            val recordedLastMove = syncResult.movedPieceId?.let { pieceId ->
                LastMove(
                    pieceId = pieceId,
                    fromIndex = syncResult.fromIndex,
                    toIndex = landing.cellIndex,
                    player = landing.player,
                    isWinningMove = newWinner != null,
                )
            }

            current.copy(
                gameState = updatedGameState,
                pieces = syncResult.pieces,
                lastMove = recordedLastMove ?: current.lastMove,
                lastLanding = landing,
                scoreX = newScoreX,
                scoreO = newScoreO,
                draws = if (isDrawEnded) current.draws + 1 else current.draws,
                seriesWinner = seriesWinner,
                seriesRoundsPlayed = if (roundEnded) current.seriesRoundsPlayed + 1 else current.seriesRoundsPlayed,
                seriesTotalMoves = current.seriesTotalMoves + 1,
                completedRounds = if (roundEnded) {
                    current.completedRounds + 1
                } else {
                    current.completedRounds
                },
            )
        }

        if (moveCompleted) {
            roundMoveCount++
        }
        completedRoundStats?.let { persistCompletedRound(it) }
        dailySolvedInfo?.let { persistDailyChallengeSolved(it) }
        eventsToEmit.forEach { _feedbackEvents.tryEmit(it) }
        return stateChanged
    }

    private fun scheduleCpuTurnIfNeeded() {
        val snapshot = _uiState.value
        val cpuActive = if (snapshot.isDailyChallengeMode) {
            snapshot.dailyStatus == DailyChallengeStatus.IN_PROGRESS
        } else {
            snapshot.matchConfig.mode == GameMode.VS_CPU
        }
        if (!cpuActive) return
        if (snapshot.gameState.currentPlayer != Player.O) return
        if (snapshot.gameState.isGameOver || snapshot.seriesWinner != null) return

        cpuTurnJob?.cancel()
        val roundToken = roundCounter

        cpuTurnJob = scope.launch {
            _uiState.update { it.copy(isCpuThinking = true) }

            val desiredPauseMs = Random.nextLong(CPU_MIN_THINK_MS, CPU_MAX_THINK_MS + 1L)
            val startTimeMs = System.currentTimeMillis()
            val latestState = _uiState.value
            val stateToSolve = latestState.gameState
            val difficulty = if (latestState.isDailyChallengeMode) {
                CpuDifficulty.MASTER
            } else {
                latestState.matchConfig.cpuDifficulty
            }

            val cpuMove = withContext(Dispatchers.Default) {
                computeCpuMoveUseCase(stateToSolve, difficulty)
            }

            val elapsedMs = System.currentTimeMillis() - startTimeMs
            val remainingMs = (desiredPauseMs - elapsedMs).coerceAtLeast(0L)
            if (remainingMs > 0L) {
                delay(remainingMs)
            }

            if (!isActive || roundCounter != roundToken || cpuMove == null) {
                _uiState.update { it.copy(isCpuThinking = false) }
                return@launch
            }

            if (cpuMove.fromIndex == null) {
                applyCellTapInternal(cpuMove.toIndex)
            } else {
                // Step 1: lift CPU piece visually + pickup audio/haptics
                applyCellTapInternal(cpuMove.fromIndex)
                delay(CPU_MOVE_LIFT_PAUSE_MS)
                if (!isActive || roundCounter != roundToken) {
                    _uiState.update { it.copy(isCpuThinking = false) }
                    return@launch
                }
                // Step 2: glide piece to target cell via Spring Physics
                applyCellTapInternal(cpuMove.toIndex)
            }

            _uiState.update { it.copy(isCpuThinking = false) }
        }
    }

    private fun cancelCpuTurn() {
        cpuTurnJob?.cancel()
        cpuTurnJob = null
        _uiState.update { current ->
            if (current.isCpuThinking) current.copy(isCpuThinking = false) else current
        }
    }

    private fun resolveSeriesWinner(
        currentSeriesWinner: Player?,
        targetWins: Int?,
        scoreX: Int,
        scoreO: Int,
    ): Player? {
        if (currentSeriesWinner != null) return currentSeriesWinner
        if (targetWins == null) return null
        return when {
            scoreX >= targetWins -> Player.X
            scoreO >= targetWins -> Player.O
            else -> null
        }
    }

    private data class PieceSyncResult(
        val pieces: List<UiPiece>,
        val landingPulse: LandingPulse?,
        val movedPieceId: String? = null,
        val fromIndex: Int? = null,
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
                var movedPieceId: String? = null
                val updated = currentPieces.map { piece ->
                    if (movedPieceId == null && piece.cellIndex == fromIndex && piece.player == movedPlayer) {
                        movedPieceId = piece.id
                        piece.copy(cellIndex = toIndex)
                    } else {
                        piece
                    }
                }
                if (movedPieceId != null) {
                    return PieceSyncResult(
                        pieces = updated,
                        landingPulse = LandingPulse(
                            cellIndex = toIndex,
                            player = movedPlayer,
                            isMove = true,
                            isDragDrop = isDragDrop,
                            sequence = ++landingCounter,
                        ),
                        movedPieceId = movedPieceId,
                        fromIndex = fromIndex,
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
                    movedPieceId = newPiece.id,
                    fromIndex = null,
                )
            }
        }

        // Fallback synchronization if state ever diverged unexpectedly
        return PieceSyncResult(
            pieces = GameState(board = updatedBoard).toUiPieces(roundId = roundId),
            landingPulse = null,
        )
    }

    companion object {
        private const val CPU_MIN_THINK_MS = 420L
        private const val CPU_MAX_THINK_MS = 550L
        private const val CPU_MOVE_LIFT_PAUSE_MS = 280L
    }
}
