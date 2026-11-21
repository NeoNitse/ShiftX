package com.sv.shiftxo.presentation.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.domain.model.DrawReason
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.feedback.ShiftHapticEngine
import com.sv.shiftxo.presentation.feedback.ShiftSoundEngine
import com.sv.shiftxo.presentation.state.GameFeedbackEvent
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.toUiPieces
import com.sv.shiftxo.presentation.ui.components.BoardGrid
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.components.ScoreHeader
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
import com.sv.shiftxo.presentation.ui.theme.TextMuted
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextSecondary
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor
import com.sv.shiftxo.presentation.ui.theme.onAccentColor
import com.sv.shiftxo.presentation.viewmodel.GameViewModel

private val FloatingStatusHeight = 48.dp
private val StatusToBoardSpacing = 8.dp
private val ErgonomicBoardTopBias = 14.dp
private val BottomZoneHeight = 64.dp

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    val isPreview = LocalInspectionMode.current
    val context = LocalContext.current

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
        onResetScores = viewModel::onResetScores,
        onToggleSound = viewModel::onToggleSound,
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
    onResetScores: () -> Unit,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gameState = uiState.gameState
    val activeAccent = when {
        gameState.winner != null -> gameState.winner.accentColor()
        gameState.isDraw -> Color(0xFF7D92B6)
        else -> gameState.currentPlayer.accentColor()
    }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showResetScoresDialog by remember { mutableStateOf(false) }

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
                // Compact top chrome: uncluttered header + single horizontal score pill
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TopBrandHeader(
                        isSoundEnabled = uiState.isSoundEnabled,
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
                            activeRemainingPieces = if (gameState.currentPlayer == Player.X) {
                                uiState.remainingPiecesX
                            } else {
                                uiState.remainingPiecesO
                            },
                            isMovementSelectionActive = uiState.isMovementSelectionActive,
                            showOnboardingHints = uiState.showOnboardingHints,
                        )

                        BoardGrid(
                            gameState = gameState,
                            pieces = uiState.pieces,
                            lastLanding = uiState.lastLanding,
                            onCellTap = onCellTap,
                            onDragMove = onDragMove,
                            onDragPickup = onDragPickup,
                            onDragInvalidDrop = onDragInvalidDrop,
                            modifier = Modifier.size(boardSize),
                        )
                    }
                }

                // Reserved fixed-height bottom zone (clean during gameplay, reveals button on game over without jumping)
                BottomActionZone(
                    winner = gameState.winner,
                    isGameOver = gameState.isGameOver,
                    onPlayAgain = onPlayAgain,
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                )
            }
        }

        if (showSettingsSheet) {
            SettingsBottomSheet(
                onDismiss = { showSettingsSheet = false },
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
    isSoundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleStyle = MaterialTheme.typography.headlineSmall.copy(
        fontSize = 23.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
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
private fun SoundIcon(
    enabled: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.75.dp.toPx()
        val w = size.width
        val h = size.height

        // Clean speaker cone silhouette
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
            // Inner sound wave arc
            drawArc(
                color = tint,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(w * 0.44f, h * 0.30f),
                size = Size(w * 0.30f, h * 0.40f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            // Outer sound wave arc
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
            // Crisp mute X to the right of the speaker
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
    val activeRemainingPieces: Int,
    val isSelectionActive: Boolean,
    val showOnboardingHints: Boolean,
)

@Composable
private fun FloatingPhaseStatus(
    gameState: GameState,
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
                            text = "¡${state.winner.name} gana la ronda!",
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
                    // Clean, noise-free space after round 1 (visual cues live directly on the board & header)
                    Spacer(modifier = Modifier.height(1.dp))
                }
            }
        }
    }
}

@Composable
private fun BottomActionZone(
    winner: Player?,
    isGameOver: Boolean,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastContainerColor by remember { mutableStateOf(PlayerXColor) }
    var lastContentColor by remember { mutableStateOf(Player.X.onAccentColor()) }

    if (isGameOver) {
        if (winner != null) {
            lastContainerColor = winner.accentColor()
            lastContentColor = winner.onAccentColor()
        } else {
            lastContainerColor = Color(0xFFE6ECF7)
            lastContentColor = Color(0xFF0E131D)
        }
    }

    val buttonShape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier.height(BottomZoneHeight),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = isGameOver,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.92f, animationSpec = tween(240)),
            exit = fadeOut(tween(170)) + scaleOut(targetScale = 0.92f, animationSpec = tween(170)),
        ) {
            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = buttonShape,
                        ambientColor = lastContainerColor,
                        spotColor = lastContainerColor,
                    ),
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = lastContainerColor,
                    contentColor = lastContentColor,
                ),
            ) {
                Text(
                    text = "Nueva ronda",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBottomSheet(
    onDismiss: () -> Unit,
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

            // Match actions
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

            // Compact visual "Cómo jugar"
            HowToPlayCard()

            HorizontalDivider(
                color = SubtleOutline.copy(alpha = 0.7f),
                modifier = Modifier.padding(vertical = 2.dp),
            )

            // Future-ready slots
            ComingSoonRow(
                title = "Modo de juego",
                subtitle = "2 Jugadores · Contra CPU",
            )
            ComingSoonRow(
                title = "Temas visuales",
                subtitle = "Tablero mate · Neón · Cristal",
            )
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
                text = "Fase 2 · Mover: selecciona una de tus fichas y muévela libremente a cualquier casilla vacía hasta lograr 3 en línea.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun ComingSoonRow(
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                softWrap = false,
            )
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = CellWellTop,
            border = androidx.compose.foundation.BorderStroke(1.dp, SubtleOutline),
        ) {
            Text(
                text = "Próximamente",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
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
    name = "1. Colocación (Ronda 1 con guía)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenPlacementPreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, null, null,
            null, Player.O, null,
            null, null, Player.X,
        ),
        currentPlayer = Player.O,
        phase = GamePhase.PLACEMENT,
    )
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                lastLanding = LandingPulse(
                    cellIndex = 8,
                    player = Player.X,
                    isMove = false,
                    sequence = 3,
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
    name = "2. Movimiento (⇄ y ficha levantada +10%)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun GameScreenMovementSelectedPreview() {
    val gameState = GameState(
        board = listOf(
            Player.X, Player.O, Player.O,
            Player.O, Player.X, Player.X,
            null, null, null,
        ),
        currentPlayer = Player.X,
        phase = GamePhase.MOVEMENT,
        selectedCellIndex = 5,
    )
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                scoreX = 3,
                scoreO = 2,
                isSoundEnabled = true,
                completedRounds = 1,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}

@Preview(
    name = "3. Estado de victoria",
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
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = gameState,
                pieces = gameState.toUiPieces(),
                scoreX = 4,
                scoreO = 2,
                draws = 1,
                isSoundEnabled = false,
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
                scoreX = 2,
                scoreO = 2,
                draws = 1,
                isSoundEnabled = true,
                completedRounds = 3,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
            onToggleSound = {},
        )
    }
}
