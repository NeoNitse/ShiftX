package com.sv.shiftxo.presentation.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameUiState
import com.sv.shiftxo.presentation.ui.components.BoardGrid
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.components.ScoreHeader
import com.sv.shiftxo.presentation.ui.theme.BackgroundDeep
import com.sv.shiftxo.presentation.ui.theme.PlayerOColor
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevated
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

        Surface(
            shape = RoundedCornerShape(50),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, SubtleOutline),
        ) {
            Text(
                text = "2 Jugadores",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
        transitionSpec = { fadeIn() togetherWith fadeOut() },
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
    val accent = currentPlayer.accentColor()
    val phaseLabel = when (phase) {
        GamePhase.PLACEMENT -> "Colocar ficha"
        GamePhase.MOVEMENT -> "Mover ficha"
    }
    val guidanceText = when {
        phase == GamePhase.PLACEMENT -> "Turno de ${currentPlayer.name} · Toca una casilla vacía"
        isSelectionActive -> "Elige cualquier casilla vacía para mover la ficha"
        else -> "Turno de ${currentPlayer.name} · Selecciona una de tus fichas"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, SubtleOutline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent),
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = currentPlayer.containerColor(),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = when (phase) {
                                GamePhase.PLACEMENT -> "FASE 1"
                                GamePhase.MOVEMENT -> "FASE 2"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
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
private fun WinnerBanner(
    winner: Player,
    modifier: Modifier = Modifier,
) {
    val accent = winner.accentColor()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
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
                modifier = Modifier.size(28.dp),
                isHighlighted = true,
                strokeWidthFraction = 0.20f,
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
    backgroundColor = 0xFF0D0F14,
)
@Composable
private fun GameScreenPlacementPreview() {
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = GameState(
                    board = listOf(
                        Player.X, null, null,
                        null, Player.O, null,
                        null, null, Player.X,
                    ),
                    currentPlayer = Player.O,
                    phase = GamePhase.PLACEMENT,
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
    backgroundColor = 0xFF0D0F14,
)
@Composable
private fun GameScreenMovementSelectedPreview() {
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = GameState(
                    board = listOf(
                        Player.X, Player.O, Player.O,
                        Player.O, Player.X, Player.X,
                        null, null, null,
                    ),
                    currentPlayer = Player.X,
                    phase = GamePhase.MOVEMENT,
                    selectedCellIndex = 5,
                ),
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
    backgroundColor = 0xFF0D0F14,
)
@Composable
private fun GameScreenVictoryPreview() {
    ShiftXOTheme {
        GameScreenContent(
            uiState = GameUiState(
                gameState = GameState(
                    board = listOf(
                        Player.X, Player.O, Player.O,
                        Player.O, Player.X, null,
                        null, null, Player.X,
                    ),
                    currentPlayer = Player.X,
                    phase = GamePhase.MOVEMENT,
                    winner = Player.X,
                    winningLine = listOf(0, 4, 8),
                ),
                scoreX = 4,
                scoreO = 2,
            ),
            onCellTap = {},
            onPlayAgain = {},
            onResetScores = {},
        )
    }
}
