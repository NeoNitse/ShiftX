package com.sv.shiftxo.presentation.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.deepColor
import com.sv.shiftxo.presentation.ui.theme.highlightColor
import com.sv.shiftxo.presentation.ui.theme.shadeColor

@Composable
fun PieceView(
    player: Player,
    modifier: Modifier = Modifier,
    liftFraction: Float = 0f,
    isHighlighted: Boolean = false,
    strokeWidthFraction: Float = 0.20f,
    showDepth: Boolean = true,
    showGlow: Boolean = true,
) {
    val accent = player.accentColor()
    val highlight = player.highlightColor()
    val shade = player.shadeColor()
    val deep = player.deepColor()
    val clampedLift = liftFraction.coerceIn(0f, 1f)

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 0f) return@Canvas

        val strokePx = (minDim * strokeWidthFraction).coerceAtLeast(2.2f)
        val inset = if (showDepth) strokePx * 1.15f else strokePx * 0.85f

        val bodyBrush = Brush.linearGradient(
            colors = listOf(highlight, accent, shade),
            start = Offset(inset * 0.6f, inset * 0.6f),
            end = Offset(size.width - inset * 0.5f, size.height - inset * 0.5f),
        )

        val haloAlpha = when {
            isHighlighted -> 0.26f + 0.10f * clampedLift
            clampedLift > 0.01f -> 0.14f + 0.18f * clampedLift
            else -> 0.12f
        }

        when (player) {
            Player.X -> drawTactileX(
                inset = inset,
                strokePx = strokePx,
                lift = clampedLift,
                accent = accent,
                deep = deep,
                bodyBrush = bodyBrush,
                haloAlpha = haloAlpha,
                showDepth = showDepth,
                showGlow = showGlow,
            )

            Player.O -> drawTactileO(
                inset = inset,
                strokePx = strokePx,
                lift = clampedLift,
                accent = accent,
                deep = deep,
                bodyBrush = bodyBrush,
                haloAlpha = haloAlpha,
                showDepth = showDepth,
                showGlow = showGlow,
            )
        }
    }
}

private fun DrawScope.drawTactileX(
    inset: Float,
    strokePx: Float,
    lift: Float,
    accent: Color,
    deep: Color,
    bodyBrush: Brush,
    haloAlpha: Float,
    showDepth: Boolean,
    showGlow: Boolean,
) {
    val p1Start = Offset(inset, inset)
    val p1End = Offset(size.width - inset, size.height - inset)
    val p2Start = Offset(size.width - inset, inset)
    val p2End = Offset(inset, size.height - inset)

    // 1. Soft luminous ambient halo
    if (showGlow) {
        val glowWidth = strokePx * (1.85f + 0.35f * lift)
        drawLine(
            color = accent.copy(alpha = haloAlpha),
            start = p1Start,
            end = p1End,
            strokeWidth = glowWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accent.copy(alpha = haloAlpha),
            start = p2Start,
            end = p2End,
            strokeWidth = glowWidth,
            cap = StrokeCap.Round,
        )
    }

    // 2. Projected cast shadow (shifts lower and softer when lifted)
    if (showDepth) {
        val shadowShift = Offset(
            x = strokePx * (0.06f + 0.08f * lift),
            y = strokePx * (0.26f + 0.44f * lift),
        )
        val penumbraWidth = strokePx * (1.28f + 0.24f * lift)
        val penumbraAlpha = 0.20f + 0.06f * lift
        val coreAlpha = 0.38f - 0.12f * lift

        drawLine(
            color = Color.Black.copy(alpha = penumbraAlpha),
            start = p1Start + shadowShift,
            end = p1End + shadowShift,
            strokeWidth = penumbraWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = penumbraAlpha),
            start = p2Start + shadowShift,
            end = p2End + shadowShift,
            strokeWidth = penumbraWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = coreAlpha),
            start = p1Start + shadowShift,
            end = p1End + shadowShift,
            strokeWidth = strokePx * 1.02f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = coreAlpha),
            start = p2Start + shadowShift,
            end = p2End + shadowShift,
            strokeWidth = strokePx * 1.02f,
            cap = StrokeCap.Round,
        )

        // 3. Molded 3D base thickness rim
        val bevelShift = Offset(0f, strokePx * 0.13f)
        drawLine(
            color = deep,
            start = p1Start + bevelShift,
            end = p1End + bevelShift,
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = deep,
            start = p2Start + bevelShift,
            end = p2End + bevelShift,
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
    }

    // 4. Main sculpted rounded body
    drawLine(
        brush = bodyBrush,
        start = p1Start,
        end = p1End,
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
    )
    drawLine(
        brush = bodyBrush,
        start = p2Start,
        end = p2End,
        strokeWidth = strokePx,
        cap = StrokeCap.Round,
    )

    // 5. Subtle top-left specular highlight
    if (showDepth) {
        val specShift = Offset(-strokePx * 0.14f, -strokePx * 0.16f)
        val specStroke = strokePx * 0.24f
        val specBrush1 = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.56f), Color.Transparent),
            start = p1Start + specShift,
            end = Offset(size.width * 0.62f, size.height * 0.62f),
        )
        val specBrush2 = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
            start = p2Start + specShift,
            end = Offset(size.width * 0.36f, size.height * 0.64f),
        )
        drawLine(
            brush = specBrush1,
            start = p1Start + specShift,
            end = Offset(
                x = p1Start.x + (p1End.x - p1Start.x) * 0.68f,
                y = p1Start.y + (p1End.y - p1Start.y) * 0.68f,
            ) + specShift,
            strokeWidth = specStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            brush = specBrush2,
            start = p2Start + specShift,
            end = Offset(
                x = p2Start.x + (p2End.x - p2Start.x) * 0.52f,
                y = p2Start.y + (p2End.y - p2Start.y) * 0.52f,
            ) + specShift,
            strokeWidth = specStroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawTactileO(
    inset: Float,
    strokePx: Float,
    lift: Float,
    accent: Color,
    deep: Color,
    bodyBrush: Brush,
    haloAlpha: Float,
    showDepth: Boolean,
    showGlow: Boolean,
) {
    val radius = ((size.minDimension / 2f) - inset).coerceAtLeast(1f)
    val center = Offset(size.width / 2f, size.height / 2f)

    // 1. Soft luminous ambient halo
    if (showGlow) {
        drawCircle(
            color = accent.copy(alpha = haloAlpha),
            radius = radius,
            center = center,
            style = Stroke(width = strokePx * (1.85f + 0.35f * lift), cap = StrokeCap.Round),
        )
    }

    // 2. Projected cast shadow (shifts lower and softer when lifted)
    if (showDepth) {
        val shadowCenter = center + Offset(
            x = strokePx * (0.06f + 0.08f * lift),
            y = strokePx * (0.26f + 0.44f * lift),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.20f + 0.06f * lift),
            radius = radius,
            center = shadowCenter,
            style = Stroke(width = strokePx * (1.28f + 0.24f * lift)),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.38f - 0.12f * lift),
            radius = radius,
            center = shadowCenter,
            style = Stroke(width = strokePx * 1.02f),
        )

        // 3. Molded 3D base thickness rim
        drawCircle(
            color = deep,
            radius = radius,
            center = center + Offset(0f, strokePx * 0.13f),
            style = Stroke(width = strokePx),
        )
    }

    // 4. Main sculpted rounded torus body
    drawCircle(
        brush = bodyBrush,
        radius = radius,
        center = center,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
    )

    // 5. Subtle upper-left specular crescent highlight
    if (showDepth) {
        val specRadius = (radius + strokePx * 0.14f).coerceAtLeast(1f)
        val topLeft = Offset(center.x - specRadius, center.y - specRadius)
        val arcSize = Size(specRadius * 2f, specRadius * 2f)
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.58f), Color.Transparent),
                start = Offset(center.x - specRadius, center.y - specRadius),
                end = Offset(center.x + specRadius * 0.4f, center.y + specRadius * 0.35f),
            ),
            startAngle = 192f,
            sweepAngle = 108f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx * 0.23f, cap = StrokeCap.Round),
        )
    }
}
