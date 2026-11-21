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
    val emissiveCoreColor = lerp(highlight, Color.White, 0.45f + 0.25f * clampedLift)

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 0f) return@Canvas

        val strokePx = (minDim * strokeWidthFraction).coerceAtLeast(2.2f)
        val inset = if (showDepth) strokePx * 1.25f else strokePx * 0.85f

        val bodyBrush = Brush.linearGradient(
            colors = listOf(highlight, accent, shade),
            start = Offset(inset * 0.55f, inset * 0.55f),
            end = Offset(size.width - inset * 0.45f, size.height - inset * 0.45f),
        )

        val highlightBoost = if (isHighlighted) 0.10f else 0f
        val outerBloomAlpha = (0.07f + 0.14f * clampedLift + highlightBoost * 0.7f).coerceIn(0f, 0.40f)
        val innerBloomAlpha = (0.14f + 0.18f * clampedLift + highlightBoost).coerceIn(0f, 0.52f)
        val coreAlpha = (0.42f + 0.32f * clampedLift + highlightBoost * 1.4f).coerceIn(0f, 0.92f)

        when (player) {
            Player.X -> drawEmissiveTactileX(
                inset = inset,
                strokePx = strokePx,
                lift = clampedLift,
                accent = accent,
                deep = deep,
                bodyBrush = bodyBrush,
                emissiveCoreColor = emissiveCoreColor,
                outerBloomAlpha = outerBloomAlpha,
                innerBloomAlpha = innerBloomAlpha,
                coreAlpha = coreAlpha,
                showDepth = showDepth,
                showGlow = showGlow,
            )

            Player.O -> drawEmissiveTactileO(
                inset = inset,
                strokePx = strokePx,
                lift = clampedLift,
                accent = accent,
                deep = deep,
                bodyBrush = bodyBrush,
                emissiveCoreColor = emissiveCoreColor,
                outerBloomAlpha = outerBloomAlpha,
                innerBloomAlpha = innerBloomAlpha,
                coreAlpha = coreAlpha,
                showDepth = showDepth,
                showGlow = showGlow,
            )
        }
    }
}

private fun DrawScope.drawEmissiveTactileX(
    inset: Float,
    strokePx: Float,
    lift: Float,
    accent: Color,
    deep: Color,
    bodyBrush: Brush,
    emissiveCoreColor: Color,
    outerBloomAlpha: Float,
    innerBloomAlpha: Float,
    coreAlpha: Float,
    showDepth: Boolean,
    showGlow: Boolean,
) {
    val p1Start = Offset(inset, inset)
    val p1End = Offset(size.width - inset, size.height - inset)
    val p2Start = Offset(size.width - inset, inset)
    val p2End = Offset(inset, size.height - inset)

    // 1. Multi-layered soft bloom (intensifies strongly when lifted/selected)
    if (showGlow) {
        val outerBloomWidth = strokePx * (2.55f + 0.65f * lift)
        drawLine(
            color = accent.copy(alpha = outerBloomAlpha),
            start = p1Start,
            end = p1End,
            strokeWidth = outerBloomWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accent.copy(alpha = outerBloomAlpha),
            start = p2Start,
            end = p2End,
            strokeWidth = outerBloomWidth,
            cap = StrokeCap.Round,
        )

        val midBloomWidth = strokePx * (1.72f + 0.32f * lift)
        drawLine(
            color = accent.copy(alpha = innerBloomAlpha),
            start = p1Start,
            end = p1End,
            strokeWidth = midBloomWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accent.copy(alpha = innerBloomAlpha),
            start = p2Start,
            end = p2End,
            strokeWidth = midBloomWidth,
            cap = StrokeCap.Round,
        )
    }

    // 2. Projected cast shadow (shifts lower and widens when lifted)
    if (showDepth) {
        val shadowShift = Offset(
            x = strokePx * (0.06f + 0.09f * lift),
            y = strokePx * (0.26f + 0.48f * lift),
        )
        val penumbraWidth = strokePx * (1.30f + 0.28f * lift)
        val penumbraAlpha = 0.20f + 0.06f * lift
        val coreShadowAlpha = 0.40f - 0.12f * lift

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
            color = Color.Black.copy(alpha = coreShadowAlpha),
            start = p1Start + shadowShift,
            end = p1End + shadowShift,
            strokeWidth = strokePx * 1.02f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.Black.copy(alpha = coreShadowAlpha),
            start = p2Start + shadowShift,
            end = p2End + shadowShift,
            strokeWidth = strokePx * 1.02f,
            cap = StrokeCap.Round,
        )

        // 3. Molded 3D base bevel rim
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

    // 5. Emissive inner luminous core
    if (showDepth) {
        val coreWidth = strokePx * 0.34f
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

        // 6. Crisp top-left specular edge highlight
        val specShift = Offset(-strokePx * 0.16f, -strokePx * 0.18f)
        val specStroke = strokePx * 0.18f
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.78f), Color.Transparent),
                start = p1Start + specShift,
                end = Offset(size.width * 0.65f, size.height * 0.65f),
            ),
            start = p1Start + specShift,
            end = Offset(
                x = p1Start.x + (p1End.x - p1Start.x) * 0.68f,
                y = p1Start.y + (p1End.y - p1Start.y) * 0.68f,
            ) + specShift,
            strokeWidth = specStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.60f), Color.Transparent),
                start = p2Start + specShift,
                end = Offset(size.width * 0.35f, size.height * 0.65f),
            ),
            start = p2Start + specShift,
            end = Offset(
                x = p2Start.x + (p2End.x - p2Start.x) * 0.54f,
                y = p2Start.y + (p2End.y - p2Start.y) * 0.54f,
            ) + specShift,
            strokeWidth = specStroke,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawEmissiveTactileO(
    inset: Float,
    strokePx: Float,
    lift: Float,
    accent: Color,
    deep: Color,
    bodyBrush: Brush,
    emissiveCoreColor: Color,
    outerBloomAlpha: Float,
    innerBloomAlpha: Float,
    coreAlpha: Float,
    showDepth: Boolean,
    showGlow: Boolean,
) {
    val radius = ((size.minDimension / 2f) - inset).coerceAtLeast(1f)
    val center = Offset(size.width / 2f, size.height / 2f)

    // 1. Multi-layered soft bloom (intensifies strongly when lifted/selected)
    if (showGlow) {
        drawCircle(
            color = accent.copy(alpha = outerBloomAlpha),
            radius = radius,
            center = center,
            style = Stroke(width = strokePx * (2.55f + 0.65f * lift), cap = StrokeCap.Round),
        )
        drawCircle(
            color = accent.copy(alpha = innerBloomAlpha),
            radius = radius,
            center = center,
            style = Stroke(width = strokePx * (1.72f + 0.32f * lift), cap = StrokeCap.Round),
        )
    }

    // 2. Projected cast shadow (shifts lower and widens when lifted)
    if (showDepth) {
        val shadowCenter = center + Offset(
            x = strokePx * (0.06f + 0.09f * lift),
            y = strokePx * (0.26f + 0.48f * lift),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.20f + 0.06f * lift),
            radius = radius,
            center = shadowCenter,
            style = Stroke(width = strokePx * (1.30f + 0.28f * lift)),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.40f - 0.12f * lift),
            radius = radius,
            center = shadowCenter,
            style = Stroke(width = strokePx * 1.02f),
        )

        // 3. Molded 3D base bevel rim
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

    // 5. Emissive inner luminous core
    if (showDepth) {
        drawCircle(
            color = emissiveCoreColor.copy(alpha = coreAlpha),
            radius = radius,
            center = center,
            style = Stroke(width = strokePx * 0.32f, cap = StrokeCap.Round),
        )

        // 6. Crisp top-left specular crescent highlight
        val specRadius = (radius + strokePx * 0.16f).coerceAtLeast(1f)
        val topLeft = Offset(center.x - specRadius, center.y - specRadius)
        val arcSize = Size(specRadius * 2f, specRadius * 2f)
        drawArc(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.80f), Color.Transparent),
                start = Offset(center.x - specRadius, center.y - specRadius),
                end = Offset(center.x + specRadius * 0.45f, center.y + specRadius * 0.35f),
            ),
            startAngle = 190f,
            sweepAngle = 112f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx * 0.18f, cap = StrokeCap.Round),
        )
    }
}
