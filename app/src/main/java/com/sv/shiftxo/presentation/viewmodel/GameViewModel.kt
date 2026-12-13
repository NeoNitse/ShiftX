package com.sv.shiftxo.presentation.viewmodel

import androidx.lifecycle.ViewModel
import com.sv.shiftxo.data.local.CpuRoundOutcome
import com.sv.shiftxo.data.local.DailyDateInfo
import com.sv.shiftxo.data.local.DailyDateProvider
import com.sv.shiftxo.data.local.InMemoryShiftStatsRepository
import com.sv.shiftxo.data.local.ShiftStatsRepository
import com.sv.shiftxo.data.remote.NoOpOnlineRoomRepository
import com.sv.shiftxo.data.remote.OnlineGameMode
import com.sv.shiftxo.data.remote.OnlineRoomRepository
import com.sv.shiftxo.data.remote.OnlineRoomStatus
import com.sv.shiftxo.data.remote.OnlineSeat
import com.sv.shiftxo.data.remote.OnlineSessionHandle
import com.sv.shiftxo.data.remote.SalaFirebase
import com.sv.shiftxo.data.remote.calculateTurnOutcome
import com.sv.shiftxo.data.remote.fadingCellForO
import com.sv.shiftxo.data.remote.fadingCellForX
import com.sv.shiftxo.data.remote.forSeat
import com.sv.shiftxo.data.remote.toDomainBoard
import com.sv.shiftxo.data.remote.toDomainGameState
import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.DailyPuzzle
import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.domain.usecase.ApplyTimeoutUseCase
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
import com.sv.shiftxo.presentation.state.OnlineUiState
import com.sv.shiftxo.presentation.state.UiPiece
import com.sv.shiftxo.presentation.state.toUiPieces
import kotlinx.coroutines.CoroutineDispatcher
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

class GameViewModel(
    private val checkWinnerUseCase: CheckWinnerUseCase,
    private val handleCellTapUseCase: HandleCellTapUseCase,
    private val computeCpuMoveUseCase: ComputeCpuMoveUseCase,
    private val repository: ShiftStatsRepository = InMemoryShiftStatsRepository(),
    private val getDailyPuzzleUseCase: GetDailyPuzzleUseCase = GetDailyPuzzleUseCase(),
    private val dateProvider: DailyDateProvider = DailyDateProvider(),
    private val applyTimeoutUseCase: ApplyTimeoutUseCase = ApplyTimeoutUseCase(),
    private val onlineRepository: OnlineRoomRepository = NoOpOnlineRoomRepository(),
    coroutineDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
    private val cleanupDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    constructor(
        repository: ShiftStatsRepository = InMemoryShiftStatsRepository(),
        onlineRepository: OnlineRoomRepository = NoOpOnlineRoomRepository(),
        coroutineDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
        cleanupDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        checkWinnerUseCase = CheckWinnerUseCase(),
        repository = repository,
        onlineRepository = onlineRepository,
        coroutineDispatcher = coroutineDispatcher,
        cleanupDispatcher = cleanupDispatcher,
    )

    private constructor(
        checkWinnerUseCase: CheckWinnerUseCase,
        repository: ShiftStatsRepository,
        onlineRepository: OnlineRoomRepository,
        coroutineDispatcher: CoroutineDispatcher,
        cleanupDispatcher: CoroutineDispatcher,
    ) : this(
        checkWinnerUseCase = checkWinnerUseCase,
        handleCellTapUseCase = HandleCellTapUseCase(checkWinnerUseCase),
        repository = repository,
        onlineRepository = onlineRepository,
        coroutineDispatcher = coroutineDispatcher,
        cleanupDispatcher = cleanupDispatcher,
    )

    private constructor(
        checkWinnerUseCase: CheckWinnerUseCase,
        handleCellTapUseCase: HandleCellTapUseCase,
        repository: ShiftStatsRepository,
        onlineRepository: OnlineRoomRepository,
        coroutineDispatcher: CoroutineDispatcher,
        cleanupDispatcher: CoroutineDispatcher,
    ) : this(
        checkWinnerUseCase = checkWinnerUseCase,
        handleCellTapUseCase = handleCellTapUseCase,
        computeCpuMoveUseCase = ComputeCpuMoveUseCase(handleCellTapUseCase),
        repository = repository,
        onlineRepository = onlineRepository,
        coroutineDispatcher = coroutineDispatcher,
        cleanupDispatcher = cleanupDispatcher,
    )

    private val scope = CoroutineScope(SupervisorJob() + coroutineDispatcher)
    private var cpuTurnJob: Job? = null
    private var blitzTimerJob: Job? = null
    private var onlineRoomJob: Job? = null
    private var lastProcessedOnlineSequence: Int? = null
    private var onlinePieceMintCounter: Int = 0
    private var lastConfirmedOnlineSala: SalaFirebase? = null
    private var pendingOptimisticMove: PendingOptimisticOnlineMove? = null
    private var savedLocalMatchConfig: MatchConfig? = null
    private var isAppInBackground: Boolean = false
    private var isTimerPaused: Boolean = false
    private var isReplayActive: Boolean = false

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
            val restoredVariant = GameVariant.entries.firstOrNull { it.name == prefs.lastVariant }
                ?: GameVariant.SHIFT
            val restoredConfig = MatchConfig(
                mode = restoredMode,
                cpuDifficulty = restoredDifficulty,
                series = restoredSeries,
                variant = restoredVariant,
                isBlitzEnabled = prefs.isBlitzEnabled,
            )

            _uiState.update { current ->
                val isBoardPristine = !current.isDailyChallengeMode &&
                    !current.onlineState.isOnlineMode &&
                    current.pieces.isEmpty() &&
                    current.scoreX == 0 &&
                    current.scoreO == 0
                current.copy(
                    matchConfig = if (isBoardPristine) restoredConfig else current.matchConfig,
                    gameState = if (isBoardPristine) {
                        current.gameState.copy(
                            gameMode = restoredConfig.mode.toDomainMode(),
                            variant = restoredConfig.variant,
                        )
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
        val previousOnline = _uiState.value.onlineState
        if (previousOnline.isOnlineMode) {
            stopObservingOnlineRoom()
            savedLocalMatchConfig = null
        }
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        isTimerPaused = false
        isReplayActive = false
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = GameState(
                    currentPlayer = Player.X,
                    gameMode = config.mode.toDomainMode(),
                    variant = config.variant,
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
                blitzTotalMs = BLITZ_TURN_DURATION_MS,
                blitzRemainingMs = BLITZ_TURN_DURATION_MS,
                isBlitzTimerActive = false,
                onlineState = OnlineUiState(),
            )
        }
        if (previousOnline.isOnlineMode) {
            flushOnlineRoomLeaveAsync(previousOnline = previousOnline, goOfflineAfter = true)
        }
        scope.launch {
            repository.saveMatchConfig(
                mode = config.mode.name,
                difficulty = config.cpuDifficulty.name,
                series = config.series.name,
                variant = config.variant.name,
                isBlitzEnabled = config.isBlitzEnabled,
            )
        }
        syncBlitzTimer(resetFull = true)
    }

    fun startDailyChallenge() {
        val previousOnline = _uiState.value.onlineState
        if (previousOnline.isOnlineMode) {
            stopObservingOnlineRoom()
            savedLocalMatchConfig = null
        }
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        isTimerPaused = false
        isReplayActive = false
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
                blitzRemainingMs = BLITZ_TURN_DURATION_MS,
                isBlitzTimerActive = false,
                onlineState = OnlineUiState(),
            )
        }
        if (previousOnline.isOnlineMode) {
            flushOnlineRoomLeaveAsync(previousOnline = previousOnline, goOfflineAfter = true)
        }
    }

    fun retryDailyChallenge() {
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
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
        if (_uiState.value.onlineState.isOnlineMode) {
            leaveOnlineRoom(exitOnlineMode = true)
        }
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        refreshDailyMetadata()
    }

    fun onSetTimerPaused(paused: Boolean) {
        if (isTimerPaused == paused) return
        isTimerPaused = paused
        if (paused) {
            cancelBlitzTimer(resetRemaining = false)
        } else {
            syncBlitzTimer(resetFull = false)
        }
    }

    fun onSetReplayActive(active: Boolean) {
        if (isReplayActive == active) return
        isReplayActive = active
        if (active) {
            cancelBlitzTimer(resetRemaining = false)
        } else {
            syncBlitzTimer(resetFull = false)
        }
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
        if (snapshot.onlineState.isOnlineMode) {
            handleOnlineCellTap(snapshot, index)
            return
        }
        if (isHumanInputBlocked(snapshot)) return
        val wasMovementPhase = snapshot.gameState.phase == GamePhase.MOVEMENT &&
            snapshot.gameState.variant == GameVariant.SHIFT &&
            !snapshot.isDailyChallengeMode
        val outcome = applyCellTapInternal(index)
        if (outcome.stateChanged) {
            if (wasMovementPhase) {
                markShiftTipSeenIfNeeded()
            }
            if (outcome.moveCompleted) {
                scheduleCpuTurnIfNeeded()
                syncBlitzTimer(resetFull = true)
            }
        }
    }

    fun onDragPickup(fromIndex: Int? = null) {
        val snapshot = _uiState.value
        if (isHumanInputBlocked(snapshot)) return
        val gs = snapshot.gameState
        if (gs.phase == GamePhase.MOVEMENT) {
            if (!snapshot.isDailyChallengeMode) {
                markShiftTipSeenIfNeeded()
            }
            if (fromIndex != null &&
                fromIndex in 0 until GameState.BOARD_SIZE &&
                gs.board[fromIndex] == gs.currentPlayer &&
                gs.selectedCellIndex != fromIndex
            ) {
                _uiState.update { current ->
                    if (isHumanInputBlocked(current)) {
                        current
                    } else if (current.gameState.phase == GamePhase.MOVEMENT &&
                        current.gameState.board.getOrNull(fromIndex) == current.gameState.currentPlayer
                    ) {
                        current.copy(
                            gameState = current.gameState.copy(selectedCellIndex = fromIndex),
                        )
                    } else {
                        current
                    }
                }
            }
        }
        _feedbackEvents.tryEmit(GameFeedbackEvent.PieceSelected)
    }

    fun onDeselectCell(cellIndex: Int) {
        val snapshot = _uiState.value
        if (isHumanInputBlocked(snapshot)) return
        if (snapshot.gameState.phase != GamePhase.MOVEMENT) return
        if (snapshot.gameState.selectedCellIndex != cellIndex) return
        _uiState.update { current ->
            if (current.gameState.selectedCellIndex == cellIndex) {
                current.copy(
                    gameState = current.gameState.copy(selectedCellIndex = null),
                )
            } else {
                current
            }
        }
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
        val initialSnapshot = _uiState.value
        if (initialSnapshot.onlineState.isOnlineMode) {
            handleOnlineDragMove(initialSnapshot, fromIndex, toIndex)
            return
        }
        if (isHumanInputBlocked(initialSnapshot)) return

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
            syncBlitzTimer(resetFull = true)
        }
    }

    fun onPlayAgain() {
        if (_uiState.value.onlineState.isOnlineMode) {
            requestOnlineRematch()
            return
        }
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            val nextStarter = current.startingPlayer.opponent()
            current.copy(
                gameState = GameState(
                    currentPlayer = nextStarter,
                    gameMode = current.matchConfig.mode.toDomainMode(),
                    variant = current.matchConfig.variant,
                ),
                pieces = emptyList(),
                lastMove = null,
                lastLanding = null,
                startingPlayer = nextStarter,
                isCpuThinking = false,
                blitzRemainingMs = BLITZ_TURN_DURATION_MS,
                isBlitzTimerActive = false,
            )
        }
        scheduleCpuTurnIfNeeded()
        syncBlitzTimer(resetFull = true)
    }

    fun onResetScores() {
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = GameState(
                    currentPlayer = Player.X,
                    gameMode = current.matchConfig.mode.toDomainMode(),
                    variant = current.matchConfig.variant,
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
                blitzRemainingMs = BLITZ_TURN_DURATION_MS,
                isBlitzTimerActive = false,
            )
        }
        syncBlitzTimer(resetFull = true)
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
        val previousOnline = _uiState.value.onlineState
        stopObservingOnlineRoom()
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = false)
        scope.cancel()

        val activeCode = previousOnline.roomCode
        val activeSeat = previousOnline.mySeat
        val wasWaitingAlone = previousOnline.roomStatus == OnlineRoomStatus.ESPERANDO &&
            !previousOnline.isOpponentJoined

        if (activeCode.isNotEmpty() && activeSeat != null) {
            val cleanupScope = CoroutineScope(SupervisorJob() + cleanupDispatcher)
            cleanupScope.launch {
                try {
                    withTimeoutOrNull(ONLINE_CLEANUP_TIMEOUT_MS) {
                        onlineRepository.leaveRoom(
                            roomCode = activeCode,
                            seat = activeSeat,
                            deleteIfWaiting = wasWaitingAlone,
                        )
                    }
                    onlineRepository.setConnectionOnline(false)
                } finally {
                    cleanupScope.cancel()
                }
            }
        } else if (previousOnline.isOnlineMode) {
            onlineRepository.setConnectionOnline(false)
        }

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
        if (state.onlineState.isOnlineMode) {
            return !state.isMyOnlineTurn
        }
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

    private data class TapOutcome(
        val stateChanged: Boolean,
        val moveCompleted: Boolean,
    )

    private fun applyCellTapInternal(index: Int): TapOutcome {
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
        return TapOutcome(stateChanged = stateChanged, moveCompleted = moveCompleted)
    }

    private fun scheduleCpuTurnIfNeeded() {
        val snapshot = _uiState.value
        if (snapshot.onlineState.isOnlineMode) return
        val cpuActive = if (snapshot.isDailyChallengeMode) {
            snapshot.dailyStatus == DailyChallengeStatus.IN_PROGRESS
        } else {
            snapshot.matchConfig.mode == GameMode.VS_CPU
        }
        if (!cpuActive) return
        if (snapshot.gameState.currentPlayer != Player.O) return
        if (snapshot.gameState.isGameOver || snapshot.seriesWinner != null) return

        cancelBlitzTimer(resetRemaining = true)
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
            syncBlitzTimer(resetFull = true)
        }
    }

    private fun isBlitzEligible(state: GameUiState): Boolean {
        if (state.onlineState.isOnlineMode) return false
        if (!state.matchConfig.isBlitzEnabled) return false
        if (state.isDailyChallengeMode) return false
        if (state.gameState.isGameOver || state.seriesWinner != null) return false
        if (state.isCpuThinking || isTimerPaused || isReplayActive) return false
        return state.matchConfig.mode == GameMode.LOCAL_TWO_PLAYERS ||
            state.gameState.currentPlayer == Player.X
    }

    private fun syncBlitzTimer(resetFull: Boolean) {
        val snapshot = _uiState.value
        if (!isBlitzEligible(snapshot)) {
            cancelBlitzTimer(resetRemaining = resetFull && !snapshot.gameState.isGameOver)
            return
        }

        val initialRemainingMs = if (resetFull) {
            BLITZ_TURN_DURATION_MS
        } else {
            snapshot.blitzRemainingMs.coerceIn(0L, BLITZ_TURN_DURATION_MS)
        }

        if (initialRemainingMs <= 0L) {
            handleBlitzTimeout(roundCounter)
            return
        }

        blitzTimerJob?.cancel()
        val roundToken = roundCounter
        val turnPlayer = snapshot.gameState.currentPlayer

        _uiState.update {
            it.copy(
                blitzTotalMs = BLITZ_TURN_DURATION_MS,
                blitzRemainingMs = initialRemainingMs,
                isBlitzTimerActive = true,
            )
        }

        blitzTimerJob = scope.launch {
            val startMonoMs = System.nanoTime() / 1_000_000L
            var warnedTwoSec = initialRemainingMs <= 2_000L
            var warnedOneSec = initialRemainingMs <= 1_000L

            while (isActive) {
                delay(BLITZ_TICK_MS)
                val current = _uiState.value
                if (roundCounter != roundToken ||
                    current.gameState.currentPlayer != turnPlayer ||
                    !isBlitzEligible(current)
                ) {
                    _uiState.update { it.copy(isBlitzTimerActive = false) }
                    return@launch
                }

                val elapsedMs = (System.nanoTime() / 1_000_000L) - startMonoMs
                val remainingMs = (initialRemainingMs - elapsedMs).coerceAtLeast(0L)

                if (!warnedTwoSec && remainingMs <= 2_000L && remainingMs > 0L) {
                    warnedTwoSec = true
                    _feedbackEvents.tryEmit(GameFeedbackEvent.BlitzWarningTick)
                } else if (!warnedOneSec && remainingMs <= 1_000L && remainingMs > 0L) {
                    warnedOneSec = true
                    _feedbackEvents.tryEmit(GameFeedbackEvent.BlitzWarningTick)
                }

                if (remainingMs <= 0L) {
                    handleBlitzTimeout(roundToken)
                    return@launch
                } else {
                    _uiState.update { it.copy(blitzRemainingMs = remainingMs) }
                }
            }
        }
    }

    private fun cancelBlitzTimer(resetRemaining: Boolean) {
        blitzTimerJob?.cancel()
        blitzTimerJob = null
        _uiState.update { current ->
            val nextRemaining = if (resetRemaining) BLITZ_TURN_DURATION_MS else current.blitzRemainingMs
            if (current.isBlitzTimerActive || current.blitzRemainingMs != nextRemaining) {
                current.copy(
                    blitzRemainingMs = nextRemaining,
                    isBlitzTimerActive = false,
                )
            } else {
                current
            }
        }
    }

    private fun handleBlitzTimeout(roundToken: Int) {
        blitzTimerJob?.cancel()
        blitzTimerJob = null

        var completedRoundStats: CompletedRoundStats? = null
        var terminalEvent: GameFeedbackEvent? = null

        _uiState.update { current ->
            completedRoundStats = null
            terminalEvent = null

            if (roundCounter != roundToken) return@update current
            if (current.isDailyChallengeMode || !current.matchConfig.isBlitzEnabled) return@update current
            if (current.gameState.isGameOver || current.seriesWinner != null || current.isCpuThinking) {
                return@update current.copy(isBlitzTimerActive = false)
            }

            val timedOutState = applyTimeoutUseCase(current.gameState)
            val newWinner = timedOutState.winner ?: return@update current.copy(isBlitzTimerActive = false)

            val newScoreX = if (newWinner == Player.X) current.scoreX + 1 else current.scoreX
            val newScoreO = if (newWinner == Player.O) current.scoreO + 1 else current.scoreO
            val seriesWinner = resolveSeriesWinner(
                currentSeriesWinner = current.seriesWinner,
                targetWins = current.matchConfig.series.targetWins,
                scoreX = newScoreX,
                scoreO = newScoreO,
            )

            completedRoundStats = CompletedRoundStats(
                mode = current.matchConfig.mode,
                difficulty = current.matchConfig.cpuDifficulty,
                winner = newWinner,
                humanWonCpuSeries = current.seriesWinner == null &&
                    seriesWinner == Player.X &&
                    current.matchConfig.mode == GameMode.VS_CPU,
            )

            val isCpuDefeat = current.matchConfig.mode == GameMode.VS_CPU && newWinner == Player.O
            terminalEvent = if (isCpuDefeat) {
                GameFeedbackEvent.RoundLost
            } else {
                GameFeedbackEvent.RoundWon(newWinner)
            }

            current.copy(
                gameState = timedOutState,
                lastMove = null,
                scoreX = newScoreX,
                scoreO = newScoreO,
                seriesWinner = seriesWinner,
                seriesRoundsPlayed = current.seriesRoundsPlayed + 1,
                completedRounds = current.completedRounds + 1,
                blitzRemainingMs = 0L,
                isBlitzTimerActive = false,
            )
        }

        completedRoundStats?.let { persistCompletedRound(it) }
        terminalEvent?.let { _feedbackEvents.tryEmit(it) }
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

    // region Online Multiplayer (Paso 2)

    fun onAppForegrounded() {
        isAppInBackground = false
        if (_uiState.value.onlineState.isOnlineMode) {
            onlineRepository.setConnectionOnline(true)
        }
    }

    fun onAppBackgrounded() {
        isAppInBackground = true
        if (_uiState.value.onlineState.isOnlineMode) {
            // Cut WebSocket cleanly while app is in background (triggers onDisconnect on server)
            // without deleting an active "ESPERANDO" room so creator can share code on WhatsApp.
            onlineRepository.setConnectionOnline(false)
        }
    }

    fun enterOnlineLobby() {
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        onlineRepository.setConnectionOnline(true)
        if (savedLocalMatchConfig == null && !_uiState.value.onlineState.isOnlineMode) {
            savedLocalMatchConfig = _uiState.value.matchConfig
        }
        _uiState.update { current ->
            current.copy(
                isDailyChallengeMode = false,
                onlineState = current.onlineState.copy(
                    isOnlineMode = true,
                    errorMessage = null,
                ),
            )
        }
        scope.launch {
            onlineRepository.ensureSignedIn()
                .onSuccess { uid ->
                    _uiState.update { current ->
                        if (!current.onlineState.isOnlineMode) {
                            current
                        } else {
                            current.copy(
                                onlineState = current.onlineState.copy(currentUid = uid),
                            )
                        }
                    }
                }
                .onFailure { error ->
                    _uiState.update { current ->
                        if (!current.onlineState.isOnlineMode) {
                            current
                        } else {
                            current.copy(
                                onlineState = current.onlineState.copy(errorMessage = error.message),
                            )
                        }
                    }
                }
        }
    }

    fun onSelectOnlineLobbyMode(mode: OnlineGameMode) {
        _uiState.update { current ->
            current.copy(
                onlineState = current.onlineState.copy(
                    selectedLobbyMode = mode,
                    errorMessage = null,
                ),
            )
        }
    }

    fun onClearOnlineError() {
        _uiState.update { current ->
            if (current.onlineState.errorMessage == null) {
                current
            } else {
                current.copy(onlineState = current.onlineState.copy(errorMessage = null))
            }
        }
    }

    fun createOnlineRoom(
        mode: OnlineGameMode = _uiState.value.onlineState.selectedLobbyMode,
        playerName: String = "Jugador X",
    ) {
        if (_uiState.value.onlineState.isLoading) return
        val previousOnline = _uiState.value.onlineState
        stopObservingOnlineRoom()
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        onlineRepository.setConnectionOnline(true)
        if (savedLocalMatchConfig == null && !previousOnline.isOnlineMode) {
            savedLocalMatchConfig = _uiState.value.matchConfig
        }

        _uiState.update { current ->
            current.copy(
                isDailyChallengeMode = false,
                onlineState = current.onlineState.copy(
                    isOnlineMode = true,
                    selectedLobbyMode = mode,
                    isLoading = true,
                    errorMessage = null,
                    roomCode = "",
                    mySeat = null,
                    roomStatus = "",
                ),
            )
        }

        scope.launch {
            if (previousOnline.roomCode.isNotEmpty() && previousOnline.mySeat != null) {
                val wasWaitingAlone = previousOnline.roomStatus == OnlineRoomStatus.ESPERANDO &&
                    !previousOnline.isOpponentJoined
                withTimeoutOrNull(ONLINE_CLEANUP_TIMEOUT_MS) {
                    onlineRepository.leaveRoom(
                        roomCode = previousOnline.roomCode,
                        seat = previousOnline.mySeat,
                        deleteIfWaiting = wasWaitingAlone,
                    )
                }
            }
            onlineRepository.createRoom(mode = mode, playerName = playerName)
                .onSuccess { handle ->
                    startObservingOnlineRoom(handle)
                }
                .onFailure { error ->
                    _uiState.update { current ->
                        current.copy(
                            onlineState = current.onlineState.copy(
                                isLoading = false,
                                errorMessage = error.message,
                            ),
                        )
                    }
                }
        }
    }

    fun joinOnlineRoom(
        rawCode: String,
        playerName: String = "Jugador O",
    ) {
        if (_uiState.value.onlineState.isLoading) return
        val previousOnline = _uiState.value.onlineState
        stopObservingOnlineRoom()
        cancelCpuTurn()
        cancelBlitzTimer(resetRemaining = true)
        onlineRepository.setConnectionOnline(true)
        if (savedLocalMatchConfig == null && !previousOnline.isOnlineMode) {
            savedLocalMatchConfig = _uiState.value.matchConfig
        }

        _uiState.update { current ->
            current.copy(
                isDailyChallengeMode = false,
                onlineState = current.onlineState.copy(
                    isOnlineMode = true,
                    isLoading = true,
                    errorMessage = null,
                    roomCode = "",
                    mySeat = null,
                    roomStatus = "",
                ),
            )
        }

        scope.launch {
            if (previousOnline.roomCode.isNotEmpty() && previousOnline.mySeat != null) {
                val wasWaitingAlone = previousOnline.roomStatus == OnlineRoomStatus.ESPERANDO &&
                    !previousOnline.isOpponentJoined
                withTimeoutOrNull(ONLINE_CLEANUP_TIMEOUT_MS) {
                    onlineRepository.leaveRoom(
                        roomCode = previousOnline.roomCode,
                        seat = previousOnline.mySeat,
                        deleteIfWaiting = wasWaitingAlone,
                    )
                }
            }
            onlineRepository.joinRoom(rawCode = rawCode, playerName = playerName)
                .onSuccess { handle ->
                    startObservingOnlineRoom(handle)
                }
                .onFailure { error ->
                    _uiState.update { current ->
                        current.copy(
                            onlineState = current.onlineState.copy(
                                isLoading = false,
                                errorMessage = error.message,
                            ),
                        )
                    }
                }
        }
    }

    fun leaveOnlineRoom(exitOnlineMode: Boolean = false) {
        val previousOnline = _uiState.value.onlineState
        stopObservingOnlineRoom()
        val restoredConfig = savedLocalMatchConfig ?: _uiState.value.matchConfig
        if (exitOnlineMode) {
            savedLocalMatchConfig = null
        }

        roundCounter++
        roundMoveCount = 0
        _uiState.update { current ->
            current.copy(
                gameState = GameState(
                    currentPlayer = Player.X,
                    gameMode = restoredConfig.mode.toDomainMode(),
                    variant = restoredConfig.variant,
                ),
                pieces = emptyList(),
                lastMove = null,
                lastLanding = null,
                matchConfig = restoredConfig,
                scoreX = 0,
                scoreO = 0,
                draws = 0,
                startingPlayer = Player.X,
                isCpuThinking = false,
                seriesWinner = null,
                seriesRoundsPlayed = 0,
                seriesTotalMoves = 0,
                onlineState = if (exitOnlineMode) {
                    OnlineUiState()
                } else {
                    OnlineUiState(
                        isOnlineMode = true,
                        selectedLobbyMode = previousOnline.selectedLobbyMode,
                        currentUid = previousOnline.currentUid,
                    )
                },
            )
        }

        flushOnlineRoomLeaveAsync(
            previousOnline = previousOnline,
            goOfflineAfter = exitOnlineMode,
        )
    }

    fun requestOnlineRematch() {
        val online = _uiState.value.onlineState
        if (!online.isOnlineMode) return
        if (online.roomStatus != OnlineRoomStatus.TERMINADA) return
        if (online.myWantsRematch || online.isRequestingRematch) return
        val seat = online.mySeat ?: return
        val code = online.roomCode.ifEmpty { return }

        _uiState.update { current ->
            current.copy(
                onlineState = current.onlineState.copy(
                    isRequestingRematch = true,
                    errorMessage = null,
                ),
            )
        }

        scope.launch {
            onlineRepository.requestRematch(roomCode = code, seat = seat)
                .onSuccess {
                    _uiState.update { current ->
                        current.copy(
                            onlineState = current.onlineState.copy(isRequestingRematch = false),
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { current ->
                        current.copy(
                            onlineState = current.onlineState.copy(
                                isRequestingRematch = false,
                                errorMessage = error.message,
                            ),
                        )
                    }
                }
        }
    }

    private data class PendingOptimisticOnlineMove(
        val roomCode: String,
        val expectedSequence: Int,
        val expectedRoomStatus: String,
        val expectedBoard: List<Player?>,
        val rollbackGameState: GameState,
        val rollbackPieces: List<UiPiece>,
        val rollbackLastMove: LastMove?,
        val rollbackLastLanding: LandingPulse?,
        val rollbackScoreX: Int,
        val rollbackScoreO: Int,
        val rollbackDraws: Int,
        val rollbackCompletedRounds: Int,
        val rollbackOnlineState: OnlineUiState,
        val rollbackLastProcessedSequence: Int?,
        val rollbackRoundMoveCount: Int,
        val rollbackPieceMintCounter: Int,
    )

    private fun startObservingOnlineRoom(handle: OnlineSessionHandle) {
        onlineRoomJob?.cancel()
        roundCounter++
        roundMoveCount = 0
        onlinePieceMintCounter = 0
        lastProcessedOnlineSequence = null
        lastConfirmedOnlineSala = null
        pendingOptimisticMove = null

        val onlineMatchConfig = MatchConfig(
            mode = GameMode.LOCAL_TWO_PLAYERS,
            series = MatchSeries.FREE,
            variant = handle.mode.toDomainVariant(),
            isBlitzEnabled = false,
        )

        _uiState.update { current ->
            current.copy(
                gameState = GameState(
                    currentPlayer = Player.X,
                    gameMode = onlineMatchConfig.mode.toDomainMode(),
                    variant = onlineMatchConfig.variant,
                ),
                pieces = emptyList(),
                lastMove = null,
                lastLanding = null,
                matchConfig = onlineMatchConfig,
                scoreX = 0,
                scoreO = 0,
                draws = 0,
                startingPlayer = Player.X,
                isCpuThinking = false,
                seriesWinner = null,
                seriesRoundsPlayed = 0,
                seriesTotalMoves = 0,
                isDailyChallengeMode = false,
                blitzRemainingMs = BLITZ_TURN_DURATION_MS,
                isBlitzTimerActive = false,
                onlineState = current.onlineState.copy(
                    isOnlineMode = true,
                    selectedLobbyMode = handle.mode,
                    isLoading = false,
                    isSubmittingMove = false,
                    isRequestingRematch = false,
                    errorMessage = null,
                    currentUid = handle.userId,
                    roomCode = handle.roomCode,
                    mySeat = handle.seat,
                    onlineMode = handle.mode,
                    roomStatus = OnlineRoomStatus.ESPERANDO,
                    lastSequence = 0,
                    fadingCellX = null,
                    fadingCellO = null,
                ),
            )
        }

        onlineRoomJob = scope.launch {
            try {
                onlineRepository.observeRoom(
                    roomCode = handle.roomCode,
                    seat = handle.seat,
                ).collect { sala ->
                    handleOnlineRoomSnapshot(handle = handle, sala = sala)
                }
            } catch (error: Throwable) {
                if (isActive) {
                    _uiState.update { current ->
                        if (!current.onlineState.isOnlineMode || current.onlineState.roomCode != handle.roomCode) {
                            current
                        } else {
                            current.copy(
                                onlineState = current.onlineState.copy(
                                    isLoading = false,
                                    isSubmittingMove = false,
                                    isRequestingRematch = false,
                                    errorMessage = error.message,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun handleOnlineRoomSnapshot(
        handle: OnlineSessionHandle,
        sala: SalaFirebase,
    ) {
        lastConfirmedOnlineSala = sala

        val mode = OnlineGameMode.fromFirebase(sala.modo)
        val incomingSeq = sala.partida.ultimoMovimiento.secuencia
        val prevSeq = lastProcessedOnlineSequence

        val myJugador = sala.jugadores.forSeat(handle.seat)
        val opponentJugador = sala.jugadores.forSeat(handle.seat.opponent())
        val opponentJoined = opponentJugador.id.isNotEmpty()
        val fadingX = sala.partida.fadingCellForX(mode)
        val fadingO = sala.partida.fadingCellForO(mode)

        fun OnlineUiState.withRoomMetadata(
            clearSubmitting: Boolean,
            clearRematchRequesting: Boolean,
        ): OnlineUiState = copy(
            isOnlineMode = true,
            isLoading = false,
            isSubmittingMove = if (clearSubmitting) false else isSubmittingMove,
            isRequestingRematch = if (clearRematchRequesting) false else isRequestingRematch,
            currentUid = handle.userId,
            roomCode = handle.roomCode,
            mySeat = handle.seat,
            onlineMode = mode,
            roomStatus = sala.estado,
            playerXName = sala.jugadores.x.nombre.ifEmpty { "Jugador X" },
            playerOName = sala.jugadores.o.nombre.ifEmpty { "Jugador O" },
            isOpponentJoined = opponentJoined,
            isMyConnected = myJugador.conectado,
            isOpponentConnected = opponentJoined && opponentJugador.conectado,
            myWantsRematch = myJugador.quiereRevancha,
            opponentWantsRematch = opponentJoined && opponentJugador.quiereRevancha,
            lastSequence = incomingSeq,
            fadingCellX = fadingX,
            fadingCellO = fadingO,
        )

        // 0. Handle snapshots arriving while a local optimistic move is awaiting server confirmation
        val pending = pendingOptimisticMove
        if (pending != null && pending.roomCode == handle.roomCode) {
            when {
                // Pre-commit metadata snapshot (e.g., rival conectado changed while move is in-flight):
                // update presence/rematch flags without reverting optimistic board or misdetecting rematch.
                incomingSeq == pending.rollbackLastProcessedSequence -> {
                    _uiState.update { current ->
                        current.copy(
                            onlineState = current.onlineState.copy(
                                isOpponentJoined = opponentJoined,
                                isMyConnected = myJugador.conectado,
                                isOpponentConnected = opponentJoined && opponentJugador.conectado,
                                myWantsRematch = myJugador.quiereRevancha,
                                opponentWantsRematch = opponentJoined && opponentJugador.quiereRevancha,
                            ),
                        )
                    }
                    return
                }

                // Server confirmed our exact optimistic move (including optimistic victories):
                // clear submitting flag and sync metadata with ZERO duplicate audio/haptic/shader/particle effects!
                incomingSeq == pending.expectedSequence &&
                    sala.estado == pending.expectedRoomStatus &&
                    sala.partida.toDomainBoard() == pending.expectedBoard -> {
                    pendingOptimisticMove = null
                    _uiState.update { current ->
                        current.copy(
                            onlineState = current.onlineState.withRoomMetadata(
                                clearSubmitting = true,
                                clearRematchRequesting = false,
                            ),
                        )
                    }
                    return
                }

                // Server accepted a different board at the expected sequence (rare race):
                // rollback baseline and fall through to apply authoritative server state cleanly.
                incomingSeq == pending.expectedSequence -> {
                    pendingOptimisticMove = null
                    lastProcessedOnlineSequence = pending.rollbackLastProcessedSequence
                    roundMoveCount = pending.rollbackRoundMoveCount
                    onlinePieceMintCounter = pending.rollbackPieceMintCounter
                    _uiState.update { current ->
                        current.copy(
                            gameState = pending.rollbackGameState,
                            pieces = pending.rollbackPieces,
                            lastMove = pending.rollbackLastMove,
                            lastLanding = pending.rollbackLastLanding,
                            scoreX = pending.rollbackScoreX,
                            scoreO = pending.rollbackScoreO,
                            draws = pending.rollbackDraws,
                            completedRounds = pending.rollbackCompletedRounds,
                            onlineState = pending.rollbackOnlineState.copy(isSubmittingMove = false),
                        )
                    }
                }

                // Server moved past our optimistic sequence (e.g., coalesced opponent reply) or reset:
                else -> {
                    pendingOptimisticMove = null
                }
            }
        }

        val currentPrevSeq = lastProcessedOnlineSequence

        // 1. First snapshot on entering/rejoining room: hydrate state without firing move audio/shader
        if (currentPrevSeq == null) {
            lastProcessedOnlineSequence = incomingSeq
            roundMoveCount = incomingSeq
            val initialDomainState = sala.toDomainGameState(localSelectedCellIndex = null)
            val initialPieces = mintOnlineBoardPieces(initialDomainState.board, roundCounter)

            _uiState.update { current ->
                current.copy(
                    gameState = initialDomainState,
                    pieces = initialPieces,
                    lastMove = null,
                    lastLanding = null,
                    matchConfig = current.matchConfig.copy(variant = mode.toDomainVariant()),
                    startingPlayer = if (incomingSeq == 0) initialDomainState.currentPlayer else current.startingPlayer,
                    onlineState = current.onlineState.withRoomMetadata(
                        clearSubmitting = true,
                        clearRematchRequesting = true,
                    ),
                )
            }
            return
        }

        // 2. Rematch reset detected: sequence returned to 0 or decreased vs last processed sequence
        val isRematchReset = incomingSeq < currentPrevSeq || (currentPrevSeq > 0 && incomingSeq == 0)
        if (isRematchReset && incomingSeq == 0) {
            pendingOptimisticMove = null
            roundCounter++
            roundMoveCount = 0
            onlinePieceMintCounter = 0
            lastProcessedOnlineSequence = 0
            val resetDomainState = sala.toDomainGameState(localSelectedCellIndex = null)

            _uiState.update { current ->
                current.copy(
                    gameState = resetDomainState,
                    pieces = emptyList(),
                    lastMove = null,
                    lastLanding = null,
                    matchConfig = current.matchConfig.copy(variant = mode.toDomainVariant()),
                    startingPlayer = resetDomainState.currentPlayer,
                    onlineState = current.onlineState.withRoomMetadata(
                        clearSubmitting = true,
                        clearRematchRequesting = true,
                    ),
                )
            }
            return
        }

        // 3. Same sequence (presence / rematch vote / room status update): zero duplicate effects
        if (!isRematchReset && incomingSeq == currentPrevSeq) {
            _uiState.update { current ->
                val keepLocalSelection = if (
                    sala.estado == OnlineRoomStatus.JUGANDO &&
                    sala.partida.turno == handle.seat.playerSymbol
                ) {
                    current.gameState.selectedCellIndex
                } else {
                    null
                }
                val refreshedDomainState = sala.toDomainGameState(localSelectedCellIndex = keepLocalSelection)
                current.copy(
                    gameState = refreshedDomainState,
                    matchConfig = current.matchConfig.copy(variant = mode.toDomainVariant()),
                    onlineState = current.onlineState.withRoomMetadata(
                        clearSubmitting = false,
                        clearRematchRequesting = false,
                    ),
                )
            }
            return
        }

        // 4. Sequence incremented (or coalesced rematch + first move where 0 < incomingSeq < currentPrevSeq)
        val effectivePrevSeq = if (isRematchReset) {
            roundCounter++
            roundMoveCount = 0
            onlinePieceMintCounter = 0
            0
        } else {
            currentPrevSeq
        }

        lastProcessedOnlineSequence = incomingSeq
        roundMoveCount = incomingSeq

        var eventsToEmit: List<GameFeedbackEvent> = emptyList()
        val updatedDomainState = sala.toDomainGameState(localSelectedCellIndex = null)

        _uiState.update { current ->
            val baselineBoard = if (isRematchReset) {
                List(GameState.BOARD_SIZE) { null }
            } else {
                current.gameState.board
            }
            val baselinePieces = if (isRematchReset) {
                emptyList()
            } else {
                current.pieces
            }
            val baselineWasGameOver = if (isRematchReset) {
                false
            } else {
                current.gameState.isGameOver
            }

            val syncResult = syncOnlinePieces(
                mode = mode,
                currentPieces = baselinePieces,
                previousBoard = baselineBoard,
                updatedBoard = updatedDomainState.board,
                lastMoveCell = sala.partida.ultimoMovimiento.casilla,
                originCell = sala.partida.ultimoMovimiento.casillaOrigen,
                roundId = roundCounter,
                sequenceDelta = incomingSeq - effectivePrevSeq,
                isDragDrop = false,
            )

            val landing = syncResult.landingPulse
            val newWinner = updatedDomainState.winner
            val isDrawEnded = updatedDomainState.isDraw && newWinner == null
            val roundNewlyEnded = !baselineWasGameOver && (newWinner != null || isDrawEnded)

            eventsToEmit = buildList {
                if (landing != null) {
                    if (landing.isMove) {
                        add(GameFeedbackEvent.PieceMoved(incomingSeq))
                    } else {
                        add(GameFeedbackEvent.PiecePlaced(incomingSeq))
                    }
                }
                if (roundNewlyEnded) {
                    if (newWinner != null) {
                        val didLocalPlayerWin = newWinner == handle.seat.toDomainPlayer()
                        add(
                            if (didLocalPlayerWin) {
                                GameFeedbackEvent.RoundWon(newWinner)
                            } else {
                                GameFeedbackEvent.RoundLost
                            },
                        )
                    } else if (isDrawEnded) {
                        add(GameFeedbackEvent.RoundDrawn)
                    }
                }
            }

            val recordedLastMove = if (landing != null && syncResult.movedPieceId != null) {
                LastMove(
                    pieceId = syncResult.movedPieceId,
                    fromIndex = syncResult.fromIndex,
                    toIndex = landing.cellIndex,
                    player = landing.player,
                    isWinningMove = newWinner != null,
                )
            } else if (isRematchReset) {
                null
            } else {
                current.lastMove
            }

            current.copy(
                gameState = updatedDomainState,
                pieces = syncResult.pieces,
                lastMove = recordedLastMove,
                lastLanding = landing ?: if (isRematchReset) null else current.lastLanding,
                matchConfig = current.matchConfig.copy(variant = mode.toDomainVariant()),
                scoreX = if (roundNewlyEnded && newWinner == Player.X) current.scoreX + 1 else current.scoreX,
                scoreO = if (roundNewlyEnded && newWinner == Player.O) current.scoreO + 1 else current.scoreO,
                draws = if (roundNewlyEnded && isDrawEnded) current.draws + 1 else current.draws,
                completedRounds = if (roundNewlyEnded) current.completedRounds + 1 else current.completedRounds,
                onlineState = current.onlineState.withRoomMetadata(
                    clearSubmitting = true,
                    clearRematchRequesting = isRematchReset,
                ),
            )
        }

        eventsToEmit.forEach { _feedbackEvents.tryEmit(it) }
    }

    private fun handleOnlineCellTap(snapshot: GameUiState, index: Int) {
        if (isHumanInputBlocked(snapshot)) return
        if (index !in 0 until GameState.BOARD_SIZE) return

        val online = snapshot.onlineState
        val seat = online.mySeat ?: return
        val myPlayer = seat.toDomainPlayer()
        val roomCode = online.roomCode.ifEmpty { return }
        val gs = snapshot.gameState

        if (online.onlineMode == OnlineGameMode.SHIFT && gs.phase == GamePhase.MOVEMENT) {
            val tappedOccupant = gs.board[index]
            when {
                tappedOccupant == myPlayer -> {
                    // Local-only piece selection/deselection/switch without writing to Firebase
                    val nextSelection = if (gs.selectedCellIndex == index) null else index
                    _uiState.update { current ->
                        if (!current.isMyOnlineTurn) {
                            current
                        } else {
                            current.copy(
                                gameState = current.gameState.copy(selectedCellIndex = nextSelection),
                            )
                        }
                    }
                    markShiftTipSeenIfNeeded()
                    _feedbackEvents.tryEmit(GameFeedbackEvent.PieceSelected)
                }

                tappedOccupant != null -> {
                    // Tapping opponent piece in MOVEMENT leaves current selection untouched
                    return
                }

                else -> {
                    val selectedFrom = gs.selectedCellIndex ?: return
                    if (gs.board.getOrNull(selectedFrom) != myPlayer) {
                        _uiState.update { current ->
                            current.copy(gameState = current.gameState.copy(selectedCellIndex = null))
                        }
                        return
                    }
                    markShiftTipSeenIfNeeded()
                    submitOnlineMove(
                        roomCode = roomCode,
                        seat = seat,
                        toCell = index,
                        fromCell = selectedFrom,
                        isDragDrop = false,
                    )
                }
            }
            return
        }

        // Placement turn (CLASICO, INFINITO, or SHIFT placement phase)
        if (gs.board[index] != null) {
            if (online.onlineMode == OnlineGameMode.INFINITO) {
                _feedbackEvents.tryEmit(GameFeedbackEvent.InvalidAction)
            }
            return
        }
        submitOnlineMove(
            roomCode = roomCode,
            seat = seat,
            toCell = index,
            fromCell = null,
            isDragDrop = false,
        )
    }

    private fun handleOnlineDragMove(
        snapshot: GameUiState,
        fromIndex: Int,
        toIndex: Int,
    ) {
        if (isHumanInputBlocked(snapshot)) return
        if (fromIndex !in 0 until GameState.BOARD_SIZE || toIndex !in 0 until GameState.BOARD_SIZE) return

        val online = snapshot.onlineState
        val seat = online.mySeat ?: return
        val myPlayer = seat.toDomainPlayer()
        val roomCode = online.roomCode.ifEmpty { return }
        val gs = snapshot.gameState

        if (online.onlineMode != OnlineGameMode.SHIFT || gs.phase != GamePhase.MOVEMENT) return
        if (gs.board[fromIndex] != myPlayer || gs.board[toIndex] != null) {
            _feedbackEvents.tryEmit(GameFeedbackEvent.InvalidAction)
            return
        }

        markShiftTipSeenIfNeeded()
        submitOnlineMove(
            roomCode = roomCode,
            seat = seat,
            toCell = toIndex,
            fromCell = fromIndex,
            isDragDrop = true,
        )
    }

    private fun submitOnlineMove(
        roomCode: String,
        seat: OnlineSeat,
        toCell: Int,
        fromCell: Int?,
        isDragDrop: Boolean,
    ) {
        val baseSala = lastConfirmedOnlineSala
        var optimisticEvents: List<GameFeedbackEvent> = emptyList()

        if (baseSala != null) {
            val mode = OnlineGameMode.fromFirebase(baseSala.modo)
            val predicted = calculateTurnOutcome(
                mode = mode,
                currentPartida = baseSala.partida,
                seat = seat,
                toCell = toCell,
                fromCell = fromCell,
                checkWinnerUseCase = checkWinnerUseCase,
            )
            if (predicted == null) {
                _feedbackEvents.tryEmit(GameFeedbackEvent.InvalidAction)
                return
            }

            val currentSnapshot = _uiState.value
            val optimisticSala = baseSala.copy(
                estado = predicted.updatedRoomStatus,
                partida = predicted.updatedPartida,
            )
            val optimisticDomainState = optimisticSala.toDomainGameState(localSelectedCellIndex = null)
            val rollbackSeq = lastProcessedOnlineSequence
            val rollbackMoveCount = roundMoveCount
            val rollbackMintCounter = onlinePieceMintCounter
            val predictedSeq = predicted.updatedPartida.ultimoMovimiento.secuencia

            val syncResult = syncOnlinePieces(
                mode = mode,
                currentPieces = currentSnapshot.pieces,
                previousBoard = currentSnapshot.gameState.board,
                updatedBoard = optimisticDomainState.board,
                lastMoveCell = predicted.updatedPartida.ultimoMovimiento.casilla,
                originCell = predicted.updatedPartida.ultimoMovimiento.casillaOrigen,
                roundId = roundCounter,
                sequenceDelta = 1,
                isDragDrop = isDragDrop,
            )

            val landing = syncResult.landingPulse
            val newWinner = optimisticDomainState.winner
            val isDrawEnded = optimisticDomainState.isDraw && newWinner == null
            val roundNewlyEnded = !currentSnapshot.gameState.isGameOver && (newWinner != null || isDrawEnded)

            optimisticEvents = buildList {
                if (landing != null) {
                    if (landing.isMove) {
                        add(GameFeedbackEvent.PieceMoved(predictedSeq))
                    } else {
                        add(GameFeedbackEvent.PiecePlaced(predictedSeq))
                    }
                }
                if (roundNewlyEnded) {
                    if (newWinner != null) {
                        val didLocalPlayerWin = newWinner == seat.toDomainPlayer()
                        add(
                            if (didLocalPlayerWin) {
                                GameFeedbackEvent.RoundWon(newWinner)
                            } else {
                                GameFeedbackEvent.RoundLost
                            },
                        )
                    } else if (isDrawEnded) {
                        add(GameFeedbackEvent.RoundDrawn)
                    }
                }
            }

            val recordedLastMove = if (landing != null && syncResult.movedPieceId != null) {
                LastMove(
                    pieceId = syncResult.movedPieceId,
                    fromIndex = syncResult.fromIndex,
                    toIndex = landing.cellIndex,
                    player = landing.player,
                    isWinningMove = newWinner != null,
                )
            } else {
                currentSnapshot.lastMove
            }

            pendingOptimisticMove = PendingOptimisticOnlineMove(
                roomCode = roomCode,
                expectedSequence = predictedSeq,
                expectedRoomStatus = predicted.updatedRoomStatus,
                expectedBoard = optimisticDomainState.board,
                rollbackGameState = currentSnapshot.gameState.copy(selectedCellIndex = null),
                rollbackPieces = currentSnapshot.pieces,
                rollbackLastMove = currentSnapshot.lastMove,
                rollbackLastLanding = currentSnapshot.lastLanding,
                rollbackScoreX = currentSnapshot.scoreX,
                rollbackScoreO = currentSnapshot.scoreO,
                rollbackDraws = currentSnapshot.draws,
                rollbackCompletedRounds = currentSnapshot.completedRounds,
                rollbackOnlineState = currentSnapshot.onlineState,
                rollbackLastProcessedSequence = rollbackSeq,
                rollbackRoundMoveCount = rollbackMoveCount,
                rollbackPieceMintCounter = rollbackMintCounter,
            )

            lastProcessedOnlineSequence = predictedSeq
            roundMoveCount = predictedSeq

            _uiState.update { current ->
                current.copy(
                    gameState = optimisticDomainState,
                    pieces = syncResult.pieces,
                    lastMove = recordedLastMove,
                    lastLanding = landing ?: current.lastLanding,
                    scoreX = if (roundNewlyEnded && newWinner == Player.X) current.scoreX + 1 else current.scoreX,
                    scoreO = if (roundNewlyEnded && newWinner == Player.O) current.scoreO + 1 else current.scoreO,
                    draws = if (roundNewlyEnded && isDrawEnded) current.draws + 1 else current.draws,
                    completedRounds = if (roundNewlyEnded) current.completedRounds + 1 else current.completedRounds,
                    onlineState = current.onlineState.copy(
                        isSubmittingMove = true,
                        errorMessage = null,
                        roomStatus = predicted.updatedRoomStatus,
                        lastSequence = predictedSeq,
                        fadingCellX = predicted.updatedPartida.fadingCellForX(mode),
                        fadingCellO = predicted.updatedPartida.fadingCellForO(mode),
                    ),
                )
            }
            optimisticEvents.forEach { _feedbackEvents.tryEmit(it) }
        } else {
            _uiState.update { current ->
                current.copy(
                    gameState = current.gameState.copy(selectedCellIndex = null),
                    onlineState = current.onlineState.copy(
                        isSubmittingMove = true,
                        errorMessage = null,
                    ),
                )
            }
        }

        scope.launch {
            onlineRepository.submitMove(
                roomCode = roomCode,
                seat = seat,
                toCell = toCell,
                fromCell = fromCell,
            ).onFailure { error ->
                rollbackOptimisticOnlineMove(roomCode = roomCode, errorMessage = error.message)
                _feedbackEvents.tryEmit(GameFeedbackEvent.InvalidAction)
            }
        }
    }

    private fun rollbackOptimisticOnlineMove(
        roomCode: String,
        errorMessage: String?,
    ) {
        val pending = pendingOptimisticMove
        if (pending != null && pending.roomCode == roomCode) {
            pendingOptimisticMove = null
            lastProcessedOnlineSequence = pending.rollbackLastProcessedSequence
            roundMoveCount = pending.rollbackRoundMoveCount
            onlinePieceMintCounter = pending.rollbackPieceMintCounter
            _uiState.update { current ->
                if (!current.onlineState.isOnlineMode || current.onlineState.roomCode != roomCode) {
                    current
                } else {
                    current.copy(
                        gameState = pending.rollbackGameState,
                        pieces = pending.rollbackPieces,
                        lastMove = pending.rollbackLastMove,
                        lastLanding = pending.rollbackLastLanding,
                        scoreX = pending.rollbackScoreX,
                        scoreO = pending.rollbackScoreO,
                        draws = pending.rollbackDraws,
                        completedRounds = pending.rollbackCompletedRounds,
                        onlineState = pending.rollbackOnlineState.copy(
                            isSubmittingMove = false,
                            errorMessage = errorMessage,
                            isMyConnected = current.onlineState.isMyConnected,
                            isOpponentConnected = current.onlineState.isOpponentConnected,
                            isOpponentJoined = current.onlineState.isOpponentJoined,
                        ),
                    )
                }
            }
        } else {
            _uiState.update { current ->
                if (!current.onlineState.isOnlineMode || current.onlineState.roomCode != roomCode) {
                    current
                } else {
                    current.copy(
                        onlineState = current.onlineState.copy(
                            isSubmittingMove = false,
                            errorMessage = errorMessage,
                        ),
                    )
                }
            }
        }
    }

    private fun stopObservingOnlineRoom() {
        onlineRoomJob?.cancel()
        onlineRoomJob = null
        lastProcessedOnlineSequence = null
        onlinePieceMintCounter = 0
        lastConfirmedOnlineSala = null
        pendingOptimisticMove = null
    }

    private fun flushOnlineRoomLeaveAsync(
        previousOnline: OnlineUiState,
        goOfflineAfter: Boolean,
    ) {
        val activeCode = previousOnline.roomCode
        val activeSeat = previousOnline.mySeat
        val wasWaitingAlone = previousOnline.roomStatus == OnlineRoomStatus.ESPERANDO &&
            !previousOnline.isOpponentJoined

        scope.launch {
            if (activeCode.isNotEmpty() && activeSeat != null) {
                withTimeoutOrNull(ONLINE_CLEANUP_TIMEOUT_MS) {
                    onlineRepository.leaveRoom(
                        roomCode = activeCode,
                        seat = activeSeat,
                        deleteIfWaiting = wasWaitingAlone,
                    )
                }
            }
            if (goOfflineAfter && (!_uiState.value.onlineState.isOnlineMode || isAppInBackground)) {
                onlineRepository.setConnectionOnline(false)
            }
        }
    }

    private fun mintOnlineBoardPieces(
        board: List<Player?>,
        roundId: Int,
    ): List<UiPiece> = board.mapIndexedNotNull { index, player ->
        when (player) {
            Player.X, Player.O -> UiPiece(
                id = "r${roundId}_${player.name}_${++onlinePieceMintCounter}",
                player = player,
                cellIndex = index,
            )

            null -> null
        }
    }

    private fun syncOnlinePieces(
        mode: OnlineGameMode,
        currentPieces: List<UiPiece>,
        previousBoard: List<Player?>,
        updatedBoard: List<Player?>,
        lastMoveCell: Int,
        originCell: Int,
        roundId: Int,
        sequenceDelta: Int,
        isDragDrop: Boolean,
    ): PieceSyncResult {
        if (mode == OnlineGameMode.INFINITO) {
            val surviving = currentPieces.filter { piece ->
                val stillSameOccupant = updatedBoard.getOrNull(piece.cellIndex) == piece.player
                val reoccupiedInCoalescedBurst = sequenceDelta > 1 && piece.cellIndex == lastMoveCell
                stillSameOccupant && !reoccupiedInCoalescedBurst
            }
            val occupiedBySurviving = surviving.map { it.cellIndex }.toSet()
            val newlyMinted = updatedBoard.mapIndexedNotNull { index, occupant ->
                if (occupant != null && index !in occupiedBySurviving) {
                    UiPiece(
                        id = "r${roundId}_${occupant.name}_${++onlinePieceMintCounter}",
                        player = occupant,
                        cellIndex = index,
                    )
                } else {
                    null
                }
            }
            val merged = surviving + newlyMinted
            val landedPiece = if (lastMoveCell in 0 until GameState.BOARD_SIZE) {
                merged.firstOrNull { it.cellIndex == lastMoveCell }
            } else {
                newlyMinted.lastOrNull()
            }

            return PieceSyncResult(
                pieces = merged,
                landingPulse = landedPiece?.let { piece ->
                    LandingPulse(
                        cellIndex = piece.cellIndex,
                        player = piece.player,
                        isMove = false,
                        isDragDrop = false,
                        sequence = ++landingCounter,
                    )
                },
                movedPieceId = landedPiece?.id,
                fromIndex = null,
            )
        }

        // Authoritative SHIFT movement using `casillaOrigen` (works even when sequenceDelta > 1)
        if (mode == OnlineGameMode.SHIFT &&
            originCell in 0 until GameState.BOARD_SIZE &&
            lastMoveCell in 0 until GameState.BOARD_SIZE &&
            originCell != lastMoveCell
        ) {
            val movedPlayer = updatedBoard[lastMoveCell]
            if (movedPlayer != null) {
                var movedPieceId: String? = null
                val updatedExisting = currentPieces.mapNotNull { piece ->
                    when {
                        movedPieceId == null && piece.cellIndex == originCell && piece.player == movedPlayer -> {
                            movedPieceId = piece.id
                            piece.copy(cellIndex = lastMoveCell)
                        }

                        updatedBoard.getOrNull(piece.cellIndex) == piece.player -> piece
                        else -> null
                    }
                }
                val occupiedCells = updatedExisting.map { it.cellIndex }.toSet()
                val missingMinted = updatedBoard.mapIndexedNotNull { index, occupant ->
                    if (occupant != null && index !in occupiedCells) {
                        val minted = UiPiece(
                            id = "r${roundId}_${occupant.name}_${++onlinePieceMintCounter}",
                            player = occupant,
                            cellIndex = index,
                        )
                        if (movedPieceId == null && index == lastMoveCell) {
                            movedPieceId = minted.id
                        }
                        minted
                    } else {
                        null
                    }
                }
                val finalPieces = updatedExisting + missingMinted
                val resolvedMovedId = movedPieceId ?: finalPieces.firstOrNull { it.cellIndex == lastMoveCell }?.id
                if (resolvedMovedId != null) {
                    return PieceSyncResult(
                        pieces = finalPieces,
                        landingPulse = LandingPulse(
                            cellIndex = lastMoveCell,
                            player = movedPlayer,
                            isMove = true,
                            isDragDrop = isDragDrop,
                            sequence = ++landingCounter,
                        ),
                        movedPieceId = resolvedMovedId,
                        fromIndex = originCell,
                    )
                }
            }
        }

        if (sequenceDelta == 1) {
            val removedIndices = mutableListOf<Int>()
            val addedIndices = mutableListOf<Int>()
            for (i in updatedBoard.indices) {
                val prev = previousBoard.getOrNull(i)
                val next = updatedBoard[i]
                if (prev != next) {
                    if (prev != null && next == null) removedIndices.add(i)
                    if (prev == null && next != null) addedIndices.add(i)
                }
            }

            if (mode == OnlineGameMode.SHIFT && removedIndices.size == 1 && addedIndices.size == 1) {
                val fromIndex = removedIndices.first()
                val toIndex = addedIndices.first()
                val movedPlayer = updatedBoard[toIndex]
                if (movedPlayer != null) {
                    var movedPieceId: String? = null
                    val updatedPieces = currentPieces.map { piece ->
                        if (movedPieceId == null && piece.cellIndex == fromIndex && piece.player == movedPlayer) {
                            movedPieceId = piece.id
                            piece.copy(cellIndex = toIndex)
                        } else {
                            piece
                        }
                    }
                    if (movedPieceId != null) {
                        return PieceSyncResult(
                            pieces = updatedPieces,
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

            if (removedIndices.isEmpty() && addedIndices.size == 1) {
                val toIndex = addedIndices.first()
                val addedPlayer = updatedBoard[toIndex]
                if (addedPlayer != null) {
                    val newPiece = UiPiece(
                        id = "r${roundId}_${addedPlayer.name}_${++onlinePieceMintCounter}",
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
        }

        val rebuiltPieces = mintOnlineBoardPieces(updatedBoard, roundId)
        val landedPiece = if (lastMoveCell in 0 until GameState.BOARD_SIZE) {
            rebuiltPieces.firstOrNull { it.cellIndex == lastMoveCell }
        } else {
            null
        }
        val validOrigin = originCell.takeIf { it in 0 until GameState.BOARD_SIZE && it != lastMoveCell }
        val isShiftMove = mode == OnlineGameMode.SHIFT && (
            validOrigin != null || (
                updatedBoard.count { it == Player.X } >= GameState.MAX_PIECES_PER_PLAYER &&
                    updatedBoard.count { it == Player.O } >= GameState.MAX_PIECES_PER_PLAYER
                )
            )
        return PieceSyncResult(
            pieces = rebuiltPieces,
            landingPulse = landedPiece?.let { piece ->
                LandingPulse(
                    cellIndex = piece.cellIndex,
                    player = piece.player,
                    isMove = isShiftMove,
                    isDragDrop = isDragDrop,
                    sequence = ++landingCounter,
                )
            },
            movedPieceId = landedPiece?.id,
            fromIndex = validOrigin,
        )
    }

    // endregion

    companion object {
        private const val CPU_MIN_THINK_MS = 420L
        private const val CPU_MAX_THINK_MS = 550L
        private const val CPU_MOVE_LIFT_PAUSE_MS = 280L
        private const val BLITZ_TURN_DURATION_MS = GameUiState.DEFAULT_BLITZ_TOTAL_MS
        private const val BLITZ_TICK_MS = 50L
        private const val ONLINE_CLEANUP_TIMEOUT_MS = 1_500L
    }
}
