package com.sv.shiftxo.presentation.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sv.shiftxo.R
import com.sv.shiftxo.data.local.PlayerStats
import com.sv.shiftxo.data.remote.OnlineGameMode
import com.sv.shiftxo.data.remote.OnlineRoomStatus
import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.DailyPuzzle
import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.feedback.ShiftHapticEngine
import com.sv.shiftxo.presentation.feedback.ShiftSoundEngine
import com.sv.shiftxo.presentation.state.DailyChallengeStatus
import com.sv.shiftxo.presentation.state.GameFeedbackEvent
import com.sv.shiftxo.presentation.state.GameMode
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.LastMove
import com.sv.shiftxo.presentation.state.MatchConfig
import com.sv.shiftxo.presentation.state.MatchSeries
import com.sv.shiftxo.presentation.state.OnlineUiState
import com.sv.shiftxo.presentation.state.hudLabelRes
import com.sv.shiftxo.presentation.state.labelRes
import com.sv.shiftxo.presentation.state.nextEasier
import com.sv.shiftxo.presentation.state.nextHarder
import com.sv.shiftxo.presentation.state.toUiPieces
import com.sv.shiftxo.presentation.ui.components.BoardChoreographyCallbacks
import com.sv.shiftxo.presentation.ui.components.BoardGrid
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.components.ScoreHeader
import com.sv.shiftxo.presentation.ui.components.ShiftActionButton
import com.sv.shiftxo.presentation.ui.components.ShiftPlayIcon
import com.sv.shiftxo.presentation.ui.components.ShiftReplayIcon
import com.sv.shiftxo.presentation.ui.components.ShiftSecondaryCapsuleButton
import com.sv.shiftxo.presentation.ui.shaders.AmbientMeshBackground
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.PlayerOColor
import com.sv.shiftxo.presentation.ui.theme.PlayerOContainer
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
import com.sv.shiftxo.presentation.ui.theme.PlayerXContainer
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevated
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
import com.sv.shiftxo.presentation.ui.theme.TextHudBright
import com.sv.shiftxo.presentation.ui.theme.TextMuted
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextScoreInactive
import com.sv.shiftxo.presentation.ui.theme.TextSecondary
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor
import com.sv.shiftxo.presentation.viewmodel.GameViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private val FloatingStatusHeight = 52.dp
private val BlitzBarHeight = 24.dp
private val StatusToBoardSpacing = 8.dp
private val ErgonomicBoardTopBias = 14.dp
private val BottomZoneHeight = 64.dp
private val OnlineBottomZoneHeight = 84.dp
private val DisconnectedWarnColor = Color(0xFFFFA94D)
private val DisconnectedWarnContainer = Color(0xFF352212)
private val BlitzUrgentColor = Color(0xFFFF4D5A)
private val BlitzBadgeAccent = Color(0xFFFF7A45)
private val BlitzBadgeContainer = Color(0xFF3A1E15)
private const val SERIES_OVERLAY_INITIAL_DELAY_MS = 1200L
private const val DAILY_OVERLAY_INITIAL_DELAY_MS = 1100L
private const val REDUCED_OVERLAY_DELAY_MS = 400L
private const val SERIES_OVERLAY_POST_REPLAY_DELAY_MS = 900L

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    onNavigateHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val isPreview = LocalInspectionMode.current
    val context = LocalContext.current

    if (!isPreview) {
        BackHandler(onBack = onNavigateHome)
    }

    val soundEngine = remember(isPreview) {
        if (isPreview) null else ShiftSoundEngine(context.applicationContext)
    }
    val hapticEngine = remember(isPreview) {
        if (isPreview) null else ShiftHapticEngine(context.applicationContext)
    }

    SideEffect {
        soundEngine?.isEnabled = uiState.isSoundEnabled
        hapticEngine?.isEnabled = uiState.isHapticsEnabled
    }

    DisposableEffect(soundEngine) {
        onDispose {
            soundEngine?.release()
        }
    }

    LaunchedEffect(viewModel, soundEngine, hapticEngine) {
        viewModel.feedbackEvents.collect { event ->
            when (event) {
                GameFeedbackEvent.PieceSelected -> {
                    soundEngine?.playPickUp()
                    hapticEngine?.onPickUp()
                }

                is GameFeedbackEvent.PiecePlaced -> {
                    soundEngine?.playPlace(event.moveStep)
                    hapticEngine?.onDrop()
                }

                is GameFeedbackEvent.PieceMoved -> {
                    soundEngine?.playMove(event.moveStep)
                    hapticEngine?.onDrop()
                }

                GameFeedbackEvent.InvalidAction -> {
                    soundEngine?.playInvalid()
                    hapticEngine?.onInvalid()
                }

                is GameFeedbackEvent.RoundWon -> {
                    soundEngine?.playVictory()
                    hapticEngine?.onVictory()
                }

                GameFeedbackEvent.RoundLost -> {
                    soundEngine?.playDefeat()
                    hapticEngine?.onDefeat()
                }

                GameFeedbackEvent.RoundDrawn -> {
                    soundEngine?.playDraw()
                    hapticEngine?.onDraw()
                }

                GameFeedbackEvent.BlitzWarningTick -> {
                    hapticEngine?.onPickUp()
                }
            }
        }
    }

    GameScreenContent(
        uiState = uiState,
        onCellTap = viewModel::onCellTap,
        onDragMove = viewModel::onDragMove,
        onDragPickup = viewModel::onDragPickup,
        onDragInvalidDrop = viewModel::onDragInvalidDrop,
        onDeselectCell = viewModel::onDeselectCell,
        onPlayAgain = viewModel::onPlayAgain,
        onRequestOnlineRematch = viewModel::requestOnlineRematch,
        onRetryDaily = viewModel::retryDailyChallenge,
        onRematchSeries = viewModel::onRematchSeries,
        onChangeDifficultyAndRematch = viewModel::startSeriesWithDifficulty,
        onResetScores = viewModel::onResetScores,
        onToggleSound = viewModel::onToggleSound,
        onToggleHaptics = viewModel::onToggleHaptics,
        onToggleReduceAnimations = viewModel::onToggleReduceAnimations,
        onDismissShiftTip = viewModel::onDismissShiftTip,
        onSetTimerPaused = viewModel::onSetTimerPaused,
        onSetReplayActive = viewModel::onSetReplayActive,
        onNavigateHome = onNavigateHome,
        onReplayPickupFeedback = {
            soundEngine?.playPickUp()
            hapticEngine?.onPickUp()
        },
        onReplayLandFeedback = { isMove ->
            if (isMove) {
                soundEngine?.playMove(4)
            } else {
                soundEngine?.playPlace(3)
            }
            hapticEngine?.onDrop()
        },
        onReplayVictoryFeedback = { isCpuDefeat ->
            if (isCpuDefeat) {
                soundEngine?.playDefeat()
                hapticEngine?.onDefeat()
            } else {
                soundEngine?.playVictory()
                hapticEngine?.onVictory()
            }
        },
        modifier = modifier,
    )
}

@Composable
fun GameScreenContent(
    uiState: GameUiState,
    onCellTap: (Int) -> Unit,
    onDragMove: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onDragPickup: (fromIndex: Int) -> Unit = {},
    onDragInvalidDrop: () -> Unit = {},
    onDeselectCell: (cellIndex: Int) -> Unit = {},
    onPlayAgain: () -> Unit,
    onRequestOnlineRematch: () -> Unit = {},
    onRetryDaily: () -> Unit = {},
    onRematchSeries: () -> Unit = {},
    onChangeDifficultyAndRematch: (CpuDifficulty) -> Unit = {},
    onResetScores: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit = {},
    onToggleReduceAnimations: () -> Unit = {},
    onDismissShiftTip: () -> Unit = {},
    onSetTimerPaused: (Boolean) -> Unit = {},
    onSetReplayActive: (Boolean) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onReplayPickupFeedback: () -> Unit = {},
    onReplayLandFeedback: (isMove: Boolean) -> Unit = {},
    onReplayVictoryFeedback: (isCpuDefeat: Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val context = LocalContext.current
    val gameState = uiState.gameState
    val isDailyMode = uiState.isDailyChallengeMode
    val onlineState = uiState.onlineState
    val isOnlineMode = onlineState.isOnlineMode
    val dailyPuzzleNumber = uiState.dailyPuzzle?.puzzleNumber ?: uiState.todayPuzzleNumber
    val activeAccent = when {
        isDailyMode && uiState.dailyStatus == DailyChallengeStatus.FAILED -> PlayerOColor
        isDailyMode && uiState.dailyStatus == DailyChallengeStatus.SOLVED -> PlayerXColor
        uiState.seriesWinner != null -> uiState.seriesWinner.accentColor()
        gameState.winner != null -> gameState.winner.accentColor()
        gameState.isDraw -> Color(0xFF7D92B6)
        else -> gameState.currentPlayer.accentColor()
    }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showResetScoresDialog by remember { mutableStateOf(false) }

    // Visual replay & delayed overlay state (purely presentation, cancels on round reset)
    var replayTrigger by remember { mutableIntStateOf(0) }
    var isReplayingWinMove by remember { mutableStateOf(false) }
    var showSeriesOverlay by remember { mutableStateOf(isPreview && uiState.seriesWinner != null) }
    var returnToSeriesAfterReplay by remember { mutableStateOf(false) }
    var showDailySolvedOverlay by remember {
        mutableStateOf(
            isPreview && isDailyMode && uiState.dailyStatus == DailyChallengeStatus.SOLVED,
        )
    }
    var returnToDailyOverlayAfterReplay by remember { mutableStateOf(false) }
    var celebrationReadyCount by remember { mutableIntStateOf(0) }

    val showShiftLiveTip = !uiState.hasSeenShiftTip &&
        !isDailyMode &&
        gameState.variant == GameVariant.SHIFT &&
        gameState.phase == GamePhase.MOVEMENT &&
        !gameState.isGameOver &&
        !uiState.isCpuThinking &&
        if (isOnlineMode) {
            uiState.isMyOnlineTurn
        } else {
            (uiState.matchConfig.mode == GameMode.LOCAL_TWO_PLAYERS || gameState.currentPlayer == Player.X)
        }

    val showBlitzBar = uiState.matchConfig.isBlitzEnabled && !isDailyMode && !isOnlineMode
    val canReplayWinningShiftMove = gameState.winner != null &&
        gameState.timedOutPlayer == null &&
        (gameState.variant == GameVariant.SHIFT || isOnlineMode) &&
        uiState.lastMove != null

    val latestModalOpen = rememberUpdatedState(showSettingsSheet || showResetScoresDialog)
    val latestOnSetTimerPaused = rememberUpdatedState(onSetTimerPaused)

    LaunchedEffect(showSettingsSheet, showResetScoresDialog) {
        onSetTimerPaused(showSettingsSheet || showResetScoresDialog)
    }

    LaunchedEffect(isReplayingWinMove) {
        onSetReplayActive(isReplayingWinMove)
    }

    if (!isPreview) {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> latestOnSetTimerPaused.value(true)
                    Lifecycle.Event.ON_RESUME -> latestOnSetTimerPaused.value(latestModalOpen.value)
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    val isWaitingForSeriesOverlay = !isDailyMode &&
        uiState.seriesWinner != null &&
        !showSeriesOverlay &&
        !isReplayingWinMove
    val isWaitingForDailyOverlay = isDailyMode &&
        uiState.dailyStatus == DailyChallengeStatus.SOLVED &&
        !showDailySolvedOverlay &&
        !isReplayingWinMove

    LaunchedEffect(gameState.winner, uiState.seriesWinner, isDailyMode, uiState.dailyStatus) {
        if (gameState.winner == null) {
            replayTrigger = 0
            isReplayingWinMove = false
            returnToSeriesAfterReplay = false
            returnToDailyOverlayAfterReplay = false
            celebrationReadyCount = 0
        }
        if (uiState.seriesWinner == null) {
            showSeriesOverlay = false
            returnToSeriesAfterReplay = false
        }
        if (!isDailyMode || uiState.dailyStatus != DailyChallengeStatus.SOLVED) {
            showDailySolvedOverlay = false
            returnToDailyOverlayAfterReplay = false
        }
    }

    LaunchedEffect(uiState.seriesWinner, celebrationReadyCount, isReplayingWinMove, uiState.reduceAnimations) {
        if (uiState.seriesWinner == null || isReplayingWinMove) return@LaunchedEffect
        if (isPreview) {
            showSeriesOverlay = true
            return@LaunchedEffect
        }
        if (celebrationReadyCount > 0 && !showSeriesOverlay) {
            val waitMs = when {
                uiState.reduceAnimations -> REDUCED_OVERLAY_DELAY_MS
                returnToSeriesAfterReplay -> SERIES_OVERLAY_POST_REPLAY_DELAY_MS
                else -> SERIES_OVERLAY_INITIAL_DELAY_MS
            }
            delay(waitMs)
            returnToSeriesAfterReplay = false
            showSeriesOverlay = true
        }
    }

    LaunchedEffect(
        isDailyMode,
        uiState.dailyStatus,
        celebrationReadyCount,
        isReplayingWinMove,
        uiState.reduceAnimations,
    ) {
        if (!isDailyMode || uiState.dailyStatus != DailyChallengeStatus.SOLVED || isReplayingWinMove) {
            return@LaunchedEffect
        }
        if (isPreview) {
            showDailySolvedOverlay = true
            return@LaunchedEffect
        }
        if (celebrationReadyCount > 0 && !showDailySolvedOverlay) {
            val waitMs = when {
                uiState.reduceAnimations -> REDUCED_OVERLAY_DELAY_MS
                returnToDailyOverlayAfterReplay -> SERIES_OVERLAY_POST_REPLAY_DELAY_MS
                else -> DAILY_OVERLAY_INITIAL_DELAY_MS
            }
            delay(waitMs)
            returnToDailyOverlayAfterReplay = false
            showDailySolvedOverlay = true
        }
    }

    val startSlowMoReplay: (fromSeriesOverlay: Boolean, fromDailyOverlay: Boolean) -> Unit =
        { fromSeriesOverlay, fromDailyOverlay ->
            if (!isReplayingWinMove && gameState.winner != null && uiState.lastMove != null) {
                if (fromSeriesOverlay) {
                    showSeriesOverlay = false
                    returnToSeriesAfterReplay = true
                }
                if (fromDailyOverlay) {
                    showDailySolvedOverlay = false
                    returnToDailyOverlayAfterReplay = true
                }
                isReplayingWinMove = true
                replayTrigger++
            }
        }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMeshBackground(
            accentColor = activeAccent,
            reduceAnimations = uiState.reduceAnimations,
            modifier = Modifier.fillMaxSize(),
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Compact top chrome: back + identity/mode tag + sound & settings + single HUD pill
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TopBrandHeader(
                        matchConfig = uiState.matchConfig,
                        isDailyChallengeMode = isDailyMode,
                        dailyPuzzleNumber = dailyPuzzleNumber,
                        onlineState = onlineState,
                        isSoundEnabled = uiState.isSoundEnabled,
                        onNavigateHome = onNavigateHome,
                        onToggleSound = onToggleSound,
                        onOpenSettings = { showSettingsSheet = true },
                    )

                    if (isDailyMode) {
                        DailyChallengeHudPill(
                            movesRemaining = uiState.dailyMovesRemaining,
                            maxMoves = uiState.dailyPuzzle?.maxPlayerMoves ?: DailyPuzzle.DEFAULT_MAX_MOVES,
                            attempts = uiState.dailyAttempts,
                            status = uiState.dailyStatus,
                            isCpuThinking = uiState.isCpuThinking,
                        )
                    } else {
                        ScoreHeader(
                            scoreX = uiState.scoreX,
                            scoreO = uiState.scoreO,
                            draws = uiState.draws,
                            currentPlayer = gameState.currentPlayer,
                            phase = gameState.phase,
                            winner = gameState.winner,
                            isDraw = gameState.isDraw,
                            remainingPiecesX = uiState.remainingPiecesX,
                            remainingPiecesO = uiState.remainingPiecesO,
                            matchConfig = uiState.matchConfig,
                            isCpuThinking = uiState.isCpuThinking,
                        )
                    }

                    AnimatedVisibility(
                        visible = isOnlineMode && onlineState.isOpponentDisconnected,
                        enter = fadeIn(tween(200)) + expandVertically(tween(200)),
                        exit = fadeOut(tween(160)) + shrinkVertically(tween(160)),
                    ) {
                        OnlineDisconnectedBanner(reduceAnimations = uiState.reduceAnimations)
                    }
                }

                // Protagonist 3x3 board gently lowered into natural thumb reach
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val blitzReserved = if (showBlitzBar) BlitzBarHeight + StatusToBoardSpacing else 0.dp
                    val reservedVertical = FloatingStatusHeight + StatusToBoardSpacing + ErgonomicBoardTopBias + blitzReserved
                    val boardSize = minOf(
                        maxWidth,
                        (maxHeight - reservedVertical).coerceAtLeast(180.dp),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = ErgonomicBoardTopBias),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(StatusToBoardSpacing),
                    ) {
                        FloatingPhaseStatus(
                            gameState = gameState,
                            matchConfig = uiState.matchConfig,
                            isDailyChallengeMode = isDailyMode,
                            dailyStatus = uiState.dailyStatus,
                            onlineState = onlineState,
                            isCpuThinking = uiState.isCpuThinking,
                            activeRemainingPieces = if (gameState.currentPlayer == Player.X) {
                                uiState.remainingPiecesX
                            } else {
                                uiState.remainingPiecesO
                            },
                            isMovementSelectionActive = uiState.isMovementSelectionActive,
                            showOnboardingHints = uiState.showOnboardingHints,
                            showShiftLiveTip = showShiftLiveTip,
                            onDismissShiftTip = onDismissShiftTip,
                        )

                        if (showBlitzBar) {
                            BlitzTimerBar(
                                remainingMs = uiState.blitzRemainingMs,
                                totalMs = uiState.blitzTotalMs,
                                activePlayer = gameState.currentPlayer,
                                isActive = uiState.isBlitzTimerActive,
                                isGameOver = gameState.isGameOver,
                                reduceAnimations = uiState.reduceAnimations,
                                modifier = Modifier
                                    .widthIn(max = boardSize)
                                    .fillMaxWidth(),
                            )
                        }

                        val isCpuTurnOrThinking = !isOnlineMode && (
                            (
                                (isDailyMode || uiState.matchConfig.mode == GameMode.VS_CPU) &&
                                    gameState.currentPlayer == Player.O
                                ) || uiState.isCpuThinking
                            )
                        val isLocalDefeat = when {
                            isDailyMode -> uiState.dailyStatus == DailyChallengeStatus.FAILED
                            isOnlineMode -> gameState.winner != null && gameState.winner != onlineState.myPlayer
                            else -> uiState.matchConfig.mode == GameMode.VS_CPU && gameState.winner == Player.O
                        }

                        BoardGrid(
                            gameState = gameState,
                            pieces = uiState.pieces,
                            lastMove = uiState.lastMove,
                            lastLanding = uiState.lastLanding,
                            onCellTap = onCellTap,
                            onDragMove = onDragMove,
                            onDragPickup = onDragPickup,
                            onDragInvalidDrop = onDragInvalidDrop,
                            onDeselectCell = onDeselectCell,
                            notifyOccupiedPlacementTap = isOnlineMode &&
                                onlineState.onlineMode == OnlineGameMode.INFINITO,
                            isInputEnabled = uiState.isBoardInputEnabled,
                            showValidMoveHints = if (isOnlineMode) {
                                uiState.isMyOnlineTurn
                            } else {
                                !isCpuTurnOrThinking &&
                                    (!isDailyMode || uiState.dailyStatus == DailyChallengeStatus.IN_PROGRESS)
                            },
                            showVictoryParticles = when {
                                isDailyMode -> uiState.dailyStatus == DailyChallengeStatus.SOLVED
                                isOnlineMode -> true
                                else -> !isLocalDefeat
                            },
                            reduceAnimations = uiState.reduceAnimations,
                            highlightShiftTipPieces = showShiftLiveTip,
                            fadingCells = if (isOnlineMode) onlineState.fadingCells else emptySet(),
                            replayTrigger = replayTrigger,
                            choreographyCallbacks = BoardChoreographyCallbacks(
                                onCelebrationReady = { celebrationReadyCount++ },
                                onReplayStarted = { isReplayingWinMove = true },
                                onReplayPickup = onReplayPickupFeedback,
                                onReplayLand = onReplayLandFeedback,
                                onReplayVictory = { onReplayVictoryFeedback(isLocalDefeat) },
                                onReplayFinished = { isReplayingWinMove = false },
                            ),
                            modifier = Modifier.size(boardSize),
                        )
                    }
                }

                // Reserved fixed-height bottom zone
                when {
                    isDailyMode -> {
                        DailyBottomActionZone(
                            isVisible = uiState.dailyStatus == DailyChallengeStatus.FAILED,
                            onRetryDaily = onRetryDaily,
                            modifier = Modifier
                                .widthIn(max = 480.dp)
                                .fillMaxWidth(),
                        )
                    }

                    isOnlineMode -> {
                        OnlineBottomActionZone(
                            onlineState = onlineState,
                            isVisible = gameState.isGameOver || onlineState.roomStatus == OnlineRoomStatus.TERMINADA,
                            canReplayWinMove = canReplayWinningShiftMove,
                            isReplayingWinMove = isReplayingWinMove,
                            onRequestRematch = onRequestOnlineRematch,
                            onReplayWinMove = { startSlowMoReplay(false, false) },
                            modifier = Modifier
                                .widthIn(max = 480.dp)
                                .fillMaxWidth(),
                        )
                    }

                    else -> {
                        BottomActionZone(
                            winner = gameState.winner,
                            canReplayWinMove = canReplayWinningShiftMove,
                            isReplayingWinMove = isReplayingWinMove,
                            isVisible = gameState.isGameOver && uiState.seriesWinner == null,
                            onPlayAgain = onPlayAgain,
                            onReplayWinMove = { startSlowMoReplay(false, false) },
                            modifier = Modifier
                                .widthIn(max = 480.dp)
                                .fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // 1-tap skip during the brief cinematic pause before Series or Daily Solved overlays
        if (isWaitingForSeriesOverlay || isWaitingForDailyOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isWaitingForSeriesOverlay, isWaitingForDailyOverlay) {
                        detectTapGestures {
                            if (isWaitingForSeriesOverlay) {
                                returnToSeriesAfterReplay = false
                                showSeriesOverlay = true
                            } else if (isWaitingForDailyOverlay) {
                                returnToDailyOverlayAfterReplay = false
                                showDailySolvedOverlay = true
                            }
                        }
                    },
            )
        }

        // Delayed series finale overlay (waits 1200 ms after winning line so board is appreciated first)
        AnimatedVisibility(
            visible = !isDailyMode && uiState.seriesWinner != null && showSeriesOverlay,
            enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val winner = uiState.seriesWinner ?: Player.X
            SeriesResultOverlay(
                seriesWinner = winner,
                matchConfig = uiState.matchConfig,
                scoreX = uiState.scoreX,
                scoreO = uiState.scoreO,
                draws = uiState.draws,
                seriesRoundsPlayed = uiState.seriesRoundsPlayed,
                seriesTotalMoves = uiState.seriesTotalMoves,
                endedByTimeout = gameState.timedOutPlayer != null,
                canReplayLastMove = canReplayWinningShiftMove && !isReplayingWinMove,
                onRematch = onRematchSeries,
                onChangeDifficultyAndRematch = onChangeDifficultyAndRematch,
                onReplayLastMove = { startSlowMoReplay(true, false) },
                onGoHome = onNavigateHome,
            )
        }

        // Delayed Daily Challenge solved overlay
        AnimatedVisibility(
            visible = isDailyMode && uiState.dailyStatus == DailyChallengeStatus.SOLVED && showDailySolvedOverlay,
            enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.94f, animationSpec = tween(260)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val resolvedStreak = uiState.playerStats.dailyCurrentStreak.coerceAtLeast(1)
            DailyChallengeSolvedOverlay(
                puzzleNumber = dailyPuzzleNumber,
                attempts = uiState.dailyAttempts,
                dailyCurrentStreak = resolvedStreak,
                canReplayLastMove = uiState.lastMove != null && !isReplayingWinMove,
                onShareResult = {
                    if (!isPreview) {
                        shareDailyChallengeResult(
                            context = context,
                            puzzleNumber = dailyPuzzleNumber,
                            attempts = uiState.dailyAttempts,
                            dailyCurrentStreak = resolvedStreak,
                            finalBoard = gameState.board,
                        )
                    }
                },
                onReplayLastMove = { startSlowMoReplay(false, true) },
                onPracticeAgain = onRetryDaily,
                onGoHome = onNavigateHome,
            )
        }

        if (showSettingsSheet) {
            SettingsBottomSheet(
                isDailyChallengeMode = isDailyMode,
                isOnlineMode = isOnlineMode,
                isSoundEnabled = uiState.isSoundEnabled,
                isHapticsEnabled = uiState.isHapticsEnabled,
                reduceAnimations = uiState.reduceAnimations,
                onToggleSound = onToggleSound,
                onToggleHaptics = onToggleHaptics,
                onToggleReduceAnimations = onToggleReduceAnimations,
                onDismiss = { showSettingsSheet = false },
                onNavigateHome = {
                    showSettingsSheet = false
                    onNavigateHome()
                },
                onResetRound = {
                    showSettingsSheet = false
                    if (isDailyMode) {
                        onRetryDaily()
                    } else {
                        onPlayAgain()
                    }
                },
                onRequestResetScores = {
                    showSettingsSheet = false
                    if (uiState.scoreX > 0 || uiState.scoreO > 0 || uiState.draws > 0) {
                        showResetScoresDialog = true
                    } else {
                        onResetScores()
                    }
                },
            )
        }

        if (showResetScoresDialog) {
            ResetScoresConfirmDialog(
                onConfirm = {
                    showResetScoresDialog = false
                    onResetScores()
                },
                onDismiss = { showResetScoresDialog = false },
            )
        }
    }
}

@Composable
private fun TopBrandHeader(
    matchConfig: MatchConfig,
    isDailyChallengeMode: Boolean,
    dailyPuzzleNumber: Int,
    onlineState: OnlineUiState = OnlineUiState(),
    isSoundEnabled: Boolean,
    onNavigateHome: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleStyle = MaterialTheme.typography.headlineSmall.copy(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    )

    val modeTag = when {
        isDailyChallengeMode -> stringResource(R.string.daily_subtitle_goal)
        onlineState.isOnlineMode -> stringResource(R.string.game_mode_tag_online, onlineState.roomCode)
        else -> {
            val seriesHud = stringResource(matchConfig.series.hudLabelRes())
            when (matchConfig.mode) {
                GameMode.VS_CPU -> stringResource(
                    R.string.game_mode_tag_vs_cpu,
                    stringResource(matchConfig.cpuDifficulty.labelRes()),
                    seriesHud,
                )

                GameMode.LOCAL_TWO_PLAYERS -> stringResource(
                    R.string.game_mode_tag_local,
                    seriesHud,
                )
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TopActionButton(
                contentDesc = stringResource(R.string.action_back_to_home),
                onClick = onNavigateHome,
            ) {
                ArrowBackIcon(
                    tint = TextPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                if (isDailyChallengeMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.daily_title_prefix),
                            style = titleStyle,
                            color = TextPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "#$dailyPuzzleNumber",
                            style = titleStyle.copy(fontFeatureSettings = "tnum"),
                            color = PlayerXColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Shift",
                            style = titleStyle,
                            color = TextPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "X",
                            style = titleStyle,
                            color = PlayerXColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "O",
                            style = titleStyle,
                            color = PlayerOColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = modeTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.15.sp,
                        ),
                        color = TextHudBright,
                        maxLines = 1,
                        softWrap = false,
                    )
                    if (onlineState.isOnlineMode) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CellWellTop.copy(alpha = 0.92f))
                                .border(0.85.dp, SubtleOutline, CircleShape)
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = stringResource(onlineState.onlineMode.hudBadgeRes()),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = TextHudBright,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        val myOnlinePlayer = onlineState.myPlayer ?: Player.X
                        val myAccent = myOnlinePlayer.accentColor()
                        val myContainer = myOnlinePlayer.containerColor()
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(myContainer.copy(alpha = 0.92f))
                                .border(0.85.dp, myAccent.copy(alpha = 0.85f), CircleShape)
                                .padding(horizontal = 7.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.online_you_badge, myOnlinePlayer.name),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = myAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else if (!isDailyChallengeMode && matchConfig.variant == GameVariant.CLASSIC) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CellWellTop.copy(alpha = 0.92f))
                                .border(0.85.dp, SubtleOutline, CircleShape)
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.game_hud_classic_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = TextHudBright,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    if (!isDailyChallengeMode && matchConfig.isBlitzEnabled) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(BlitzBadgeContainer.copy(alpha = 0.92f))
                                .border(0.85.dp, BlitzBadgeAccent.copy(alpha = 0.80f), CircleShape)
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            BlitzBoltIcon(
                                tint = BlitzBadgeAccent,
                                modifier = Modifier.size(9.dp),
                            )
                            Text(
                                text = stringResource(R.string.game_hud_blitz_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = BlitzBadgeAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopActionButton(
                contentDesc = stringResource(
                    if (isSoundEnabled) R.string.a11y_mute_sound else R.string.a11y_unmute_sound,
                ),
                onClick = onToggleSound,
            ) {
                SoundIcon(
                    enabled = isSoundEnabled,
                    tint = if (isSoundEnabled) TextPrimary.copy(alpha = 0.90f) else TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }

            TopActionButton(
                contentDesc = stringResource(R.string.a11y_open_settings),
                onClick = onOpenSettings,
            ) {
                TuneSettingsIcon(
                    tint = TextPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun TopActionButton(
    contentDesc: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val buttonShape = RoundedCornerShape(13.dp)

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(buttonShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SurfaceElevatedTop.copy(alpha = 0.70f),
                        SurfaceElevatedBottom.copy(alpha = 0.78f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(CardTopRim, SubtleOutline.copy(alpha = 0.85f)),
                ),
                shape = buttonShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = contentDesc },
        ) {
            content()
        }
    }
}

@Composable
private fun ArrowBackIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.85.dp.toPx()
        val w = size.width
        val h = size.height

        drawLine(
            color = tint,
            start = Offset(w * 0.22f, h * 0.50f),
            end = Offset(w * 0.82f, h * 0.50f),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )

        val chevron = Path().apply {
            moveTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.46f, h * 0.76f)
        }
        drawPath(
            path = chevron,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun SoundIcon(
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.75.dp.toPx()
        val w = size.width
        val h = size.height

        val speakerPath = Path().apply {
            moveTo(w * 0.12f, h * 0.37f)
            lineTo(w * 0.31f, h * 0.37f)
            lineTo(w * 0.52f, h * 0.18f)
            lineTo(w * 0.52f, h * 0.82f)
            lineTo(w * 0.31f, h * 0.63f)
            lineTo(w * 0.12f, h * 0.63f)
            close()
        }
        drawPath(
            path = speakerPath,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        if (enabled) {
            drawArc(
                color = tint,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w * 0.44f, h * 0.30f),
                size = Size(w * 0.30f, h * 0.40f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            drawArc(
                color = tint.copy(alpha = 0.78f),
                startAngle = -48f,
                sweepAngle = 96f,
                useCenter = false,
                topLeft = Offset(w * 0.42f, h * 0.17f),
                size = Size(w * 0.48f, h * 0.66f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        } else {
            drawLine(
                color = tint,
                start = Offset(w * 0.68f, h * 0.38f),
                end = Offset(w * 0.90f, h * 0.62f),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.90f, h * 0.38f),
                end = Offset(w * 0.68f, h * 0.62f),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun TuneSettingsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.75.dp.toPx()
        val w = size.width
        val h = size.height
        val knobR = 2.1.dp.toPx()

        val rows = listOf(
            Pair(h * 0.24f, w * 0.68f),
            Pair(h * 0.50f, w * 0.34f),
            Pair(h * 0.76f, w * 0.62f),
        )

        rows.forEach { (y, knobX) ->
            drawLine(
                color = tint,
                start = Offset(w * 0.12f, y),
                end = Offset((knobX - knobR - 1.5.dp.toPx()).coerceAtLeast(w * 0.12f), y),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset((knobX + knobR + 1.5.dp.toPx()).coerceAtMost(w * 0.88f), y),
                end = Offset(w * 0.88f, y),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = tint,
                radius = knobR,
                center = Offset(knobX, y),
                style = Stroke(width = strokePx),
            )
        }
    }
}

@Composable
private fun DailyChallengeHudPill(
    movesRemaining: Int,
    maxMoves: Int,
    attempts: Int,
    status: DailyChallengeStatus,
    isCpuThinking: Boolean,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(20.dp)
    val rimColor by animateColorAsState(
        targetValue = when (status) {
            DailyChallengeStatus.SOLVED -> PlayerXColor.copy(alpha = 0.80f)
            DailyChallengeStatus.FAILED -> PlayerOColor.copy(alpha = 0.72f)
            DailyChallengeStatus.IN_PROGRESS -> if (isCpuThinking) {
                PlayerOColor.copy(alpha = 0.55f)
            } else {
                PlayerXColor.copy(alpha = 0.55f)
            }
        },
        animationSpec = tween(220),
        label = "dailyHudRim",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        SurfaceElevatedTop.copy(alpha = 0.86f),
                        SurfaceElevatedBottom.copy(alpha = 0.92f),
                    ),
                ),
            )
            .border(
                width = 1.15.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(rimColor, SubtleOutline.copy(alpha = 0.85f)),
                ),
                shape = pillShape,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(maxMoves) { index ->
                    val isLit = index < movesRemaining
                    val gemColor by animateColorAsState(
                        targetValue = when {
                            status == DailyChallengeStatus.SOLVED -> PlayerXColor
                            isLit -> PlayerXColor
                            else -> CellWellTop
                        },
                        animationSpec = tween(220),
                        label = "dailyGem_$index",
                    )
                    val gemBorder by animateColorAsState(
                        targetValue = when {
                            status == DailyChallengeStatus.SOLVED -> PlayerXColor
                            isLit -> PlayerXColor.copy(alpha = 0.95f)
                            status == DailyChallengeStatus.FAILED -> PlayerOColor.copy(alpha = 0.55f)
                            else -> SubtleOutline
                        },
                        animationSpec = tween(220),
                        label = "dailyGemBorder_$index",
                    )
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(gemColor)
                            .border(1.4.dp, gemBorder, CircleShape),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(R.string.daily_moves_remaining, movesRemaining),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = when (status) {
                        DailyChallengeStatus.SOLVED -> PlayerXColor
                        DailyChallengeStatus.FAILED -> PlayerOColor
                        DailyChallengeStatus.IN_PROGRESS -> Color.White
                    },
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = stringResource(
                        if (isCpuThinking) R.string.daily_hud_cpu_replying else R.string.daily_hud_you_play_x,
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (isCpuThinking) PlayerOColor else TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(CellWellTop.copy(alpha = 0.90f))
                .border(1.dp, SubtleOutline.copy(alpha = 0.85f), CircleShape)
                .padding(horizontal = 11.dp, vertical = 5.dp),
        ) {
            Text(
                text = stringResource(R.string.daily_attempt_badge, attempts),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = TextHudBright,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun BlitzTimerBar(
    remainingMs: Long,
    totalMs: Long,
    activePlayer: Player,
    isActive: Boolean,
    isGameOver: Boolean,
    reduceAnimations: Boolean,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val fraction = if (totalMs > 0L) {
        (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val isUrgent = !isGameOver && isActive && remainingMs in 1L..2_000L

    val barColor by animateColorAsState(
        targetValue = when {
            isUrgent -> BlitzUrgentColor
            isGameOver && remainingMs == 0L -> BlitzUrgentColor.copy(alpha = 0.72f)
            else -> activePlayer.accentColor()
        },
        animationSpec = tween(durationMillis = 180),
        label = "blitzBarColor",
    )

    val urgentPulseState = if (isUrgent && !reduceAnimations && !isPreview) {
        val transition = rememberInfiniteTransition(label = "blitzUrgentPulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "blitzUrgentAlpha",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val formattedSeconds = String.format(Locale.US, "%.1fs", remainingMs / 1000f)
    val a11ySeconds = stringResource(R.string.a11y_blitz_timer_seconds, formattedSeconds)

    Row(
        modifier = modifier
            .height(BlitzBarHeight)
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = a11ySeconds },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BlitzBoltIcon(
            tint = if (isActive || isUrgent) barColor else TextSecondary,
            modifier = Modifier
                .size(13.dp)
                .graphicsLayer {
                    val scale = 1f + 0.14f * urgentPulseState.value
                    scaleX = scale
                    scaleY = scale
                },
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(6.dp),
        ) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = CellWellTop.copy(alpha = 0.92f),
                cornerRadius = radius,
            )
            val fillWidth = (size.width * fraction).coerceIn(0f, size.width)
            if (fillWidth > 0.5f) {
                val pulseBoost = if (isUrgent) 0.15f * urgentPulseState.value else 0f
                drawRoundRect(
                    color = barColor.copy(alpha = (0.85f + pulseBoost).coerceIn(0f, 1f)),
                    size = Size(fillWidth, size.height),
                    cornerRadius = radius,
                )
            }
        }

        Text(
            text = formattedSeconds,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = if (isUrgent) BlitzUrgentColor else TextHudBright,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.graphicsLayer {
                alpha = if (isActive || isGameOver) 1f else 0.70f
            },
        )
    }
}

@Composable
private fun BlitzBoltIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val boltPath = Path().apply {
            moveTo(w * 0.58f, h * 0.05f)
            lineTo(w * 0.18f, h * 0.56f)
            lineTo(w * 0.48f, h * 0.56f)
            lineTo(w * 0.40f, h * 0.95f)
            lineTo(w * 0.82f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.44f)
            close()
        }
        drawPath(path = boltPath, color = tint)
    }
}

private data class PhaseStatusUiKey(
    val winner: Player?,
    val timedOutPlayer: Player?,
    val drawReason: DrawReason?,
    val currentPlayer: Player,
    val phase: GamePhase,
    val variant: GameVariant,
    val currentPositionRepetitions: Int,
    val isVsCpu: Boolean,
    val isDailyChallengeMode: Boolean,
    val dailyStatus: DailyChallengeStatus,
    val isOnlineMode: Boolean,
    val onlineMode: OnlineGameMode,
    val myOnlinePlayer: Player?,
    val hasActiveInfiniteFadingForTurn: Boolean,
    val isCpuThinking: Boolean,
    val activeRemainingPieces: Int,
    val isSelectionActive: Boolean,
    val showOnboardingHints: Boolean,
    val showShiftLiveTip: Boolean,
)

@Composable
private fun FloatingPhaseStatus(
    gameState: GameState,
    matchConfig: MatchConfig,
    isDailyChallengeMode: Boolean,
    dailyStatus: DailyChallengeStatus,
    onlineState: OnlineUiState = OnlineUiState(),
    isCpuThinking: Boolean,
    activeRemainingPieces: Int,
    isMovementSelectionActive: Boolean,
    showOnboardingHints: Boolean,
    showShiftLiveTip: Boolean,
    onDismissShiftTip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent by animateColorAsState(
        targetValue = when {
            isDailyChallengeMode && dailyStatus == DailyChallengeStatus.FAILED -> PlayerOColor
            isDailyChallengeMode && dailyStatus == DailyChallengeStatus.SOLVED -> PlayerXColor
            else -> (gameState.winner ?: gameState.currentPlayer).accentColor()
        },
        animationSpec = tween(durationMillis = 240),
        label = "floatingPhaseAccent",
    )

    val statusKey = PhaseStatusUiKey(
        winner = gameState.winner,
        timedOutPlayer = gameState.timedOutPlayer,
        drawReason = gameState.drawReason,
        currentPlayer = gameState.currentPlayer,
        phase = gameState.phase,
        variant = gameState.variant,
        currentPositionRepetitions = gameState.currentPositionRepetitions,
        isVsCpu = matchConfig.mode == GameMode.VS_CPU,
        isDailyChallengeMode = isDailyChallengeMode,
        dailyStatus = dailyStatus,
        isOnlineMode = onlineState.isOnlineMode,
        onlineMode = onlineState.onlineMode,
        myOnlinePlayer = onlineState.myPlayer,
        hasActiveInfiniteFadingForTurn = onlineState.onlineMode == OnlineGameMode.INFINITO && (
            (gameState.currentPlayer == Player.X && onlineState.fadingCellX != null) ||
                (gameState.currentPlayer == Player.O && onlineState.fadingCellO != null)
            ),
        isCpuThinking = isCpuThinking,
        activeRemainingPieces = activeRemainingPieces,
        isSelectionActive = isMovementSelectionActive,
        showOnboardingHints = showOnboardingHints,
        showShiftLiveTip = showShiftLiveTip,
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FloatingStatusHeight),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = statusKey,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220))) togetherWith
                    fadeOut(tween(150))
            },
            label = "floatingPhaseStatusTransition",
        ) { state ->
            when {
                state.isDailyChallengeMode && state.dailyStatus == DailyChallengeStatus.SOLVED -> {
                    val pillShape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(PlayerXContainer.copy(alpha = 0.88f))
                            .border(1.25.dp, PlayerXColor.copy(alpha = 0.85f), pillShape)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        PieceView(
                            player = Player.X,
                            modifier = Modifier.size(19.dp),
                            isHighlighted = true,
                            strokeWidthFraction = 0.24f,
                            showDepth = false,
                        )
                        Text(
                            text = stringResource(R.string.daily_status_solved),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = PlayerXColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.isDailyChallengeMode && state.dailyStatus == DailyChallengeStatus.FAILED -> {
                    val pillShape = RoundedCornerShape(50)
                    val failedText = stringResource(
                        if (state.winner == Player.O) {
                            R.string.daily_status_cpu_won
                        } else {
                            R.string.daily_status_out_of_moves
                        },
                    )
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(PlayerOContainer.copy(alpha = 0.86f))
                            .border(1.15.dp, PlayerOColor.copy(alpha = 0.78f), pillShape)
                            .padding(horizontal = 15.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(PlayerOColor),
                        )
                        Text(
                            text = failedText,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = PlayerOColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.isDailyChallengeMode -> {
                    val dailyText = stringResource(
                        when {
                            state.isCpuThinking || state.currentPlayer == Player.O -> R.string.game_status_cpu_turn
                            state.isSelectionActive -> R.string.game_status_pick_empty_compact
                            else -> R.string.daily_status_prompt
                        },
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CellWellTop.copy(alpha = 0.68f))
                            .border(0.9.dp, SubtleOutline.copy(alpha = 0.80f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = dailyText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.15.sp,
                            ),
                            color = TextHudBright,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.winner != null && state.timedOutPlayer != null -> {
                    val winAccent = state.winner.accentColor()
                    val pillShape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(BlitzBadgeContainer.copy(alpha = 0.90f))
                            .border(1.25.dp, BlitzUrgentColor.copy(alpha = 0.85f), pillShape)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BlitzBoltIcon(
                            tint = BlitzUrgentColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.game_status_timeout),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = winAccent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.winner != null -> {
                    val winAccent = state.winner.accentColor()
                    val pillShape = RoundedCornerShape(50)
                    val winnerText = when {
                        state.isOnlineMode && state.winner == state.myOnlinePlayer ->
                            stringResource(R.string.online_status_you_won)

                        state.isOnlineMode ->
                            stringResource(R.string.online_status_opponent_won, state.winner.name)

                        state.isVsCpu && state.winner == Player.O ->
                            stringResource(R.string.game_status_cpu_wins_round)

                        else -> stringResource(R.string.game_status_player_wins_round, state.winner.name)
                    }
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(state.winner.containerColor().copy(alpha = 0.88f))
                            .border(1.25.dp, winAccent.copy(alpha = 0.82f), pillShape)
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        PieceView(
                            player = state.winner,
                            modifier = Modifier.size(19.dp),
                            isHighlighted = true,
                            strokeWidthFraction = 0.24f,
                            showDepth = false,
                        )
                        Text(
                            text = winnerText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = winAccent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.drawReason != null -> {
                    val pillShape = RoundedCornerShape(50)
                    val drawText = stringResource(
                        when (state.drawReason) {
                            DrawReason.THREEFOLD_REPETITION -> R.string.game_status_draw_threefold
                            DrawReason.MOVE_LIMIT -> R.string.game_status_draw_move_limit_explicit
                            DrawReason.BOARD_FULL -> R.string.game_status_draw_board_full
                        },
                    )
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(CellWellTop.copy(alpha = 0.88f))
                            .border(1.15.dp, DrawActionAccent.copy(alpha = 0.72f), pillShape)
                            .padding(horizontal = 15.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(DrawActionAccent),
                        )
                        Text(
                            text = drawText,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.isOnlineMode -> {
                    val isMyTurn = state.myOnlinePlayer == state.currentPlayer
                    val turnAccent = state.currentPlayer.accentColor()
                    if (isMyTurn) {
                        val myTurnText = when {
                            state.variant == GameVariant.SHIFT &&
                                state.phase == GamePhase.MOVEMENT &&
                                state.isSelectionActive ->
                                stringResource(R.string.online_turn_yours_pick_empty, state.currentPlayer.name)

                            state.variant == GameVariant.SHIFT &&
                                state.phase == GamePhase.MOVEMENT ->
                                stringResource(R.string.online_turn_yours_slide, state.currentPlayer.name)

                            state.onlineMode == OnlineGameMode.INFINITO &&
                                state.hasActiveInfiniteFadingForTurn ->
                                stringResource(R.string.online_turn_yours_infinite_tap_empty, state.currentPlayer.name)

                            else -> stringResource(R.string.online_turn_yours_place, state.currentPlayer.name)
                        }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(state.currentPlayer.containerColor().copy(alpha = 0.88f))
                                .border(1.15.dp, turnAccent.copy(alpha = 0.85f), CircleShape)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PieceView(
                                player = state.currentPlayer,
                                modifier = Modifier.size(16.dp),
                                isHighlighted = true,
                                strokeWidthFraction = 0.24f,
                                showDepth = false,
                            )
                            Text(
                                text = myTurnText,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CellWellTop.copy(alpha = 0.72f))
                                .border(0.9.dp, SubtleOutline.copy(alpha = 0.85f), CircleShape)
                                .padding(horizontal = 13.dp, vertical = 5.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .clip(CircleShape)
                                    .background(turnAccent),
                            )
                            Text(
                                text = stringResource(R.string.online_turn_opponent, state.currentPlayer.name),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = TextHudBright,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                state.variant == GameVariant.CLASSIC -> {
                    val classicText = when {
                        state.isVsCpu && (state.isCpuThinking || state.currentPlayer == Player.O) ->
                            stringResource(R.string.game_status_cpu_turn)

                        state.isVsCpu -> stringResource(R.string.game_status_your_turn_x)
                        else -> stringResource(R.string.game_status_player_turn, state.currentPlayer.name)
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CellWellTop.copy(alpha = 0.68f))
                            .border(0.9.dp, SubtleOutline.copy(alpha = 0.80f), CircleShape)
                            .padding(horizontal = 13.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = classicText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.15.sp,
                            ),
                            color = TextHudBright,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.showShiftLiveTip -> {
                    val tipShape = RoundedCornerShape(18.dp)
                    val tipAccent = state.currentPlayer.accentColor()
                    Row(
                        modifier = Modifier
                            .clip(tipShape)
                            .background(state.currentPlayer.containerColor().copy(alpha = 0.86f))
                            .border(1.1.dp, tipAccent.copy(alpha = 0.78f), tipShape)
                            .clickable(role = Role.Button, onClick = onDismissShiftTip)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(tipAccent),
                        )
                        Text(
                            text = stringResource(R.string.game_shift_live_tip),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }

                state.phase == GamePhase.MOVEMENT && state.currentPositionRepetitions == 2 -> {
                    val pillShape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(PlayerOContainer.copy(alpha = 0.80f))
                            .border(1.0.dp, PlayerOColor.copy(alpha = 0.74f), pillShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(PlayerOColor),
                        )
                        Text(
                            text = stringResource(R.string.game_status_repetition_warning),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = PlayerOColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.showOnboardingHints -> {
                    val statusText = stringResource(
                        when {
                            state.isVsCpu && state.isCpuThinking -> R.string.game_status_cpu_turn
                            state.phase == GamePhase.PLACEMENT -> when (state.activeRemainingPieces) {
                                3 -> R.string.game_status_place_3
                                2 -> R.string.game_status_place_2
                                else -> R.string.game_status_place_1
                            }

                            state.isSelectionActive -> R.string.game_status_pick_empty_onboarding
                            else -> R.string.game_status_tap_or_drag_onboarding
                        },
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = TextPrimary.copy(alpha = 0.92f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                else -> {
                    // Minimal discreet phase pill from round 2+ so current phase is always clear without clutter
                    val compactStatusText = stringResource(
                        when {
                            state.isVsCpu && state.isCpuThinking -> R.string.game_status_cpu_turn
                            state.phase == GamePhase.PLACEMENT -> when (state.activeRemainingPieces) {
                                3 -> R.string.game_status_place_3
                                2 -> R.string.game_status_place_2
                                else -> R.string.game_status_place_1
                            }

                            state.isSelectionActive -> R.string.game_status_pick_empty_compact
                            else -> R.string.game_status_slide_compact
                        },
                    )

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(CellWellTop.copy(alpha = 0.68f))
                            .border(0.9.dp, SubtleOutline.copy(alpha = 0.80f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Text(
                            text = compactStatusText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.15.sp,
                            ),
                            color = TextHudBright,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

private val DrawActionAccent = Color(0xFFA8B9D6)

@Composable
private fun DailyBottomActionZone(
    isVisible: Boolean,
    onRetryDaily: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.height(BottomZoneHeight),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.92f, animationSpec = tween(220)),
            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.92f, animationSpec = tween(160)),
        ) {
            ShiftActionButton(
                text = stringResource(R.string.daily_action_retry),
                accentColor = PlayerOColor,
                compact = true,
                onClick = onRetryDaily,
                icon = { tint ->
                    ShiftReplayIcon(
                        tint = tint,
                        modifier = Modifier.size(17.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun DailyChallengeSolvedOverlay(
    puzzleNumber: Int,
    attempts: Int,
    dailyCurrentStreak: Int,
    canReplayLastMove: Boolean,
    onShareResult: () -> Unit,
    onReplayLastMove: () -> Unit,
    onPracticeAgain: () -> Unit,
    onGoHome: () -> Unit,
) {
    val cardShape = RoundedCornerShape(28.dp)
    val statsPillShape = RoundedCornerShape(18.dp)
    val attemptsText = if (attempts == 1) {
        stringResource(R.string.daily_attempts_one)
    } else {
        stringResource(R.string.daily_attempts_other, attempts)
    }
    val streakText = if (dailyCurrentStreak == 1) {
        stringResource(R.string.daily_streak_days_one)
    } else {
        stringResource(R.string.daily_streak_days_other, dailyCurrentStreak)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBD080A10))
            .clickable(enabled = false, onClick = {})
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 24.dp,
                    shape = cardShape,
                    ambientColor = PlayerXColor,
                    spotColor = PlayerXColor,
                )
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SurfaceElevatedTop, SurfaceElevatedBottom),
                    ),
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(PlayerXColor.copy(alpha = 0.85f), SubtleOutline),
                    ),
                    shape = cardShape,
                )
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(PlayerXContainer)
                    .border(
                        width = 1.4.dp,
                        color = PlayerXColor.copy(alpha = 0.85f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PieceView(
                    player = Player.X,
                    modifier = Modifier.size(32.dp),
                    isHighlighted = true,
                    strokeWidthFraction = 0.21f,
                    showDepth = true,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.daily_solved_title, puzzleNumber),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.daily_solved_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(statsPillShape)
                    .background(CellWellTop.copy(alpha = 0.90f))
                    .border(1.dp, SubtleOutline.copy(alpha = 0.85f), statsPillShape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = attemptsText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = stringResource(R.string.daily_attempts_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(width = 1.dp, height = 28.dp)
                        .background(SubtleOutline.copy(alpha = 0.75f)),
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = streakText,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = PlayerOColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = stringResource(R.string.daily_streak_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            ShiftActionButton(
                text = stringResource(R.string.daily_action_share),
                accentColor = PlayerXColor,
                compact = false,
                onClick = onShareResult,
                icon = { tint ->
                    ShiftShareIcon(
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onPracticeAgain,
                modifier = Modifier
                    .widthIn(min = 196.dp, max = 232.dp)
                    .height(42.dp),
                shape = CircleShape,
                border = BorderStroke(
                    width = 1.1.dp,
                    color = PlayerXColor.copy(alpha = 0.55f),
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CellWellTop.copy(alpha = 0.72f),
                    contentColor = Color.White,
                ),
            ) {
                Text(
                    text = stringResource(R.string.daily_action_practice_again),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canReplayLastMove) {
                    TextButton(
                        onClick = onReplayLastMove,
                        modifier = Modifier.height(38.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ShiftPlayIcon(
                                tint = PlayerXColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.game_action_watch_last_move),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = TextHudBright,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onGoHome,
                    modifier = Modifier.height(38.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_home),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShiftShareIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.75.dp.toPx()
        val nodeR = w * 0.135f

        val leftNode = Offset(w * 0.24f, h * 0.50f)
        val topRightNode = Offset(w * 0.76f, h * 0.22f)
        val bottomRightNode = Offset(w * 0.76f, h * 0.78f)

        drawLine(
            color = tint,
            start = leftNode,
            end = topRightNode,
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = leftNode,
            end = bottomRightNode,
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        drawCircle(color = tint, radius = nodeR, center = leftNode)
        drawCircle(color = tint, radius = nodeR, center = topRightNode)
        drawCircle(color = tint, radius = nodeR, center = bottomRightNode)
    }
}

private fun shareDailyChallengeResult(
    context: Context,
    puzzleNumber: Int,
    attempts: Int,
    dailyCurrentStreak: Int,
    finalBoard: List<Player?>,
) {
    val header = context.getString(R.string.daily_share_header, puzzleNumber)
    val statsLine = if (attempts == 1) {
        context.getString(R.string.daily_share_stats_one, dailyCurrentStreak)
    } else {
        context.getString(R.string.daily_share_stats_other, attempts, dailyCurrentStreak)
    }
    val emojiGrid = buildString {
        for (row in 0 until 3) {
            for (col in 0 until 3) {
                val cell = finalBoard.getOrNull(row * 3 + col)
                append(
                    when (cell) {
                        Player.X -> "\uD83D\uDFE9" // 🟩
                        Player.O -> "\uD83D\uDFE8" // 🟨
                        null -> "\u2B1B" // ⬛
                    },
                )
            }
            if (row < 2) append('\n')
        }
    }
    val payload = "$header\n$statsLine\n\n$emojiGrid"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, payload)
    }
    val chooser = Intent.createChooser(
        sendIntent,
        context.getString(R.string.daily_share_chooser_title),
    )
    runCatching { context.startActivity(chooser) }
}

@Composable
private fun OnlineDisconnectedBanner(
    reduceAnimations: Boolean,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val pulseAlpha = if (!reduceAnimations && !isPreview) {
        val transition = rememberInfiniteTransition(label = "rivalDisconnectedPulse")
        val animated by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rivalDisconnectedAlpha",
        )
        animated
    } else {
        0.9f
    }

    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DisconnectedWarnContainer.copy(alpha = 0.88f))
            .border(1.dp, DisconnectedWarnColor.copy(alpha = 0.72f), shape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .graphicsLayer { alpha = pulseAlpha }
                .clip(CircleShape)
                .background(DisconnectedWarnColor),
        )
        Text(
            text = stringResource(R.string.online_rival_disconnected_banner),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = DisconnectedWarnColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun OnlineBottomActionZone(
    onlineState: OnlineUiState,
    isVisible: Boolean,
    canReplayWinMove: Boolean,
    isReplayingWinMove: Boolean,
    onRequestRematch: () -> Unit,
    onReplayWinMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val myPlayer = onlineState.myPlayer ?: Player.X
    val rivalPlayer = myPlayer.opponent()
    val myWanted = onlineState.myWantsRematch
    val rivalWanted = onlineState.opponentWantsRematch

    val buttonAccent = when {
        !myWanted && rivalWanted -> rivalPlayer.accentColor()
        else -> myPlayer.accentColor()
    }
    val buttonText = when {
        myWanted -> stringResource(R.string.online_rematch_waiting)
        rivalWanted -> stringResource(R.string.online_rematch_accept)
        else -> stringResource(R.string.online_rematch_request)
    }
    val buttonEnabled = !myWanted && !onlineState.isRequestingRematch

    Box(
        modifier = modifier.height(OnlineBottomZoneHeight),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.92f, animationSpec = tween(240)),
            exit = fadeOut(tween(170)) + scaleOut(targetScale = 0.92f, animationSpec = tween(170)),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AnimatedVisibility(
                    visible = !myWanted && rivalWanted,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(rivalPlayer.containerColor().copy(alpha = 0.90f))
                            .border(1.dp, rivalPlayer.accentColor().copy(alpha = 0.80f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 3.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(rivalPlayer.accentColor()),
                        )
                        Text(
                            text = stringResource(R.string.online_rematch_rival_requested_pill),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ShiftActionButton(
                        text = buttonText,
                        accentColor = buttonAccent,
                        compact = true,
                        minWidth = if (canReplayWinMove) 164.dp else 204.dp,
                        maxWidth = if (canReplayWinMove) 224.dp else 256.dp,
                        horizontalPadding = if (canReplayWinMove) 18.dp else 24.dp,
                        enabled = buttonEnabled,
                        onClick = onRequestRematch,
                        icon = { tint ->
                            ShiftReplayIcon(
                                tint = tint,
                                modifier = Modifier.size(17.dp),
                            )
                        },
                    )

                    if (canReplayWinMove) {
                        ShiftSecondaryCapsuleButton(
                            text = stringResource(R.string.game_action_replay),
                            accentColor = buttonAccent,
                            enabled = !isReplayingWinMove,
                            onClick = onReplayWinMove,
                            icon = { tint ->
                                ShiftPlayIcon(
                                    tint = tint,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomActionZone(
    winner: Player?,
    canReplayWinMove: Boolean,
    isReplayingWinMove: Boolean,
    isVisible: Boolean,
    onPlayAgain: () -> Unit,
    onReplayWinMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastAccentColor by remember { mutableStateOf(PlayerXColor) }

    if (isVisible) {
        lastAccentColor = winner?.accentColor() ?: DrawActionAccent
    }

    Box(
        modifier = modifier.height(BottomZoneHeight),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.92f, animationSpec = tween(240)),
            exit = fadeOut(tween(170)) + scaleOut(targetScale = 0.92f, animationSpec = tween(170)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ShiftActionButton(
                    text = stringResource(R.string.game_action_next_round),
                    accentColor = lastAccentColor,
                    compact = true,
                    minWidth = if (canReplayWinMove) 152.dp else 196.dp,
                    maxWidth = if (canReplayWinMove) 196.dp else 232.dp,
                    horizontalPadding = if (canReplayWinMove) 20.dp else 28.dp,
                    onClick = onPlayAgain,
                    icon = { tint ->
                        ShiftReplayIcon(
                            tint = tint,
                            modifier = Modifier.size(17.dp),
                        )
                    },
                )

                if (canReplayWinMove) {
                    ShiftSecondaryCapsuleButton(
                        text = stringResource(R.string.game_action_replay),
                        accentColor = lastAccentColor,
                        enabled = !isReplayingWinMove,
                        onClick = onReplayWinMove,
                        icon = { tint ->
                            ShiftPlayIcon(
                                tint = tint,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SeriesResultOverlay(
    seriesWinner: Player,
    matchConfig: MatchConfig,
    scoreX: Int,
    scoreO: Int,
    draws: Int,
    seriesRoundsPlayed: Int,
    seriesTotalMoves: Int,
    endedByTimeout: Boolean,
    canReplayLastMove: Boolean,
    onRematch: () -> Unit,
    onChangeDifficultyAndRematch: (CpuDifficulty) -> Unit,
    onReplayLastMove: () -> Unit,
    onGoHome: () -> Unit,
) {
    val isCpuSeriesDefeat = matchConfig.mode == GameMode.VS_CPU && seriesWinner == Player.O
    val soberDefeatAccent = Color(0xFFB59B6C)
    val visualAccent = if (isCpuSeriesDefeat) soberDefeatAccent else seriesWinner.accentColor()
    val borderTopAccent = if (isCpuSeriesDefeat) Color(0xFF7B8CA6) else visualAccent.copy(alpha = 0.85f)
    val cardShape = RoundedCornerShape(28.dp)
    val scorePillShape = RoundedCornerShape(18.dp)

    val title = when {
        matchConfig.mode == GameMode.VS_CPU && seriesWinner == Player.X ->
            stringResource(R.string.series_title_you_won)

        isCpuSeriesDefeat -> stringResource(R.string.series_title_cpu_won)
        else -> stringResource(R.string.series_title_player_won, seriesWinner.name)
    }

    val seriesLabel = stringResource(matchConfig.series.labelRes())
    val baseSubtitle = when (matchConfig.mode) {
        GameMode.VS_CPU -> stringResource(
            R.string.series_subtitle_vs_cpu,
            seriesLabel,
            stringResource(matchConfig.cpuDifficulty.labelRes()),
        )

        GameMode.LOCAL_TWO_PLAYERS -> stringResource(R.string.series_subtitle_local, seriesLabel)
    }
    val subtitle = if (endedByTimeout) {
        baseSubtitle + stringResource(R.string.series_subtitle_timeout_suffix)
    } else {
        baseSubtitle
    }

    val suggestedDifficulty: Pair<String, CpuDifficulty>? = if (matchConfig.mode == GameMode.VS_CPU) {
        if (seriesWinner == Player.X) {
            matchConfig.cpuDifficulty.nextHarder()?.let { next ->
                stringResource(
                    R.string.series_suggest_harder,
                    stringResource(next.labelRes()),
                ) to next
            }
        } else {
            matchConfig.cpuDifficulty.nextEasier()?.let { prev ->
                stringResource(
                    R.string.series_suggest_easier,
                    stringResource(prev.labelRes()),
                ) to prev
            }
        }
    } else {
        null
    }

    val roundsCount = seriesRoundsPlayed.coerceAtLeast(scoreX + scoreO + draws)
    val roundsPart = if (roundsCount == 1) {
        stringResource(R.string.series_stat_rounds_one)
    } else {
        stringResource(R.string.series_stat_rounds_other, roundsCount)
    }
    val movesPart = if (seriesTotalMoves > 0) {
        stringResource(R.string.series_stat_moves_suffix, seriesTotalMoves)
    } else {
        ""
    }
    val drawsPart = when {
        draws == 1 -> stringResource(R.string.series_stat_draws_one_suffix)
        draws > 1 -> stringResource(R.string.series_stat_draws_other_suffix, draws)
        else -> ""
    }
    val statsSummaryLine = roundsPart + movesPart + drawsPart

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBD080A10))
            .clickable(enabled = false, onClick = {})
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = if (isCpuSeriesDefeat) 16.dp else 24.dp,
                    shape = cardShape,
                    ambientColor = if (isCpuSeriesDefeat) Color.Black else visualAccent,
                    spotColor = if (isCpuSeriesDefeat) Color.Black else visualAccent,
                )
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SurfaceElevatedTop, SurfaceElevatedBottom),
                    ),
                )
                .border(
                    width = 1.4.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(borderTopAccent, SubtleOutline),
                    ),
                    shape = cardShape,
                )
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Winner emblem badge (vibrant on victory, calm/sober on CPU defeat)
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCpuSeriesDefeat) CellWellTop else seriesWinner.containerColor(),
                    )
                    .border(
                        width = 1.4.dp,
                        color = if (isCpuSeriesDefeat) borderTopAccent else visualAccent.copy(alpha = 0.85f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PieceView(
                    player = seriesWinner,
                    modifier = Modifier.size(32.dp),
                    isHighlighted = !isCpuSeriesDefeat,
                    strokeWidthFraction = 0.21f,
                    showDepth = true,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = if (isCpuSeriesDefeat) TextHudBright else Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Final series score + mini stats summary
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(scorePillShape)
                    .background(CellWellTop.copy(alpha = 0.90f))
                    .border(1.dp, SubtleOutline.copy(alpha = 0.85f), scorePillShape)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PieceView(
                            player = Player.X,
                            modifier = Modifier.size(18.dp),
                            strokeWidthFraction = 0.23f,
                            showDepth = false,
                        )
                        Text(
                            text = scoreX.toString(),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (seriesWinner == Player.X) Color.White else TextScoreInactive,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Text(
                        text = "–",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextMuted,
                        maxLines = 1,
                        softWrap = false,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = scoreO.toString(),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (seriesWinner == Player.O) Color.White else TextScoreInactive,
                            maxLines = 1,
                            softWrap = false,
                        )
                        PieceView(
                            player = Player.O,
                            modifier = Modifier.size(18.dp),
                            strokeWidthFraction = 0.23f,
                            showDepth = false,
                        )
                    }
                }

                Text(
                    text = statsSummaryLine,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                    ),
                    color = TextHudBright,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            ShiftActionButton(
                text = stringResource(R.string.game_action_rematch),
                accentColor = visualAccent,
                compact = false,
                onClick = onRematch,
                icon = { tint ->
                    ShiftReplayIcon(
                        tint = tint,
                        modifier = Modifier.size(19.dp),
                    )
                },
            )

            if (suggestedDifficulty != null) {
                val (diffLabel, nextDifficulty) = suggestedDifficulty
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { onChangeDifficultyAndRematch(nextDifficulty) },
                    modifier = Modifier
                        .widthIn(min = 196.dp, max = 232.dp)
                        .height(42.dp),
                    shape = CircleShape,
                    border = BorderStroke(
                        width = 1.1.dp,
                        color = if (isCpuSeriesDefeat) {
                            PlayerXColor.copy(alpha = 0.55f)
                        } else {
                            PlayerOColor.copy(alpha = 0.65f)
                        },
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CellWellTop.copy(alpha = 0.72f),
                        contentColor = Color.White,
                    ),
                ) {
                    Text(
                        text = diffLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (canReplayLastMove) {
                    TextButton(
                        onClick = onReplayLastMove,
                        modifier = Modifier.height(38.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ShiftPlayIcon(
                                tint = visualAccent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.game_action_watch_last_move),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = TextHudBright,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onGoHome,
                    modifier = Modifier.height(38.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_home),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBottomSheet(
    isDailyChallengeMode: Boolean,
    isOnlineMode: Boolean = false,
    isSoundEnabled: Boolean,
    isHapticsEnabled: Boolean,
    reduceAnimations: Boolean,
    onToggleSound: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleReduceAnimations: () -> Unit,
    onDismiss: () -> Unit,
    onNavigateHome: () -> Unit,
    onResetRound: () -> Unit,
    onRequestResetScores: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val togglesCardShape = RoundedCornerShape(18.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceElevated,
        contentColor = TextPrimary,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
            )

            // Independent sensory & comfort toggles
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(togglesCardShape)
                    .background(CellWellTop.copy(alpha = 0.78f))
                    .border(1.dp, SubtleOutline.copy(alpha = 0.78f), togglesCardShape)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_toggle_sound),
                    subtitle = null,
                    checked = isSoundEnabled,
                    onCheckedChange = { onToggleSound() },
                )
                HorizontalDivider(color = SubtleOutline.copy(alpha = 0.55f))
                SettingsToggleRow(
                    title = stringResource(R.string.settings_toggle_haptics),
                    subtitle = null,
                    checked = isHapticsEnabled,
                    onCheckedChange = { onToggleHaptics() },
                )
                HorizontalDivider(color = SubtleOutline.copy(alpha = 0.55f))
                SettingsToggleRow(
                    title = stringResource(R.string.settings_toggle_reduce_animations),
                    subtitle = stringResource(R.string.settings_toggle_reduce_animations_subtitle),
                    checked = reduceAnimations,
                    onCheckedChange = { onToggleReduceAnimations() },
                )
            }

            SheetActionRow(
                title = stringResource(
                    when {
                        isOnlineMode -> R.string.settings_online_leave_title
                        isDailyChallengeMode -> R.string.settings_daily_go_home_title
                        else -> R.string.settings_go_home_title
                    },
                ),
                subtitle = stringResource(
                    when {
                        isOnlineMode -> R.string.settings_online_leave_subtitle
                        isDailyChallengeMode -> R.string.settings_daily_go_home_subtitle
                        else -> R.string.settings_go_home_subtitle
                    },
                ),
                onClick = onNavigateHome,
            )

            if (!isOnlineMode) {
                SheetActionRow(
                    title = stringResource(
                        if (isDailyChallengeMode) {
                            R.string.settings_daily_retry_title
                        } else {
                            R.string.settings_reset_round_title
                        },
                    ),
                    subtitle = stringResource(
                        if (isDailyChallengeMode) {
                            R.string.settings_daily_retry_subtitle
                        } else {
                            R.string.settings_reset_round_subtitle
                        },
                    ),
                    onClick = onResetRound,
                )
            }

            if (!isDailyChallengeMode && !isOnlineMode) {
                SheetActionRow(
                    title = stringResource(R.string.settings_reset_scores_title),
                    subtitle = stringResource(R.string.settings_reset_scores_subtitle),
                    onClick = onRequestResetScores,
                )
            }

            HorizontalDivider(
                color = SubtleOutline.copy(alpha = 0.7f),
                modifier = Modifier.padding(vertical = 2.dp),
            )

            HowToPlayCard()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = TextSecondary,
                )
            }
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PlayerXColor.copy(alpha = 0.80f),
                checkedBorderColor = PlayerXColor,
                uncheckedThumbColor = TextHudBright,
                uncheckedTrackColor = SurfaceElevatedBottom,
                uncheckedBorderColor = SubtleOutline,
            ),
        )
    }
}

@Composable
private fun SheetActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val rowShape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(CellWellTop.copy(alpha = 0.75f))
            .border(1.dp, SubtleOutline.copy(alpha = 0.75f), rowShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
    }
}

@Composable
private fun HowToPlayCard() {
    val cardShape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(CellWellTop.copy(alpha = 0.65f))
            .border(1.dp, SubtleOutline.copy(alpha = 0.65f), cardShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.howto_card_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary,
            maxLines = 1,
            softWrap = false,
        )

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(top = 5.dp),
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(PlayerXColor),
                    )
                }
            }
            Text(
                text = stringResource(R.string.howto_card_phase1),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }

        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "⇄",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = PlayerOColor,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = stringResource(R.string.howto_card_phase2),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun ResetScoresConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = stringResource(R.string.dialog_reset_scores_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.dialog_reset_scores_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.action_reset),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = PlayerXColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    )
}

@Preview(
    name = "1. Colocación (Ronda 1 · Contra CPU)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenPlacementPreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, null, null,
            null, Player.O, null,
            null, null, null,
        ),
        currentPlayer = Player.X,
        phase = GamePhase.PLACEMENT,
    )
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                lastLanding = LandingPulse(
                    cellIndex = 4,
                    player = Player.O,
                    isMove = false,
                    sequence = 2,
                ),
                matchConfig = MatchConfig(
                    mode = GameMode.VS_CPU,
                    cpuDifficulty = CpuDifficulty.MEDIUM,
                    series = MatchSeries.BEST_OF_3,
                ),
                scoreX = 0,
                scoreO = 0,
                isSoundEnabled = true,
                completedRounds = 0,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "2. Movimiento (CPU pensando · Mejor de 3)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenCpuThinkingPreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, Player.O, Player.O,
            Player.O, Player.X, Player.X,
            null, null, null,
        ),
        currentPlayer = Player.O,
        phase = GamePhase.MOVEMENT,
    )
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                matchConfig = MatchConfig(
                    mode = GameMode.VS_CPU,
                    cpuDifficulty = CpuDifficulty.HARD,
                    series = MatchSeries.BEST_OF_3,
                ),
                scoreX = 1,
                scoreO = 1,
                isCpuThinking = true,
                isSoundEnabled = true,
                completedRounds = 2,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "3. Victoria de ronda (rastro + repetir jugada)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenVictoryPreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, Player.O, Player.O,
            Player.O, Player.X, null,
            null, null, Player.X,
        ),
        currentPlayer = Player.X,
        phase = GamePhase.MOVEMENT,
        winner = Player.X,
        winningLine = listOf(0, 4, 8),
    )
    val pieces = gameState.toUiPieces()
    val winningPiece = pieces.first { it.cellIndex == 8 }
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = pieces,
                lastMove = LastMove(
                    pieceId = winningPiece.id,
                    fromIndex = 5,
                    toIndex = 8,
                    player = Player.X,
                    isWinningMove = true,
                ),
                matchConfig = MatchConfig(
                    mode = GameMode.LOCAL_TWO_PLAYERS,
                    series = MatchSeries.BEST_OF_5,
                ),
                scoreX = 2,
                scoreO = 1,
                draws = 1,
                isSoundEnabled = false,
                completedRounds = 3,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "4. Estado de empate",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenDrawPreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, Player.O, Player.O,
            Player.O, Player.X, Player.X,
            null, null, null,
        ),
        currentPlayer = Player.X,
        phase = GamePhase.MOVEMENT,
        drawReason = DrawReason.THREEFOLD_REPETITION,
        shiftMovesCount = 8,
    )
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                matchConfig = MatchConfig(
                    mode = GameMode.LOCAL_TWO_PLAYERS,
                    series = MatchSeries.FREE,
                ),
                scoreX = 2,
                scoreO = 2,
                draws = 1,
                isSoundEnabled = true,
                completedRounds = 4,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "5. Cierre de serie (Overlay Revancha / Inicio)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenSeriesFinalePreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, Player.O, Player.O,
            Player.O, Player.X, null,
            null, null, Player.X,
        ),
        currentPlayer = Player.X,
        phase = GamePhase.MOVEMENT,
        winner = Player.X,
        winningLine = listOf(0, 4, 8),
    )
    val pieces = gameState.toUiPieces()
    val winningPiece = pieces.first { it.cellIndex == 8 }
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = pieces,
                lastMove = LastMove(
                    pieceId = winningPiece.id,
                    fromIndex = 5,
                    toIndex = 8,
                    player = Player.X,
                    isWinningMove = true,
                ),
                matchConfig = MatchConfig(
                    mode = GameMode.VS_CPU,
                    cpuDifficulty = CpuDifficulty.HARD,
                    series = MatchSeries.BEST_OF_3,
                ),
                scoreX = 2,
                scoreO = 1,
                draws = 1,
                seriesWinner = Player.X,
                seriesRoundsPlayed = 4,
                seriesTotalMoves = 34,
                isSoundEnabled = true,
                completedRounds = 4,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "6. Reto Diario — En curso (2 movimientos)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenDailyChallengePreview() {
    val puzzle = DailyPuzzle(
        dateKey = "2026-04-12",
        puzzleNumber = 102,
        initialBoard = listOf(
            Player.X, Player.O, Player.O,
            null, Player.O, Player.X,
            null, Player.X, null,
        ),
    )
    val gameState = puzzle.toInitialGameState()
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                isDailyChallengeMode = true,
                dailyPuzzle = puzzle,
                dailyMovesUsed = 0,
                dailyAttempts = 1,
                dailyStatus = DailyChallengeStatus.IN_PROGRESS,
                todayDateKey = puzzle.dateKey,
                todayPuzzleNumber = puzzle.puzzleNumber,
                completedRounds = 5,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onRetryDaily = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "7. Reto Diario — Superado (Overlay)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenDailySolvedPreview() {
    val puzzle = DailyPuzzle(
        dateKey = "2026-04-12",
        puzzleNumber = 102,
        initialBoard = listOf(
            Player.X, Player.O, Player.O,
            null, Player.O, Player.X,
            null, Player.X, null,
        ),
    )
    val solvedState = GameState(
        board = listOf(
            Player.X, Player.O, Player.O,
            Player.X, Player.O, null,
            Player.X, null, Player.O,
        ),
        currentPlayer = Player.X,
        phase = GamePhase.MOVEMENT,
        winner = Player.X,
        winningLine = listOf(0, 3, 6),
    )
    val pieces = solvedState.toUiPieces()
    val winningPiece = pieces.first { it.cellIndex == 6 }
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = solvedState,
                pieces = pieces,
                lastMove = LastMove(
                    pieceId = winningPiece.id,
                    fromIndex = 7,
                    toIndex = 6,
                    player = Player.X,
                    isWinningMove = true,
                ),
                isDailyChallengeMode = true,
                dailyPuzzle = puzzle,
                dailyMovesUsed = 2,
                dailyAttempts = 2,
                dailyStatus = DailyChallengeStatus.SOLVED,
                todayDateKey = puzzle.dateKey,
                todayPuzzleNumber = puzzle.puzzleNumber,
                playerStats = PlayerStats(
                    lastCompletedDailyDate = "2026-04-12",
                    dailyCurrentStreak = 4,
                    dailyBestStreak = 7,
                    totalDailiesCompleted = 12,
                ),
                completedRounds = 5,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onRetryDaily = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "8. Clásico + Modo Blitz (5s)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenClassicBlitzPreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, Player.O, null,
            null, Player.X, null,
            Player.O, null, null,
        ),
        currentPlayer = Player.X,
        phase = GamePhase.PLACEMENT,
        variant = GameVariant.CLASSIC,
    )
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                matchConfig = MatchConfig(
                    mode = GameMode.VS_CPU,
                    cpuDifficulty = CpuDifficulty.HARD,
                    series = MatchSeries.BEST_OF_3,
                    variant = GameVariant.CLASSIC,
                    isBlitzEnabled = true,
                ),
                scoreX = 1,
                scoreO = 0,
                blitzTotalMs = 5_000L,
                blitzRemainingMs = 1_600L,
                isBlitzTimerActive = true,
                completedRounds = 3,
                hasSeenShiftTip = true,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}
