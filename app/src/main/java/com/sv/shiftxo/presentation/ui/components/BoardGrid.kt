package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.UiPiece
import com.sv.shiftxo.presentation.ui.theme.BoardRimHighlight
import com.sv.shiftxo.presentation.ui.theme.BoardRimShadow
import com.sv.shiftxo.presentation.ui.theme.BoardSurface
import com.sv.shiftxo.presentation.ui.theme.BoardSurfaceBottom
import com.sv.shiftxo.presentation.ui.theme.BoardSurfaceTop
import com.sv.shiftxo.presentation.ui.theme.CellBottomLipHighlight
import com.sv.shiftxo.presentation.ui.theme.CellWellBottom
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor
import com.sv.shiftxo.presentation.ui.theme.highlightColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val BoardCornerRadius = 30.dp
private val BoardInnerPadding = 14.dp
private val CellGap = 12.dp
private val CellCornerRadius = 18.dp

@Composable
fun BoardGrid(
    gameState: GameState,
    pieces: List<UiPiece>,
    onCellTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val boardShape = RoundedCornerShape(BoardCornerRadius)

    val winnerRimTint by animateColorAsState(
        targetValue = gameState.winner?.accentColor()?.copy(alpha = 0.62f) ?: BoardRimHighlight,
        animationSpec = tween(durationMillis = 320),
        label = "boardRimTint",
    )

    val boardFrameBrush = remember {
        Brush.verticalGradient(
            colors = listOf(BoardSurfaceTop, BoardSurface, BoardSurfaceBottom),
        )
    }

    val boardBorderBrush = Brush.verticalGradient(
        colors = listOf(winnerRimTint, BoardRimShadow),
    )

    val hasAvailableDestinations = !gameState.isGameOver &&
        gameState.phase == GamePhase.MOVEMENT &&
        gameState.selectedCellIndex != null

    val destinationPulse = if (hasAvailableDestinations) {
        rememberDestinationPulse()
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(
                elevation = 18.dp,
                shape = boardShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(boardShape)
            .background(boardFrameBrush)
            .border(width = 1.5.dp, brush = boardBorderBrush, shape = boardShape)
            .padding(BoardInnerPadding),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val gapPx = with(density) { CellGap.toPx() }
            val boardSpanPx = with(density) { minOf(maxWidth, maxHeight).toPx() }
            val cellSizePx = ((boardSpanPx - gapPx * 2f) / 3f).coerceAtLeast(1f)
            val cellSizeDp = with(density) { cellSizePx.toDp() }

            fun cellTopLeftPx(index: Int): Offset {
                val row = index / 3
                val col = index % 3
                return Offset(
                    x = col * (cellSizePx + gapPx),
                    y = row * (cellSizePx + gapPx),
                )
            }

            fun cellCenterPx(index: Int): Offset {
                val topLeft = cellTopLeftPx(index)
                return Offset(
                    x = topLeft.x + cellSizePx / 2f,
                    y = topLeft.y + cellSizePx / 2f,
                )
            }

            // LAYER 1: Tactile recessed 3x3 wells + interactive hit areas
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(CellGap),
            ) {
                for (row in 0 until 3) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CellGap),
                    ) {
                        for (col in 0 until 3) {
                            val index = row * 3 + col
                            val occupant = gameState.board[index]
                            val isWinningCell = index in gameState.winningLine
                            val isSelected = !gameState.isGameOver &&
                                gameState.phase == GamePhase.MOVEMENT &&
                                gameState.selectedCellIndex == index
                            val isAvailableTarget = hasAvailableDestinations && occupant == null

                            val isInteractiveTap = !gameState.isGameOver && when (gameState.phase) {
                                GamePhase.PLACEMENT -> occupant == null
                                GamePhase.MOVEMENT -> occupant == gameState.currentPlayer || isAvailableTarget
                            }

                            RecessedBoardWell(
                                index = index,
                                occupant = occupant,
                                currentPlayer = gameState.currentPlayer,
                                winner = gameState.winner,
                                isSelected = isSelected,
                                isAvailableTarget = isAvailableTarget,
                                isWinningCell = isWinningCell,
                                pulseFraction = destinationPulse,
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

            // LAYER 2: Animated tactile pieces tracked by stable UiPiece.id
            pieces.forEach { piece ->
                key(piece.id) {
                    val isSelected = !gameState.isGameOver &&
                        gameState.phase == GamePhase.MOVEMENT &&
                        gameState.selectedCellIndex == piece.cellIndex
                    val isWinningPiece = piece.cellIndex in gameState.winningLine
                    val isDimmed = gameState.isGameOver && !isWinningPiece

                    AnimatedBoardPiece(
                        piece = piece,
                        targetOffset = cellTopLeftPx(piece.cellIndex),
                        cellSizeDp = cellSizeDp,
                        isSelected = isSelected,
                        isWinningPiece = isWinningPiece,
                        isDimmed = isDimmed,
                    )
                }
            }

            // LAYER 3: Luminous winning beam & celebratory particle burst
            val winner = gameState.winner
            if (winner != null && gameState.winningLine.size == GameState.MAX_PIECES_PER_PLAYER) {
                WinCelebrationOverlay(
                    winner = winner,
                    winningCenters = gameState.winningLine.map(::cellCenterPx),
                    cellSizePx = cellSizePx,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f),
                )
            }
        }
    }
}

@Composable
private fun rememberDestinationPulse(): Float {
    val isPreview = LocalInspectionMode.current
    if (isPreview) return 0.72f

    val transition = rememberInfiniteTransition(label = "destinationPulseTransition")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "destinationPulseValue",
    )
    return pulse
}

@Composable
private fun RecessedBoardWell(
    index: Int,
    occupant: Player?,
    currentPlayer: Player,
    winner: Player?,
    isSelected: Boolean,
    isAvailableTarget: Boolean,
    isWinningCell: Boolean,
    pulseFraction: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val wellShape = RoundedCornerShape(CellCornerRadius)
    val activeAccent = currentPlayer.accentColor()
    val winnerAccent = winner?.accentColor() ?: activeAccent
    val interactionSource = remember { MutableInteractionSource() }

    val wellDescription = buildString {
        append("Casilla ${index + 1}, ")
        when {
            occupant != null -> append("ficha ${occupant.name}")
            isAvailableTarget -> append("disponible para mover")
            else -> append("vacía")
        }
        if (isSelected) append(", seleccionada")
        if (isWinningCell) append(", línea ganadora")
    }

    val selectedTintAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "wellSelectedAlpha",
    )

    val winningTintAlpha by animateFloatAsState(
        targetValue = if (isWinningCell) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "wellWinningAlpha",
    )

    Box(
        modifier = modifier
            .clip(wellShape)
            .semantics {
                contentDescription = wellDescription
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cornerPx = CellCornerRadius.toPx()
            val cornerRadius = CornerRadius(cornerPx, cornerPx)

            // Base recessed well gradient (darker near top lip, slightly lighter toward bottom wall)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(CellWellTop, CellWellBottom),
                ),
                cornerRadius = cornerRadius,
            )

            // Soft inner top shadow simulating a physically carved cavity
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.56f),
                        Color.Black.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.40f,
                ),
                cornerRadius = cornerRadius,
            )

            // Selected socket under-glow beneath lifted piece
            if (selectedTintAlpha > 0.01f) {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = 0.22f * selectedTintAlpha),
                            currentPlayer.containerColor().copy(alpha = 0.35f * selectedTintAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.68f,
                    ),
                    cornerRadius = cornerRadius,
                )
            }

            // Winning socket illumination
            if (winningTintAlpha > 0.01f && winner != null) {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            winnerAccent.copy(alpha = 0.28f * winningTintAlpha),
                            winner.containerColor().copy(alpha = 0.45f * winningTintAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.72f,
                    ),
                    cornerRadius = cornerRadius,
                )
            }

            // Available move destination pulse in MOVEMENT phase
            if (isAvailableTarget) {
                val mistAlpha = 0.05f + 0.11f * pulseFraction
                val center = Offset(size.width / 2f, size.height / 2f)
                val dotRadius = size.minDimension * (0.075f + 0.020f * pulseFraction)
                val ringRadius = size.minDimension * (0.145f + 0.055f * pulseFraction)

                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = mistAlpha),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.62f,
                    ),
                    cornerRadius = cornerRadius,
                )

                drawCircle(
                    color = activeAccent.copy(alpha = 0.14f + 0.22f * pulseFraction),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx()),
                )

                drawCircle(
                    color = activeAccent.copy(alpha = 0.48f + 0.38f * pulseFraction),
                    radius = dotRadius,
                    center = center,
                )
            }

            // Subtle bottom rim catch-light + dark top bevel for concave depth
            val strokePx = 1.15.dp.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.52f),
                        Color.Transparent,
                        CellBottomLipHighlight,
                    ),
                ),
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = cornerRadius,
                style = Stroke(width = strokePx),
            )

            // Contextual highlight border (winning > selected > pulsing destination)
            val accentBorderColor = when {
                winningTintAlpha > 0.01f -> winnerAccent.copy(alpha = 0.80f * winningTintAlpha)
                selectedTintAlpha > 0.01f -> activeAccent.copy(alpha = 0.68f * selectedTintAlpha)
                isAvailableTarget -> activeAccent.copy(alpha = 0.22f + 0.42f * pulseFraction)
                else -> Color.Transparent
            }
            if (accentBorderColor.alpha > 0.01f) {
                val highlightStroke = if (isWinningCell || isSelected) 2.dp.toPx() else 1.4.dp.toPx()
                drawRoundRect(
                    color = accentBorderColor,
                    topLeft = Offset(highlightStroke / 2f, highlightStroke / 2f),
                    size = Size(size.width - highlightStroke, size.height - highlightStroke),
                    cornerRadius = cornerRadius,
                    style = Stroke(width = highlightStroke),
                )
            }
        }
    }
}

@Composable
private fun AnimatedBoardPiece(
    piece: UiPiece,
    targetOffset: Offset,
    cellSizeDp: Dp,
    isSelected: Boolean,
    isWinningPiece: Boolean,
    isDimmed: Boolean,
) {
    val isPreview = LocalInspectionMode.current
    val density = LocalDensity.current

    // Spring physics for smooth real movement across the board
    val animatedOffset by animateOffsetAsState(
        targetValue = targetOffset,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pieceSlideOffset_${piece.id}",
    )

    val isMoving = hypot(
        animatedOffset.x - targetOffset.x,
        animatedOffset.y - targetOffset.y,
    ) > 1.5f

    // Elastic pop-in entrance when placed on the board
    val entryScale = remember(piece.id) { Animatable(if (isPreview) 1f else 0.30f) }
    val entryAlpha = remember(piece.id) { Animatable(if (isPreview) 1f else 0f) }

    LaunchedEffect(piece.id) {
        if (!isPreview) {
            launch {
                entryAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 130),
                )
            }
            entryScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.54f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    // Physical "lift" when selected for movement
    val liftFraction by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pieceLift_${piece.id}",
    )

    val stateScale by animateFloatAsState(
        targetValue = when {
            isSelected -> 1.12f
            isWinningPiece -> 1.07f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.64f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pieceStateScale_${piece.id}",
    )

    val dimAlpha by animateFloatAsState(
        targetValue = if (isDimmed) 0.36f else 1f,
        animationSpec = tween(durationMillis = 240),
        label = "pieceDimAlpha_${piece.id}",
    )

    val liftUpPx = with(density) { 6.5.dp.toPx() }
    val zOrder = when {
        isSelected -> 4f
        isMoving -> 3f
        isWinningPiece -> 2f
        else -> 1f
    }

    Box(
        modifier = Modifier
            .zIndex(zOrder)
            .offset {
                IntOffset(
                    x = animatedOffset.x.roundToInt(),
                    y = animatedOffset.y.roundToInt(),
                )
            }
            .size(cellSizeDp)
            .graphicsLayer {
                val combinedScale = entryScale.value * stateScale
                scaleX = combinedScale
                scaleY = combinedScale
                translationY = -liftUpPx * liftFraction
                alpha = entryAlpha.value * dimAlpha
            },
        contentAlignment = Alignment.Center,
    ) {
        PieceView(
            player = piece.player,
            liftFraction = liftFraction,
            isHighlighted = isSelected || isWinningPiece,
            strokeWidthFraction = 0.20f,
            showDepth = true,
            showGlow = true,
            modifier = Modifier.fillMaxSize(0.76f),
        )
    }
}

private data class BurstParticle(
    val originIndex: Int,
    val angleRad: Float,
    val distanceFactor: Float,
    val radiusDp: Float,
    val colorMix: Float,
)

@Composable
private fun WinCelebrationOverlay(
    winner: Player,
    winningCenters: List<Offset>,
    cellSizePx: Float,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val accent = winner.accentColor()
    val highlight = winner.highlightColor()

    val lineProgress = remember(winningCenters) {
        Animatable(if (isPreview) 1f else 0f)
    }
    val burstProgress = remember(winningCenters) {
        Animatable(if (isPreview) 0.36f else 0f)
    }

    val particles = remember(winningCenters) {
        buildList {
            val particlesPerCell = 8
            for (cellIdx in 0 until 3) {
                for (i in 0 until particlesPerCell) {
                    val baseAngle = (2.0 * PI * i / particlesPerCell) + (cellIdx * 0.42)
                    val distance = 0.48f + ((i * 37 + cellIdx * 19) % 10) * 0.055f
                    val radius = 2.6f + ((i * 13 + cellIdx * 7) % 4) * 1.05f
                    val mix = ((i + cellIdx) % 3) * 0.42f
                    add(
                        BurstParticle(
                            originIndex = cellIdx,
                            angleRad = baseAngle.toFloat(),
                            distanceFactor = distance,
                            radiusDp = radius,
                            colorMix = mix,
                        ),
                    )
                }
            }
        }
    }

    LaunchedEffect(winningCenters) {
        if (!isPreview) {
            delay(130L)
            launch {
                lineProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                )
            }
            delay(90L)
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 920, easing = LinearOutSlowInEasing),
            )
        }
    }

    Canvas(modifier = modifier) {
        if (winningCenters.size < 3) return@Canvas

        val startCenter = winningCenters.first()
        val endCenter = winningCenters.last()
        val dx = endCenter.x - startCenter.x
        val dy = endCenter.y - startCenter.y
        val length = hypot(dx, dy).coerceAtLeast(1f)
        val ux = dx / length
        val uy = dy / length

        val extension = cellSizePx * 0.16f
        val lineStart = Offset(startCenter.x - ux * extension, startCenter.y - uy * extension)
        val lineEnd = Offset(endCenter.x + ux * extension, endCenter.y + uy * extension)

        val progress = lineProgress.value.coerceIn(0f, 1f)
        if (progress > 0f) {
            val currentEnd = Offset(
                x = lineStart.x + (lineEnd.x - lineStart.x) * progress,
                y = lineStart.y + (lineEnd.y - lineStart.y) * progress,
            )

            // Outer soft luminous beam
            drawLine(
                color = accent.copy(alpha = 0.24f),
                start = lineStart,
                end = currentEnd,
                strokeWidth = 22.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Mid intense glow
            drawLine(
                color = accent.copy(alpha = 0.56f),
                start = lineStart,
                end = currentEnd,
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Crisp glowing core
            drawLine(
                color = lerp(accent, Color.White, 0.72f),
                start = lineStart,
                end = currentEnd,
                strokeWidth = 4.2.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Leading spark while beam travels across the 3 cells
            if (progress < 0.99f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.92f),
                    radius = 5.5.dp.toPx(),
                    center = currentEnd,
                )
            }
        }

        // Clean celebratory particle burst
        val burst = burstProgress.value.coerceIn(0f, 1f)
        if (burst > 0f && burst < 1f) {
            val alpha = (1f - burst).let { it * it }.coerceIn(0f, 1f)
            val gravityPx = cellSizePx * 0.26f * burst * burst

            particles.forEach { particle ->
                val origin = winningCenters[particle.originIndex]
                val travel = cellSizePx * particle.distanceFactor * burst
                val px = origin.x + cos(particle.angleRad) * travel
                val py = origin.y + sin(particle.angleRad) * travel + gravityPx
                val radiusPx = particle.radiusDp.dp.toPx() * (1f - burst * 0.45f)
                val particleColor = when {
                    particle.colorMix > 0.7f -> Color.White
                    particle.colorMix > 0.3f -> highlight
                    else -> accent
                }

                drawCircle(
                    color = particleColor.copy(alpha = alpha * 0.32f),
                    radius = radiusPx * 2.1f,
                    center = Offset(px, py),
                )
                drawCircle(
                    color = particleColor.copy(alpha = alpha),
                    radius = radiusPx,
                    center = Offset(px, py),
                )
            }
        }
    }
}
