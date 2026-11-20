package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.ui.theme.accentColor

@Composable
fun PieceView(
    player: Player,
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    strokeWidthFraction: Float = 0.16f,
    showGlow: Boolean = true,
) {
    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pieceScale",
    )

    val strokeColor = player.accentColor()
    val glowAlpha = if (isHighlighted) 0.30f else 0.16f

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        val minDim = size.minDimension
        val strokePx = (minDim * strokeWidthFraction).coerceAtLeast(2f)
        val glowStrokePx = strokePx * 1.9f
        val inset = strokePx * 0.95f

        when (player) {
            Player.X -> {
                val topLeft = Offset(inset, inset)
                val bottomRight = Offset(size.width - inset, size.height - inset)
                val topRight = Offset(size.width - inset, inset)
                val bottomLeft = Offset(inset, size.height - inset)

                if (showGlow) {
                    drawLine(
                        color = strokeColor.copy(alpha = glowAlpha),
                        start = topLeft,
                        end = bottomRight,
                        strokeWidth = glowStrokePx,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = strokeColor.copy(alpha = glowAlpha),
                        start = topRight,
                        end = bottomLeft,
                        strokeWidth = glowStrokePx,
                        cap = StrokeCap.Round,
                    )
                }

                drawLine(
                    color = strokeColor,
                    start = topLeft,
                    end = bottomRight,
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = strokeColor,
                    start = topRight,
                    end = bottomLeft,
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }

            Player.O -> {
                val radius = ((minDim / 2f) - inset).coerceAtLeast(1f)
                val center = Offset(size.width / 2f, size.height / 2f)

                if (showGlow) {
                    drawCircle(
                        color = strokeColor.copy(alpha = glowAlpha),
                        radius = radius,
                        center = center,
                        style = Stroke(width = glowStrokePx, cap = StrokeCap.Round),
                    )
                }

                drawCircle(
                    color = strokeColor,
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
    }
}
