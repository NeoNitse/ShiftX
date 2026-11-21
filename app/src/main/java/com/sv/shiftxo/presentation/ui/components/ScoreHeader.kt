package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor

private val PillOuterShape = RoundedCornerShape(20.dp)
private val PillHalfShape = RoundedCornerShape(16.dp)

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
    val isXHighlighted = (winner == null && currentPlayer == Player.X) || winner == Player.X
    val isOHighlighted = (winner == null && currentPlayer == Player.O) || winner == Player.O

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(PillOuterShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SurfaceElevatedTop.copy(alpha = 0.72f),
                        SurfaceElevatedBottom.copy(alpha = 0.80f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(CardTopRim, SubtleOutline.copy(alpha = 0.85f)),
                ),
                shape = PillOuterShape,
            )
            .padding(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScoreHalf(
                player = Player.X,
                score = scoreX,
                phase = phase,
                remainingPieces = remainingPiecesX,
                isHighlighted = isXHighlighted,
                mirrorLayout = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(24.dp)
                    .background(SubtleOutline.copy(alpha = 0.75f)),
            )

            ScoreHalf(
                player = Player.O,
                score = scoreO,
                phase = phase,
                remainingPieces = remainingPiecesO,
                isHighlighted = isOHighlighted,
                mirrorLayout = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun ScoreHalf(
    player: Player,
    score: Int,
    phase: GamePhase,
    remainingPieces: Int,
    isHighlighted: Boolean,
    mirrorLayout: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = player.accentColor()
    val container = player.containerColor()

    val halfAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0.44f,
        animationSpec = tween(durationMillis = 240),
        label = "scoreHalfAlpha_${player.name}",
    )

    val glowStrength by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "scoreHalfGlow_${player.name}",
    )

    val bgColor by animateColorAsState(
        targetValue = if (isHighlighted) container.copy(alpha = 0.78f) else Color.Transparent,
        animationSpec = tween(durationMillis = 240),
        label = "scoreHalfBg_${player.name}",
    )

    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) accent.copy(alpha = 0.78f) else Color.Transparent,
        animationSpec = tween(durationMillis = 240),
        label = "scoreHalfBorder_${player.name}",
    )

    val scoreColor by animateColorAsState(
        targetValue = if (isHighlighted) accent else TextPrimary,
        animationSpec = tween(durationMillis = 220),
        label = "scoreTextColor_${player.name}",
    )

    val accessibilityLabel = buildString {
        append("Jugador ${player.name}, $score puntos")
        if (phase == GamePhase.PLACEMENT) {
            append(", $remainingPieces fichas por colocar")
        }
        if (isHighlighted) {
            append(", activo")
        }
    }

    Box(
        modifier = modifier
            .semantics { contentDescription = accessibilityLabel }
            .graphicsLayer { alpha = halfAlpha }
            .clip(PillHalfShape)
            .background(bgColor)
            .drawBehind {
                if (glowStrength > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.22f * glowStrength),
                                Color.Transparent,
                            ),
                            center = Offset(
                                x = if (mirrorLayout) size.width * 0.75f else size.width * 0.25f,
                                y = size.height / 2f,
                            ),
                            radius = size.maxDimension * 0.72f,
                        ),
                    )
                }
            }
            .border(
                width = 1.25.dp,
                color = borderColor,
                shape = PillHalfShape,
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (!mirrorLayout) {
                PieceView(
                    player = player,
                    modifier = Modifier.size(20.dp),
                    isHighlighted = isHighlighted,
                    strokeWidthFraction = 0.23f,
                    showDepth = false,
                    showGlow = isHighlighted,
                )
                PieceReservePips(
                    phase = phase,
                    remainingPieces = remainingPieces,
                    accent = accent,
                    isActive = isHighlighted,
                )
                ScoreDigit(
                    score = score,
                    color = scoreColor,
                    playerName = player.name,
                )
            } else {
                ScoreDigit(
                    score = score,
                    color = scoreColor,
                    playerName = player.name,
                )
                PieceReservePips(
                    phase = phase,
                    remainingPieces = remainingPieces,
                    accent = accent,
                    isActive = isHighlighted,
                )
                PieceView(
                    player = player,
                    modifier = Modifier.size(20.dp),
                    isHighlighted = isHighlighted,
                    strokeWidthFraction = 0.23f,
                    showDepth = false,
                    showGlow = isHighlighted,
                )
            }
        }
    }
}

@Composable
private fun ScoreDigit(
    score: Int,
    color: Color,
    playerName: String,
) {
    AnimatedContent(
        targetState = score,
        transitionSpec = {
            (slideInVertically { it / 2 } + fadeIn(tween(190))) togetherWith
                (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
        },
        label = "scoreDigit_$playerName",
    ) { animatedScore ->
        Text(
            text = animatedScore.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = color,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun PieceReservePips(
    phase: GamePhase,
    remainingPieces: Int,
    accent: Color,
    isActive: Boolean,
) {
    val placedCount = (GameState.MAX_PIECES_PER_PLAYER - remainingPieces)
        .coerceIn(0, GameState.MAX_PIECES_PER_PLAYER)

    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(GameState.MAX_PIECES_PER_PLAYER) { index ->
            val isFilled = when (phase) {
                GamePhase.PLACEMENT -> index < remainingPieces
                GamePhase.MOVEMENT -> index < placedCount
            }
            val dotColor = when {
                phase == GamePhase.PLACEMENT && isFilled -> accent
                phase == GamePhase.MOVEMENT && isFilled -> accent.copy(alpha = if (isActive) 0.72f else 0.45f)
                else -> CellWellTop.copy(alpha = 0.85f)
            }
            val borderColor = when {
                isFilled -> Color.White.copy(alpha = 0.30f)
                else -> SubtleOutline.copy(alpha = 0.85f)
            }

            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(width = 0.8.dp, color = borderColor, shape = CircleShape),
            )
        }
    }
}
