package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.ui.theme.CellBorder
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevated
import com.sv.shiftxo.presentation.ui.theme.TextMuted
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextSecondary
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor
import com.sv.shiftxo.presentation.ui.theme.onAccentColor

@Composable
fun ScoreHeader(
    scoreX: Int,
    scoreO: Int,
    currentPlayer: Player,
    phase: GamePhase,
    winner: Player?,
    remainingPiecesX: Int,
    remainingPiecesO: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PlayerScoreCard(
            player = Player.X,
            score = scoreX,
            isActiveTurn = winner == null && currentPlayer == Player.X,
            isWinner = winner == Player.X,
            showPlacementReserve = phase == GamePhase.PLACEMENT && winner == null,
            remainingPieces = remainingPiecesX,
            modifier = Modifier.weight(1f),
        )
        PlayerScoreCard(
            player = Player.O,
            score = scoreO,
            isActiveTurn = winner == null && currentPlayer == Player.O,
            isWinner = winner == Player.O,
            showPlacementReserve = phase == GamePhase.PLACEMENT && winner == null,
            remainingPieces = remainingPiecesO,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PlayerScoreCard(
    player: Player,
    score: Int,
    isActiveTurn: Boolean,
    isWinner: Boolean,
    showPlacementReserve: Boolean,
    remainingPieces: Int,
    modifier: Modifier = Modifier,
) {
    val isEmphasized = isActiveTurn || isWinner
    val accent = player.accentColor()

    val backgroundColor by animateColorAsState(
        targetValue = if (isEmphasized) player.containerColor() else SurfaceElevated,
        animationSpec = tween(durationMillis = 220),
        label = "scoreCardBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isEmphasized) accent else SubtleOutline,
        animationSpec = tween(durationMillis = 220),
        label = "scoreCardBorder",
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = backgroundColor,
        border = BorderStroke(
            width = if (isEmphasized) 1.75.dp else 1.dp,
            color = borderColor,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PieceView(
                        player = player,
                        modifier = Modifier.size(18.dp),
                        isHighlighted = isEmphasized,
                        strokeWidthFraction = 0.22f,
                        showGlow = isEmphasized,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "JUGADOR ${player.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEmphasized) TextPrimary else TextSecondary,
                    )
                }

                if (isActiveTurn || isWinner) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent,
                    ) {
                        Text(
                            text = if (isWinner) "GANÓ" else "TURNO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            ),
                            color = player.onAccentColor(),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = score.toString(),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 32.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (isEmphasized) accent else TextPrimary,
                )

                Text(
                    text = if (score == 1) "victoria" else "victorias",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }

            AnimatedVisibility(
                visible = showPlacementReserve,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(GameState.MAX_PIECES_PER_PLAYER) { index ->
                                val isRemaining = index < remainingPieces
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isRemaining) accent else CellBorder,
                                        ),
                                )
                            }
                        }

                        Text(
                            text = when (remainingPieces) {
                                0 -> "Listas (3/3)"
                                1 -> "Falta 1"
                                else -> "Faltan $remainingPieces"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (remainingPieces > 0 && isActiveTurn) accent else TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
