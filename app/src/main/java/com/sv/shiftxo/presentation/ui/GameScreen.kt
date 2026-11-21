package com.sv.shiftxo.presentation.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.feedback.ShiftHapticEngine
import com.sv.shiftxo.presentation.feedback.ShiftSoundEngine
import com.sv.shiftxo.presentation.state.GameFeedbackEvent
import com.sv.shiftxo.presentation.state.GameMode
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.LastMove
import com.sv.shiftxo.presentation.state.MatchConfig
import com.sv.shiftxo.presentation.state.MatchSeries
import com.sv.shiftxo.presentation.state.displayLabel
import com.sv.shiftxo.presentation.state.hudLabel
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
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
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

private val FloatingStatusHeight = 48.dp
private val StatusToBoardSpacing = 8.dp
private val ErgonomicBoardTopBias = 14.dp
private val BottomZoneHeight = 64.dp
private const val SERIES_OVERLAY_INITIAL_DELAY_MS = 1200L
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
            }
        }
    }

    GameScreenContent(
        uiState = uiState,
        onCellTap = viewModel::onCellTap,
        onDragMove = viewModel::onDragMove,
        onDragPickup = viewModel::onDragPickup,
        onDragInvalidDrop = viewModel::onDragInvalidDrop,
        onPlayAgain = viewModel::onPlayAgain,
        onRematchSeries = viewModel::onRematchSeries,
        onChangeDifficultyAndRematch = viewModel::startSeriesWithDifficulty,
        onResetScores = viewModel::onResetScores,
        onToggleSound = viewModel::onToggleSound,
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
    onDragPickup: () -> Unit = {},
    onDragInvalidDrop: () -> Unit = {},
    onPlayAgain: () -> Unit,
    onRematchSeries: () -> Unit = {},
    onChangeDifficultyAndRematch: (CpuDifficulty) -> Unit = {},
    onResetScores: () -> Unit,
    onToggleSound: () -> Unit,
    onNavigateHome: () -> Unit = {},
    onReplayPickupFeedback: () -> Unit = {},
    onReplayLandFeedback: (isMove: Boolean) -> Unit = {},
    onReplayVictoryFeedback: (isCpuDefeat: Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val gameState = uiState.gameState
    val activeAccent = when {
        uiState.seriesWinner != null -> uiState.seriesWinner.accentColor()
        gameState.winner != null -> gameState.winner.accentColor()
        gameState.isDraw -> Color(0xFF7D92B6)
        else -> gameState.currentPlayer.accentColor()
    }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showResetScoresDialog by remember { mutableStateOf(false) }

    // Visual replay & delayed series overlay state (purely presentation, cancels on round reset)
    var replayTrigger by remember { mutableIntStateOf(0) }
    var isReplayingWinMove by remember { mutableStateOf(false) }
    var showSeriesOverlay by remember { mutableStateOf(isPreview && uiState.seriesWinner != null) }
    var returnToSeriesAfterReplay by remember { mutableStateOf(false) }
    var celebrationReadyCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(gameState.winner, uiState.seriesWinner) {
        if (gameState.winner == null) {
            replayTrigger = 0
            isReplayingWinMove = false
            returnToSeriesAfterReplay = false
            celebrationReadyCount = 0
        }
        if (uiState.seriesWinner == null) {
            showSeriesOverlay = false
            returnToSeriesAfterReplay = false
        }
    }

    LaunchedEffect(uiState.seriesWinner, celebrationReadyCount, isReplayingWinMove) {
        if (uiState.seriesWinner == null || isReplayingWinMove) return@LaunchedEffect
        if (isPreview) {
            showSeriesOverlay = true
            return@LaunchedEffect
        }
        if (celebrationReadyCount > 0 && !showSeriesOverlay) {
            val waitMs = if (returnToSeriesAfterReplay) {
                SERIES_OVERLAY_POST_REPLAY_DELAY_MS
            } else {
                SERIES_OVERLAY_INITIAL_DELAY_MS
            }
            delay(waitMs)
            returnToSeriesAfterReplay = false
            showSeriesOverlay = true
        }
    }

    val startSlowMoReplay: (fromSeriesOverlay: Boolean) -> Unit = { fromSeriesOverlay ->
        if (!isReplayingWinMove && gameState.winner != null && uiState.lastMove != null) {
            if (fromSeriesOverlay) {
                showSeriesOverlay = false
                returnToSeriesAfterReplay = true
            }
            isReplayingWinMove = true
            replayTrigger++
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMeshBackground(
            accentColor = activeAccent,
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
                // Compact top chrome: back + identity/mode tag + sound & settings + single score pill
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TopBrandHeader(
                        matchConfig = uiState.matchConfig,
                        isSoundEnabled = uiState.isSoundEnabled,
                        onNavigateHome = onNavigateHome,
                        onToggleSound = onToggleSound,
                        onOpenSettings = { showSettingsSheet = true },
                    )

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

                // Protagonist 3x3 board gently lowered into natural thumb reach
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val reservedVertical = FloatingStatusHeight + StatusToBoardSpacing + ErgonomicBoardTopBias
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
                            isCpuThinking = uiState.isCpuThinking,
                            activeRemainingPieces = if (gameState.currentPlayer == Player.X) {
                                uiState.remainingPiecesX
                            } else {
                                uiState.remainingPiecesO
                            },
                            isMovementSelectionActive = uiState.isMovementSelectionActive,
                            showOnboardingHints = uiState.showOnboardingHints,
                        )

                        val isCpuTurnOrThinking = (
                            uiState.matchConfig.mode == GameMode.VS_CPU &&
                                gameState.currentPlayer == Player.O
                            ) || uiState.isCpuThinking
                        val isCpuDefeat = uiState.matchConfig.mode == GameMode.VS_CPU &&
                            gameState.winner == Player.O

                        BoardGrid(
                            gameState = gameState,
                            pieces = uiState.pieces,
                            lastMove = uiState.lastMove,
                            lastLanding = uiState.lastLanding,
                            onCellTap = onCellTap,
                            onDragMove = onDragMove,
                            onDragPickup = onDragPickup,
                            onDragInvalidDrop = onDragInvalidDrop,
                            isInputEnabled = uiState.isBoardInputEnabled,
                            showValidMoveHints = !isCpuTurnOrThinking,
                            showVictoryParticles = !isCpuDefeat,
                            replayTrigger = replayTrigger,
                            choreographyCallbacks = BoardChoreographyCallbacks(
                                onCelebrationReady = { celebrationReadyCount++ },
                                onReplayStarted = { isReplayingWinMove = true },
                                onReplayPickup = onReplayPickupFeedback,
                                onReplayLand = onReplayLandFeedback,
                                onReplayVictory = { onReplayVictoryFeedback(isCpuDefeat) },
                                onReplayFinished = { isReplayingWinMove = false },
                            ),
                            modifier = Modifier.size(boardSize),
                        )
                    }
                }

                // Reserved fixed-height bottom zone (clean during play, quick Nueva ronda + Repetir on win)
                BottomActionZone(
                    winner = gameState.winner,
                    canReplayWinMove = gameState.winner != null && uiState.lastMove != null,
                    isReplayingWinMove = isReplayingWinMove,
                    isVisible = gameState.isGameOver && uiState.seriesWinner == null,
                    onPlayAgain = onPlayAgain,
                    onReplayWinMove = { startSlowMoReplay(false) },
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                )
            }
        }

        // Delayed series finale overlay (waits 1200 ms after winning line so board is appreciated first)
        AnimatedVisibility(
            visible = uiState.seriesWinner != null && showSeriesOverlay,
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
                canReplayLastMove = uiState.lastMove != null && !isReplayingWinMove,
                onRematch = onRematchSeries,
                onChangeDifficultyAndRematch = onChangeDifficultyAndRematch,
                onReplayLastMove = { startSlowMoReplay(true) },
                onGoHome = onNavigateHome,
            )
        }

        if (showSettingsSheet) {
            SettingsBottomSheet(
                onDismiss = { showSettingsSheet = false },
                onNavigateHome = {
                    showSettingsSheet = false
                    onNavigateHome()
                },
                onResetRound = {
                    showSettingsSheet = false
                    onPlayAgain()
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

    val modeTag = buildString {
        when (matchConfig.mode) {
            GameMode.VS_CPU -> append("CPU · ${matchConfig.cpuDifficulty.displayLabel()}")
            GameMode.LOCAL_TWO_PLAYERS -> append("2 Jugadores")
        }
        append(" · ${matchConfig.series.hudLabel()}")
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
                contentDesc = "Volver al inicio",
                onClick = onNavigateHome,
            ) {
                ArrowBackIcon(
                    tint = TextPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopActionButton(
                contentDesc = if (isSoundEnabled) "Silenciar sonido" else "Activar sonido",
                onClick = onToggleSound,
            ) {
                SoundIcon(
                    enabled = isSoundEnabled,
                    tint = if (isSoundEnabled) TextPrimary.copy(alpha = 0.90f) else TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }

            TopActionButton(
                contentDesc = "Ajustes",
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

private data class PhaseStatusUiKey(
    val winner: Player?,
    val drawReason: DrawReason?,
    val currentPlayer: Player,
    val phase: GamePhase,
    val isVsCpu: Boolean,
    val isCpuThinking: Boolean,
    val activeRemainingPieces: Int,
    val isSelectionActive: Boolean,
    val showOnboardingHints: Boolean,
)

@Composable
private fun FloatingPhaseStatus(
    gameState: GameState,
    matchConfig: MatchConfig,
    isCpuThinking: Boolean,
    activeRemainingPieces: Int,
    isMovementSelectionActive: Boolean,
    showOnboardingHints: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent by animateColorAsState(
        targetValue = (gameState.winner ?: gameState.currentPlayer).accentColor(),
        animationSpec = tween(durationMillis = 240),
        label = "floatingPhaseAccent",
    )

    val statusKey = PhaseStatusUiKey(
        winner = gameState.winner,
        drawReason = gameState.drawReason,
        currentPlayer = gameState.currentPlayer,
        phase = gameState.phase,
        isVsCpu = matchConfig.mode == GameMode.VS_CPU,
        isCpuThinking = isCpuThinking,
        activeRemainingPieces = activeRemainingPieces,
        isSelectionActive = isMovementSelectionActive,
        showOnboardingHints = showOnboardingHints,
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
                state.winner != null -> {
                    val winAccent = state.winner.accentColor()
                    val pillShape = RoundedCornerShape(50)
                    val winnerText = when {
                        state.isVsCpu && state.winner == Player.O -> "¡CPU gana la ronda!"
                        else -> "¡${state.winner.name} gana la ronda!"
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
                    val subtitle = when (state.drawReason) {
                        DrawReason.THREEFOLD_REPETITION -> "Posición repetida"
                        DrawReason.MOVE_LIMIT -> "Límite de jugadas"
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "¡Empate!",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                state.showOnboardingHints -> {
                    val statusText = when {
                        state.isVsCpu && state.isCpuThinking -> "Turno de la CPU…"
                        state.phase == GamePhase.PLACEMENT -> when (state.activeRemainingPieces) {
                            3 -> "Coloca 3 fichas"
                            2 -> "Coloca 2 más"
                            else -> "Coloca 1 más"
                        }

                        state.isSelectionActive -> "Elige cualquier casilla vacía"
                        else -> "Toca o arrastra una ficha"
                    }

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
                    val compactStatusText = when {
                        state.isVsCpu && state.isCpuThinking -> "Turno de la CPU…"
                        state.phase == GamePhase.PLACEMENT -> when (state.activeRemainingPieces) {
                            3 -> "Coloca 3 fichas"
                            2 -> "Coloca 2 más"
                            else -> "Coloca 1 más"
                        }

                        state.isSelectionActive -> "Elige cualquier casilla libre"
                        else -> "Desliza a cualquier casilla libre"
                    }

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
                    text = "Nueva ronda",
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
                        text = "Repetir",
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
        matchConfig.mode == GameMode.VS_CPU && seriesWinner == Player.X -> "¡Ganaste la serie!"
        isCpuSeriesDefeat -> "La CPU ganó la serie"
        else -> "¡${seriesWinner.name} gana la serie!"
    }

    val subtitle = when (matchConfig.mode) {
        GameMode.VS_CPU -> "${matchConfig.series.displayLabel()} · CPU ${matchConfig.cpuDifficulty.displayLabel()}"
        GameMode.LOCAL_TWO_PLAYERS -> "${matchConfig.series.displayLabel()} · 2 Jugadores"
    }

    val suggestedDifficulty: Pair<String, CpuDifficulty>? = if (matchConfig.mode == GameMode.VS_CPU) {
        if (seriesWinner == Player.X) {
            matchConfig.cpuDifficulty.nextHarder()?.let { next ->
                "Subir a ${next.displayLabel()}" to next
            }
        } else {
            matchConfig.cpuDifficulty.nextEasier()?.let { prev ->
                "Bajar a ${prev.displayLabel()}" to prev
            }
        }
    } else {
        null
    }

    val roundsCount = seriesRoundsPlayed.coerceAtLeast(scoreX + scoreO + draws)
    val statsLine = buildString {
        append(if (roundsCount == 1) "1 ronda" else "$roundsCount rondas")
        if (seriesTotalMoves > 0) {
            append(" · $seriesTotalMoves jugadas")
        }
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
                    text = buildString {
                        append(statsLine)
                        if (draws > 0) {
                            append(if (draws == 1) " · 1 empate" else " · $draws empates")
                        }
                    },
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
                text = "Revancha",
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
                                text = "Ver última jugada",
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
                        text = "Inicio",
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
    onDismiss: () -> Unit,
    onNavigateHome: () -> Unit,
    onResetRound: () -> Unit,
    onRequestResetScores: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Ajustes",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
            )

            SheetActionRow(
                title = "Cambiar modo / Ir al inicio",
                subtitle = "Elige Contra CPU, 2 Jugadores o formato de serie",
                onClick = onNavigateHome,
            )

            SheetActionRow(
                title = "Reiniciar ronda actual",
                subtitle = "Limpia el tablero manteniendo el marcador",
                onClick = onResetRound,
            )

            SheetActionRow(
                title = "Reiniciar marcador (0-0)",
                subtitle = "Vuelve las puntuaciones a cero",
                onClick = onRequestResetScores,
            )

            HorizontalDivider(
                color = SubtleOutline.copy(alpha = 0.7f),
                modifier = Modifier.padding(vertical = 2.dp),
            )

            HowToPlayCard()
        }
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
            text = "Cómo jugar",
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
                text = "Fase 1 · Colocar: alterna turnos hasta situar tus 3 fichas en el tablero.",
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
                text = "Fase 2 · Mover: toca o arrastra una de tus fichas a cualquier casilla vacía hasta lograr 3 en línea.",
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
                text = "¿Reiniciar marcador?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            Text(
                text = "El marcador volverá a 0 - 0 y comenzará una nueva ronda.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "Reiniciar",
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
                    text = "Cancelar",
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
