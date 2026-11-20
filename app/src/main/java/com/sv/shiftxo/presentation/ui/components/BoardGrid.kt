package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.ui.theme.BoardRimBorder
import com.sv.shiftxo.presentation.ui.theme.BoardSurface
import com.sv.shiftxo.presentation.ui.theme.CellBorder
import com.sv.shiftxo.presentation.ui.theme.CellSurface
import com.sv.shiftxo.presentation.ui.theme.CellSurfaceHighlight
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor

@Composable
fun BoardGrid(
    gameState: GameState,
    onCellTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val boardBorderColor by animateColorAsState(
        targetValue = gameState.winner?.accentColor()?.copy(alpha = 0.55f) ?: BoardRimBorder,
        animationSpec = tween(durationMillis = 280),
        label = "boardBorderColor",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = RoundedCornerShape(28.dp),
        color = BoardSurface,
        border = BorderStroke(1.5.dp, boardBorderColor),
        shadowElevation = 10.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (row in 0 until 3) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (col in 0 until 3) {
                        val index = row * 3 + col
                        val occupant = gameState.board[index]
                        val isWinningCell = index in gameState.winningLine
                        val isSelected = !gameState.isGameOver &&
                            gameState.phase == GamePhase.MOVEMENT &&
                            gameState.selectedCellIndex == index
                        val isAvailableTarget = !gameState.isGameOver &&
                            gameState.phase == GamePhase.MOVEMENT &&
                            gameState.selectedCellIndex != null &&
                            occupant == null
                        val isDimmed = gameState.isGameOver && !isWinningCell

                        val isInteractiveTap = !gameState.isGameOver && when (gameState.phase) {
                            GamePhase.PLACEMENT -> occupant == null
                            GamePhase.MOVEMENT -> occupant == gameState.currentPlayer || isAvailableTarget
                        }

                        BoardCell(
                            index = index,
                            occupant = occupant,
                            currentPlayer = gameState.currentPlayer,
                            winner = gameState.winner,
                            isSelected = isSelected,
                            isAvailableTarget = isAvailableTarget,
                            isWinningCell = isWinningCell,
                            isDimmed = isDimmed,
                            onClick = {
                                if (isInteractiveTap) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onCellTap(index)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoardCell(
    index: Int,
    occupant: Player?,
    currentPlayer: Player,
    winner: Player?,
    isSelected: Boolean,
    isAvailableTarget: Boolean,
    isWinningCell: Boolean,
    isDimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeAccent = currentPlayer.accentColor()
    val winnerAccent = winner?.accentColor() ?: activeAccent

    val targetBackground = when {
        isWinningCell && winner != null -> winner.containerColor()
        isSelected -> currentPlayer.containerColor()
        isAvailableTarget -> CellSurfaceHighlight
        else -> CellSurface
    }

    val targetBorder = when {
        isWinningCell -> winnerAccent
        isSelected -> activeAccent
        isAvailableTarget -> activeAccent.copy(alpha = 0.48f)
        else -> CellBorder
    }

    val borderWidth = when {
        isWinningCell || isSelected -> 2.25.dp
        isAvailableTarget -> 1.5.dp
        else -> 1.dp
    }

    val backgroundColor by animateColorAsState(
        targetValue = targetBackground,
        animationSpec = tween(durationMillis = 180),
        label = "cellBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = 180),
        label = "cellBorder",
    )
    val cellScale by animateFloatAsState(
        targetValue = if (isSelected || isWinningCell) 1.035f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "cellScale",
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.42f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "cellAlpha",
    )

    val cellDescription = buildString {
        append("Casilla ${index + 1}, ")
        when {
            occupant != null -> append("ficha ${occupant.name}")
            isAvailableTarget -> append("disponible para mover")
            else -> append("vacía")
        }
        if (isSelected) append(", seleccionada")
        if (isWinningCell) append(", línea ganadora")
    }

    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = cellScale
                scaleY = cellScale
            }
            .semantics {
                contentDescription = cellDescription
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        shape = RoundedCornerShape(18.dp),
        color = backgroundColor,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (isSelected || isWinningCell) 6.dp else 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(contentAlpha),
            contentAlignment = Alignment.Center,
        ) {
            if (occupant != null) {
                PieceView(
                    player = occupant,
                    isHighlighted = isSelected || isWinningCell,
                    modifier = Modifier.fillMaxSize(0.66f),
                )
            } else if (isAvailableTarget) {
                AvailableTargetIndicator(
                    color = activeAccent,
                    modifier = Modifier.fillMaxSize(0.32f),
                )
            }
        }
    }
}

@Composable
private fun AvailableTargetIndicator(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        drawCircle(
            color = color.copy(alpha = 0.20f),
            radius = radius,
        )
        drawCircle(
            color = color.copy(alpha = 0.72f),
            radius = radius * 0.44f,
        )
    }
}
