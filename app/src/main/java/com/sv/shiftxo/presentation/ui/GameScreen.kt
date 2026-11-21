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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.toUiPieces
import com.sv.shiftxo.presentation.ui.components.BoardGrid
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.components.ScoreHeader
import com.sv.shiftxo.presentation.ui.shaders.AmbientMeshBackground
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.PlayerOColor
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevated
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextSecondary
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.onAccentColor
import com.sv.shiftxo.presentation.viewmodel.GameViewModel

private val FloatingStatusHeight = 36.dp
private val StatusToBoardSpacing = 10.dp
private val BottomZoneHeight = 64.dp

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsState()
    GameScreenContent(
        uiState = uiState,
        onCellTap = viewModel::onCellTap,
        onPlayAgain = viewModel::onPlayAgain,
        onResetScores = viewModel::onResetScores,
        modifier = modifier,
    )
}

@Composable
fun GameScreenContent(
    uiState: GameUiState,
    onCellTap: (Int) -> Unit,
    onPlayAgain: () -> Unit,
    onResetScores: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gameState = uiState.gameState
    val activeAccent = (gameState.winner ?: gameState.currentPlayer).accentColor()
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
                // Compact top chrome: minimal header + single horizontal score pill
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TopBrandHeader(
                        onResetRound = onPlayAgain,
                        onRequestResetScores = {
                            if (uiState.scoreX > 0 || uiState.scoreO > 0) {
                                showResetScoresDialog = true
                            } else {
                                onResetScores()
                            }
                        },
                    )

                    ScoreHeader(
                        scoreX = uiState.scoreX,
                        scoreO = uiState.scoreO,
                        currentPlayer = gameState.currentPlayer,
                        phase = gameState.phase,
                        winner = gameState.winner,
                        remainingPiecesX = uiState.remainingPiecesX,
                        remainingPiecesO = uiState.remainingPiecesO,
                    )
                }

                // Vertically centered protagonist 3x3 board + fixed-height floating status
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val reservedStatusSpace = FloatingStatusHeight + StatusToBoardSpacing
                    val boardSize = minOf(
                        maxWidth,
                        (maxHeight - reservedStatusSpace).coerceAtLeast(180.dp),
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(StatusToBoardSpacing),
                    ) {
                        FloatingPhaseStatus(
                            gameState = gameState,
                            isMovementSelectionActive = uiState.isMovementSelectionActive,
                        )

                        BoardGrid(
                            gameState = gameState,
                            pieces = uiState.pieces,
                            lastLanding = uiState.lastLanding,
                            onCellTap = onCellTap,
                            modifier = Modifier.size(boardSize),
                        )
                    }
                }

                // Reserved fixed-height bottom zone (clean during gameplay, reveals button on win)
                BottomActionZone(
                    winner = gameState.winner,
                    onPlayAgain = onPlayAgain,
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth(),
                )
            }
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
    onResetRound: () -> Unit,
    onRequestResetScores: () -> Unit,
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
                contentDesc = "Reiniciar ronda",
                onClick = onResetRound,
            ) {
                ReplayRoundIcon(
                    tint = TextPrimary.copy(alpha = 0.88f),
                    modifier = Modifier.size(18.dp),
                )
            }

            TopActionButton(
                contentDesc = "Reiniciar marcador",
                onClick = onRequestResetScores,
            ) {
                Text(
                    text = "0-0",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false,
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
private fun ReplayRoundIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.9.dp.toPx()
        val inset = strokePx * 1.15f
        val diameter = (size.minDimension - inset * 2f).coerceAtLeast(1f)
        val topLeft = Offset(
            x = (size.width - diameter) / 2f,
            y = (size.height - diameter) / 2f,
        )

        drawArc(
            color = tint,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(diameter, diameter),
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )

        // Crisp replay arrowhead at upper-right end of arc
        val tipX = topLeft.x + diameter * 0.82f
        val tipY = topLeft.y + diameter * 0.14f
        val arrowLen = diameter * 0.25f
        val arrowPath = Path().apply {
            moveTo(tipX - arrowLen * 0.95f, tipY + arrowLen * 0.05f)
            lineTo(tipX, tipY)
            lineTo(tipX - arrowLen * 0.12f, tipY + arrowLen * 0.92f)
        }
        drawPath(
            path = arrowPath,
            color = tint,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private data class PhaseStatusUiKey(
    val winner: Player?,
    val currentPlayer: Player,
    val phase: GamePhase,
    val isSelectionActive: Boolean,
)

@Composable
private fun FloatingPhaseStatus(
    gameState: GameState,
    isMovementSelectionActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent by animateColorAsState(
        targetValue = (gameState.winner ?: gameState.currentPlayer).accentColor(),
        animationSpec = tween(durationMillis = 240),
        label = "floatingPhaseAccent",
    )

    val statusKey = PhaseStatusUiKey(
        winner = gameState.winner,
        currentPlayer = gameState.currentPlayer,
        phase = gameState.phase,
        isSelectionActive = isMovementSelectionActive,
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
                fadeIn(tween(200)) togetherWith fadeOut(tween(160))
            },
            label = "floatingPhaseStatusTransition",
        ) { state ->
            if (state.winner != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PieceView(
                        player = state.winner,
                        modifier = Modifier.size(16.dp),
                        isHighlighted = true,
                        strokeWidthFraction = 0.24f,
                        showDepth = false,
                        showGlow = true,
                    )
                    Text(
                        text = "¡${state.winner.name} gana la ronda!",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = state.winner.accentColor(),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                val statusText = when {
                    state.phase == GamePhase.PLACEMENT -> "Colocar ficha"
                    state.isSelectionActive -> "Mover ficha · Elige casilla"
                    else -> "Mover ficha · Toca una pieza"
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
                            fontWeight = FontWeight.Medium,
                        ),
                        color = TextPrimary.copy(alpha = 0.88f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomActionZone(
    winner: Player?,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var lastWinner by remember { mutableStateOf(Player.X) }
    if (winner != null) {
        lastWinner = winner
    }

    val buttonAccent = lastWinner.accentColor()
    val buttonContentColor = lastWinner.onAccentColor()
    val buttonShape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier.height(BottomZoneHeight),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = winner != null,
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
                        ambientColor = buttonAccent,
                        spotColor = buttonAccent,
                    ),
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonAccent,
                    contentColor = buttonContentColor,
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
    name = "1. Fase de colocación",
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
                scoreX = 2,
                scoreO = 1,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
        )
    }
}

@Preview(
    name = "2. Fase de movimiento (ficha seleccionada)",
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
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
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
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
        )
    }
}
