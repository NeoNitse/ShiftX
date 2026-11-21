package com.sv.shiftxo.presentation.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.highlightColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

private const val PARTICLE_DURATION_SEC = 1.32f
private const val TOTAL_PARTICLES = 42

private data class VictoryParticle(
    val originX: Float,
    val originY: Float,
    val vx: Float,
    val vy: Float,
    val radiusPx: Float,
    val drag: Float,
    val lifeDuration: Float,
    val isSpark: Boolean,
    val color: Color,
)

@Composable
fun VictoryParticlesOverlay(
    winner: Player,
    winningCenters: List<Offset>,
    cellSizePx: Float,
    modifier: Modifier = Modifier,
    playKey: Int = 0,
) {
    if (winningCenters.size < 3) return

    val isPreview = LocalInspectionMode.current
    val density = LocalDensity.current
    val accent = winner.accentColor()
    val highlight = winner.highlightColor()

    val gravityPx = remember(cellSizePx) { cellSizePx * 2.15f }

    // Pre-allocate all ~42 particles once when victory triggers (zero allocations in onDraw)
    val particles = remember(winner, winningCenters, cellSizePx) {
        val baseMinRadiusPx = with(density) { 2.2.dp.toPx() }
        val radiusStepPx = with(density) { 0.85.dp.toPx() }

        // 5 spawn anchors along the 3 winning cells & their midpoints for an even burst
        val c0 = winningCenters[0]
        val c1 = winningCenters[1]
        val c2 = winningCenters[2]
        val anchors = arrayOf(
            c0,
            Offset((c0.x + c1.x) * 0.5f, (c0.y + c1.y) * 0.5f),
            c1,
            Offset((c1.x + c2.x) * 0.5f, (c1.y + c2.y) * 0.5f),
            c2,
        )

        List(TOTAL_PARTICLES) { i ->
            val anchor = anchors[i % anchors.size]
            val seed = (i * 73 + 19) % 97
            val angle = ((2.0 * PI * i) / TOTAL_PARTICLES) + (seed % 11) * 0.09
            val speed = cellSizePx * (1.55f + (seed % 13) * 0.14f)
            val vx = (cos(angle) * speed).toFloat()
            val vy = (sin(angle) * speed - cellSizePx * 0.45f).toFloat()
            val radiusPx = baseMinRadiusPx + (i % 4) * radiusStepPx
            val drag = 1.9f + (i % 5) * 0.28f
            val life = PARTICLE_DURATION_SEC * (0.76f + (seed % 7) * 0.04f)
            val isSpark = (i % 3 == 0)
            val color = when (i % 4) {
                0 -> Color.White
                1 -> highlight
                else -> accent
            }

            VictoryParticle(
                originX = anchor.x,
                originY = anchor.y,
                vx = vx,
                vy = vy,
                radiusPx = radiusPx,
                drag = drag,
                lifeDuration = life,
                isSpark = isSpark,
                color = color,
            )
        }
    }

    // State read strictly inside Canvas onDraw (zero recompositions per frame at 120 FPS)
    val elapsedSecState = remember(winner, winningCenters, playKey) {
        mutableFloatStateOf(if (isPreview) 0.30f else 0f)
    }

    LaunchedEffect(winner, winningCenters, playKey) {
        if (isPreview) return@LaunchedEffect
        elapsedSecState.floatValue = 0f
        delay(45L)
        val startNanos = withFrameNanos { it }
        while (isActive) {
            val frameSec = withFrameNanos { now ->
                ((now - startNanos) / 1_000_000_000f).coerceAtLeast(0f)
            }
            elapsedSecState.floatValue = frameSec
            if (frameSec >= PARTICLE_DURATION_SEC) break
        }
    }

    Canvas(modifier = modifier) {
        val t = elapsedSecState.floatValue
        if (t <= 0.001f || t >= PARTICLE_DURATION_SEC) return@Canvas

        for (i in particles.indices) {
            val p = particles[i]
            if (t >= p.lifeDuration) continue

            val normT = (t / p.lifeDuration).coerceIn(0f, 1f)
            val fadeIn = (t / 0.045f).coerceIn(0f, 1f)
            val fadeOut = (1f - normT) * (1f - normT)
            val alpha = (fadeIn * fadeOut).coerceIn(0f, 1f)
            if (alpha <= 0.005f) continue

            // Closed-form exponential air drag + light gravity (zero per-frame allocations)
            val dragFactor = ((1.0 - exp((-p.drag * t).toDouble())) / p.drag).toFloat()
            val x = p.originX + p.vx * dragFactor
            val y = p.originY + p.vy * dragFactor + 0.5f * gravityPx * t * t
            val scale = 1f - normT * 0.48f
            val r = p.radiusPx * scale

            if (p.isSpark) {
                val arm = r * 2.05f
                val strokeW = (r * 0.65f).coerceAtLeast(1.2f)
                drawLine(
                    color = p.color.copy(alpha = alpha * 0.92f),
                    start = Offset(x - arm, y),
                    end = Offset(x + arm, y),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = p.color.copy(alpha = alpha * 0.92f),
                    start = Offset(x, y - arm),
                    end = Offset(x, y + arm),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha * 0.75f),
                    radius = r * 0.55f,
                    center = Offset(x, y),
                )
            } else {
                drawCircle(
                    color = p.color.copy(alpha = alpha * 0.28f),
                    radius = r * 2.15f,
                    center = Offset(x, y),
                )
                drawCircle(
                    color = p.color.copy(alpha = alpha),
                    radius = r,
                    center = Offset(x, y),
                )
            }
        }
    }
}
