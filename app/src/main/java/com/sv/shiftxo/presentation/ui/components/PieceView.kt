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
import androidx.compose.ui.graphics.lerp
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.deepColor
import com.sv.shiftxo.presentation.ui.theme.highlightColor
import com.sv.shiftxo.presentation.ui.theme.shadeColor

@Composable
fun PieceView(
    player: Player,
    modifier: Modifier = Modifier,
    liftProvider: () -> Float = { 0f },
    readyPulseProvider: () -> Float = { 0f },
    isHighlighted: Boolean = false,
    strokeWidthFraction: Float = 0.20f,
    showDepth: Boolean = true,
) {
    val accent = player.accentColor()
    val highlight = player.highlightColor()
    val shade = player.shadeColor()
    val deep = player.deepColor()

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 0f) return@Canvas

        val lift = liftProvider().coerceIn(0f, 1f)
        val readyPulse = readyPulseProvider().coerceIn(0f, 1f)
        val strokePx = (minDim * strokeWidthFraction).coerceAtLeast(2.2f)
        val inset = if (showDepth) strokePx * 1.15f else strokePx * 0.85f

        val bodyBrush = Brush.linearGradient(
            colors = listOf(highlight, accent, shade),
            start = Offset(inset * 0.55f, inset * 0.55f),
            end = Offset(size.width - inset * 0.45f, size.height - inset * 0.45f),
        )

        val emissiveCoreColor = lerp(highlight, Color.White, 0.44f + 0.22f * lift + 0.14f * readyPulse)
        val coreAlpha = (
            0.34f +
                (if (isHighlighted) 0.14f else 0f) +
                0.24f * lift +
                0.18f * readyPulse
            ).coerceIn(0f, 0.84f)

        // Subtle soft diffused shadow puddle directly beneath a lifted piece
        if (showDepth && lift > 0.01f) {
            val puddleCenter = Offset(
                x = size.width / 2f + strokePx * 0.06f * lift,
                y = size.height / 2f + strokePx * (0.42f + 0.34f * lift),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.36f * lift),
                        Color.Black.copy(alpha = 0.12f * lift),
                        Color.Transparent,
                    ),
                    center = puddleCenter,
                    radius = minDim * (0.44f + 0.06f * lift),
                ),
                center = puddleCenter,
                radius = minDim * (0.44f + 0.06f * lift),
            )
        }

        when (player) {
            Player.X -> drawTactileX(
                inset = inset,
                strokePx = strokePx,
                lift = lift,
                deep = deep,
                bodyBrush = bodyBrush,
                emissiveCoreColor = emissiveCoreColor,
                coreAlpha = coreAlpha,
                showDepth = showDepth,
            )

            Player.O -> drawTactileO(
                inset = inset,
                strokePx = strokePx,
                lift = lift,
                deep = deep,
                bodyBrush = bodyBrush,
                emissiveCoreColor = emissiveCoreColor,
                coreAlpha = coreAlpha,
                showDepth = showDepth,
            )
        }
    }
}

private fun DrawScope.drawTactileX(
    inset: Float,
    strokePx: Float,
    lift: Float,
    deep: Color,
    bodyBrush: Brush,
    emissiveCoreColor: Color,
    coreAlpha: Float,
    showDepth: Boolean,
) {
    val p1Start = Offset(inset, inset)
    val p1End = Offset(size.width - inset, size.height - inset)
    val p2Start = Offset(size.width - inset, inset)
    val p2End = Offset(inset, size.height - inset)

    // 1. Clean projected cast shadow (shifts downward & softens smoothly as piece lifts)
    if (showDepth) {
        val shadowShift = Offset(
            x = strokePx * (0.05f + 0.07f * lift),
            y = strokePx * (0.24f + 0.42f * lift),
        )
        val softShadowWidth = strokePx * (1.22f + 0.24f * lift)
        val softShadowAlpha = 0.18f + 0.06f * lift
        val coreShadowAlpha = 0.38f - 0.14f * lift

        drawLine(
            color = Color.Black.copy(alpha = softShadowAlpha),
            start = p1Start + shadowShift,
            end = p1End + shadowShift,
            strokeWidth = softShadowWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = softShadowAlpha),
            start = p2Start + shadowShift,
            end = p2End + shadowShift,
            strokeWidth = softShadowWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = coreShadowAlpha),
            start = p1Start + shadowShift,
            end = p1End + shadowShift,
            strokeWidth = strokePx * 1.01f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = coreShadowAlpha),
            start = p2Start + shadowShift,
            end = p2End + shadowShift,
            strokeWidth = strokePx * 1.01f,
            cap = StrokeCap.Round,
        )

        // 2. Molded 3D base bevel thickness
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

    // 3. Sculpted rounded body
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

    // 4. Contained internal luminous sheen + crisp top-left specular edge
    if (showDepth) {
        val coreWidth = strokePx * 0.30f
        drawLine(
            color = emissiveCoreColor.copy(alpha = coreAlpha),
            start = p1Start,
            end = p1End,
            strokeWidth = coreWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = emissiveCoreColor.copy(alpha = coreAlpha),
            start = p2Start,
            end = p2End,
            strokeWidth = coreWidth,
            cap = StrokeCap.Round,
        )

        val specShift = Offset(-strokePx * 0.16f, -strokePx * 0.18f)
        val specStroke = strokePx * 0.17f
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                start = p1Start + specShift,
                end = Offset(size.width * 0.65f, size.height * 0.65f),
            ),
            start = p1Start + specShift,
            end = Offset(
                x = p1Start.x + (p1End.x - p1Start.x) * 0.66f,
                y = p1Start.y + (p1End.y - p1Start.y) * 0.66f,
            ) + specShift,
            strokeWidth = specStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.56f), Color.Transparent),
                start = p2Start + specShift,
                end = Offset(size.width * 0.35f, size.height * 0.65f),
            ),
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
    deep: Color,
    bodyBrush: Brush,
    emissiveCoreColor: Color,
    coreAlpha: Float,
    showDepth: Boolean,
) {
    val radius = ((size.minDimension / 2f) - inset).coerceAtLeast(1f)
    val center = Offset(size.width / 2f, size.height / 2f)

    // 1. Clean projected cast shadow (shifts downward & softens smoothly as piece lifts)
    if (showDepth) {
        val shadowCenter = center + Offset(
            x = strokePx * (0.05f + 0.07f * lift),
            y = strokePx * (0.24f + 0.42f * lift),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.18f + 0.06f * lift),
            radius = radius,
            center = shadowCenter,
            style = Stroke(width = strokePx * (1.22f + 0.24f * lift)),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.38f - 0.14f * lift),
            radius = radius,
            center = shadowCenter,
            style = Stroke(width = strokePx * 1.01f),
        )

        // 2. Molded 3D base bevel thickness
        drawCircle(
            color = deep,
            radius = radius,
            center = center + Offset(0f, strokePx * 0.13f),
            style = Stroke(width = strokePx),
        )
    }

    // 3. Sculpted rounded torus body
    drawCircle(
        brush = bodyBrush,
        radius = radius,
        center = center,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
    )

    // 4. Contained internal luminous sheen + crisp top-left specular crescent
    if (showDepth) {
        drawCircle(
            color = emissiveCoreColor.copy(alpha = coreAlpha),
            radius = radius,
            center = center,
            style = Stroke(width = strokePx * 0.30f, cap = StrokeCap.Round),
        )

        val specRadius = (radius + strokePx * 0.15f).coerceAtLeast(1f)
        val topLeft = Offset(center.x - specRadius, center.y - specRadius)
        val arcSize = Size(specRadius * 2f, specRadius * 2f)
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.74f), Color.Transparent),
                start = Offset(center.x - specRadius, center.y - specRadius),
                end = Offset(center.x + specRadius * 0.45f, center.y + specRadius * 0.35f),
            ),
            startAngle = 190f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx * 0.17f, cap = StrokeCap.Round),
        )
    }
}
