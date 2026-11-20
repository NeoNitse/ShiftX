package com.sv.shiftxo.presentation.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.state.toUiPieces
import com.sv.shiftxo.presentation.ui.components.BoardGrid
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.components.ScoreHeader
import com.sv.shiftxo.presentation.ui.theme.BackgroundDeep
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.PlayerOColor
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
import com.sv.shiftxo.presentation.ui.theme.TextMuted
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextSecondary
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor
import com.sv.shiftxo.presentation.ui.theme.onAccentColor
import com.sv.shiftxo.presentation.viewmodel.GameViewModel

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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BackgroundDeep,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                TopBrandHeader()

                ScoreHeader(
                    scoreX = uiState.scoreX,
                    scoreO = uiState.scoreO,
                    currentPlayer = gameState.currentPlayer,
                    phase = gameState.phase,
                    winner = gameState.winner,
                    remainingPiecesX = uiState.remainingPiecesX,
                    remainingPiecesO = uiState.remainingPiecesO,
                )

                StatusOrWinnerBanner(
                    gameState = gameState,
                    isMovementSelectionActive = uiState.isMovementSelectionActive,
                )

                BoardGrid(
                    gameState = gameState,
                    pieces = uiState.pieces,
                    onCellTap = onCellTap,
                )

                ActionFooter(
                    winner = gameState.winner,
                    onPlayAgain = onPlayAgain,
                    onResetScores = onResetScores,
                )
            }
        }
    }
}

@Composable
private fun TopBrandHeader(
    modifier: Modifier = Modifier,
) {
    val modePillShape = RoundedCornerShape(50)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Shift",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
            )
            Text(
                text = "X",
                style = MaterialTheme.typography.headlineLarge,
                color = PlayerXColor,
            )
            Text(
                text = "O",
                style = MaterialTheme.typography.headlineLarge,
                color = PlayerOColor,
            )
        }

        Box(
            modifier = Modifier
                .clip(modePillShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SurfaceElevatedTop, SurfaceElevatedBottom),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(CardTopRim, SubtleOutline),
                    ),
                    shape = modePillShape,
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = "2 Jugadores",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun StatusOrWinnerBanner(
    gameState: GameState,
    isMovementSelectionActive: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = gameState.winner,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "statusBannerTransition",
        modifier = modifier.fillMaxWidth(),
    ) { winner ->
        if (winner != null) {
            WinnerBanner(winner = winner)
        } else {
            PhaseStatusBanner(
                currentPlayer = gameState.currentPlayer,
                phase = gameState.phase,
                isSelectionActive = isMovementSelectionActive,
            )
        }
    }
}

@Composable
private fun PhaseStatusBanner(
    currentPlayer: Player,
    phase: GamePhase,
    isSelectionActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val bannerShape = RoundedCornerShape(20.dp)
    val accent by animateColorAsState(
        targetValue = currentPlayer.accentColor(),
        animationSpec = tween(durationMillis = 240),
        label = "phaseAccentColor",
    )
    val guidanceText = when {
        phase == GamePhase.PLACEMENT -> "Turno de ${currentPlayer.name} · Toca una casilla vacía"
        isSelectionActive -> "Elige cualquier casilla vacía para deslizar tu ficha"
        else -> "Turno de ${currentPlayer.name} · Selecciona una de tus fichas"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = bannerShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(bannerShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(SurfaceElevatedTop, SurfaceElevatedBottom),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(CardTopRim, SubtleOutline),
                ),
                shape = bannerShape,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Segmented tactile phase indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CellWellTop)
                    .border(1.dp, SubtleOutline.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PhaseSegmentChip(
                    label = "1 · Colocar ficha",
                    isActive = phase == GamePhase.PLACEMENT,
                    accent = accent,
                    container = currentPlayer.containerColor(),
                    modifier = Modifier.weight(1f),
                )
                PhaseSegmentChip(
                    label = "2 · Mover ficha",
                    isActive = phase == GamePhase.MOVEMENT,
                    accent = accent,
                    container = currentPlayer.containerColor(),
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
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
                    text = guidanceText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun PhaseSegmentChip(
    label: String,
    isActive: Boolean,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier,
) {
    val chipShape = RoundedCornerShape(9.dp)
    val bgColor by animateColorAsState(
        targetValue = if (isActive) container else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "phaseChipBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) accent.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = tween(durationMillis = 220),
        label = "phaseChipBorder",
    )
    val textColor by animateColorAsState(
        targetValue = if (isActive) accent else TextMuted,
        animationSpec = tween(durationMillis = 220),
        label = "phaseChipText",
    )

    Box(
        modifier = modifier
            .clip(chipShape)
            .background(bgColor)
            .border(1.dp, borderColor, chipShape)
            .padding(vertical = 6.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun WinnerBanner(
    winner: Player,
    modifier: Modifier = Modifier,
) {
    val accent = winner.accentColor()
    val bannerShape = RoundedCornerShape(22.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = bannerShape,
                ambientColor = accent,
                spotColor = accent,
            ),
        shape = bannerShape,
        color = winner.containerColor(),
        border = BorderStroke(1.5.dp, accent),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            PieceView(
                player = winner,
                modifier = Modifier.size(30.dp),
                isHighlighted = true,
                strokeWidthFraction = 0.21f,
                showDepth = true,
                showGlow = true,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "¡Jugador ${winner.name} gana la ronda!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                )
                Text(
                    text = "Tres en línea completado",
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun ActionFooter(
    winner: Player?,
    onPlayAgain: () -> Unit,
    onResetScores: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (winner != null) {
        val accent = winner.accentColor()
        val onAccent = winner.onAccentColor()

        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent,
                ),
            ) {
                Text(
                    text = "Nueva ronda",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            TextButton(
                onClick = onResetScores,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Reiniciar marcador",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onPlayAgain,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SubtleOutline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SurfaceElevatedBottom,
                    contentColor = TextPrimary,
                ),
            ) {
                Text(
                    text = "Reiniciar ronda",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            OutlinedButton(
                onClick = onResetScores,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SubtleOutline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SurfaceElevatedBottom,
                    contentColor = TextMuted,
                ),
            ) {
                Text(
                    text = "Reiniciar marcador",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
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
