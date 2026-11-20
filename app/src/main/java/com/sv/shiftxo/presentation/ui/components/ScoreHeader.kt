package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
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
    val cardShape = RoundedCornerShape(22.dp)

    val cardScale by animateFloatAsState(
        targetValue = if (isEmphasized) 1.02f else 0.985f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "scoreCardScale_${player.name}",
    )

    val cardElevation by animateDpAsState(
        targetValue = if (isEmphasized) 10.dp else 2.dp,
        animationSpec = tween(durationMillis = 240),
        label = "scoreCardElevation_${player.name}",
    )

    val topSurfaceColor by animateColorAsState(
        targetValue = if (isEmphasized) player.containerColor() else SurfaceElevatedTop,
        animationSpec = tween(durationMillis = 260),
        label = "scoreCardTopSurface_${player.name}",
    )

    val bottomSurfaceColor by animateColorAsState(
        targetValue = if (isEmphasized) {
            Color(
                red = player.containerColor().red * 0.72f,
                green = player.containerColor().green * 0.72f,
                blue = player.containerColor().blue * 0.72f,
                alpha = 1f,
            )
        } else {
            SurfaceElevatedBottom
        },
        animationSpec = tween(durationMillis = 260),
        label = "scoreCardBottomSurface_${player.name}",
    )

    val borderTopColor by animateColorAsState(
        targetValue = if (isEmphasized) accent.copy(alpha = 0.92f) else CardTopRim,
        animationSpec = tween(durationMillis = 260),
        label = "scoreCardBorderTop_${player.name}",
    )

    val borderBottomColor by animateColorAsState(
        targetValue = if (isEmphasized) accent.copy(alpha = 0.35f) else SubtleOutline,
        animationSpec = tween(durationMillis = 260),
        label = "scoreCardBorderBottom_${player.name}",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .shadow(
                elevation = cardElevation,
                shape = cardShape,
                ambientColor = if (isEmphasized) accent else Color.Black,
                spotColor = if (isEmphasized) accent else Color.Black,
            )
            .clip(cardShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(topSurfaceColor, bottomSurfaceColor),
                ),
            )
            .border(
                width = if (isEmphasized) 1.6.dp else 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(borderTopColor, borderBottomColor),
                ),
                shape = cardShape,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PieceView(
                        player = player,
                        modifier = Modifier.size(19.dp),
                        isHighlighted = isEmphasized,
                        strokeWidthFraction = 0.23f,
                        showDepth = false,
                        showGlow = isEmphasized,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "JUGADOR ${player.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isEmphasized) TextPrimary else TextSecondary,
                    )
                }

                AnimatedVisibility(
                    visible = isEmphasized,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.8f),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.8f),
                ) {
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
                AnimatedContent(
                    targetState = score,
                    transitionSpec = {
                        (slideInVertically { it / 2 } + fadeIn(tween(200))) togetherWith
                            (slideOutVertically { -it / 2 } + fadeOut(tween(150)))
                    },
                    label = "scoreNumber_${player.name}",
                ) { animatedScore ->
                    Text(
                        text = animatedScore.toString(),
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 32.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isEmphasized) accent else TextPrimary,
                    )
                }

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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(GameState.MAX_PIECES_PER_PLAYER) { index ->
                                val isRemaining = index < remainingPieces
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isRemaining) accent else CellWellTop)
                                        .border(
                                            width = 1.dp,
                                            color = if (isRemaining) {
                                                Color.White.copy(alpha = 0.35f)
                                            } else {
                                                SubtleOutline
                                            },
                                            shape = CircleShape,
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
