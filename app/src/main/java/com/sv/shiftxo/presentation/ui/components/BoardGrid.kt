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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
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
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.UiPiece
import com.sv.shiftxo.presentation.ui.shaders.ReactiveBoardSurface
import com.sv.shiftxo.presentation.ui.theme.BoardRimHighlight
import com.sv.shiftxo.presentation.ui.theme.BoardRimShadow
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

private val BoardCornerRadius = 26.dp
private val BoardInnerPadding = 10.dp
private val CellGap = 9.dp
private val CellCornerRadius = 16.dp
private const val RIPPLE_DURATION_MS = 450

@Composable
fun BoardGrid(
    gameState: GameState,
    pieces: List<UiPiece>,
    lastLanding: LandingPulse?,
    onCellTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isPreview = LocalInspectionMode.current
    val boardShape = RoundedCornerShape(BoardCornerRadius)

    val winnerRimTint by animateColorAsState(
        targetValue = gameState.winner?.accentColor()?.copy(alpha = 0.68f) ?: BoardRimHighlight,
        animationSpec = tween(durationMillis = 320),
        label = "boardRimTint",
    )

    val boardBorderBrush = Brush.verticalGradient(
        colors = listOf(winnerRimTint, BoardRimShadow),
    )

    val hasAvailableDestinations = !gameState.isGameOver &&
        gameState.phase == GamePhase.MOVEMENT &&
        gameState.selectedCellIndex != null

    val isAwaitingMovementSelection = !gameState.isGameOver &&
        gameState.phase == GamePhase.MOVEMENT &&
        gameState.selectedCellIndex == null

    val destinationPulseState = if (hasAvailableDestinations) {
        rememberPulseState(durationMillis = 1050, previewValue = 0.72f, label = "destinationPulse")
    } else {
        null
    }

    val readyHeartbeatState = if (isAwaitingMovementSelection) {
        rememberPulseState(durationMillis = 1350, previewValue = 0.45f, label = "readyPieceHeartbeat")
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .shadow(
                elevation = 20.dp,
                shape = boardShape,
                ambientColor = Color.Black,
                spotColor = Color.Black,
            )
            .clip(boardShape)
            .border(width = 1.5.dp, brush = boardBorderBrush, shape = boardShape),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val paddingPx = with(density) { BoardInnerPadding.toPx() }
            val gapPx = with(density) { CellGap.toPx() }
            val fullSpanPx = with(density) { minOf(maxWidth, maxHeight).toPx() }.coerceAtLeast(1f)
            val gridSpanPx = (fullSpanPx - paddingPx * 2f).coerceAtLeast(1f)
            val cellSizePx = ((gridSpanPx - gapPx * 2f) / 3f).coerceAtLeast(1f)
            val cellSizeDp = with(density) { cellSizePx.toDp() }

            fun cellTopLeftPx(index: Int): Offset {
                val row = index / 3
                val col = index % 3
                return Offset(
                    x = paddingPx + col * (cellSizePx + gapPx),
                    y = paddingPx + row * (cellSizePx + gapPx),
                )
            }

            fun cellCenterPx(index: Int): Offset {
                val topLeft = cellTopLeftPx(index)
                return Offset(
                    x = topLeft.x + cellSizePx / 2f,
                    y = topLeft.y + cellSizePx / 2f,
                )
            }

            // Reactive GPU Point Light state
            val boardCenter = Offset(fullSpanPx / 2f, fullSpanPx / 2f)
            val targetLightPos = when {
                gameState.winner != null && gameState.winningLine.size == GameState.MAX_PIECES_PER_PLAYER -> {
                    cellCenterPx(gameState.winningLine[1])
                }

                gameState.selectedCellIndex != null -> {
                    cellCenterPx(gameState.selectedCellIndex)
                }

                lastLanding != null -> {
                    cellCenterPx(lastLanding.cellIndex)
                }

                else -> boardCenter
            }

            val targetLightColor = when {
                gameState.winner != null -> gameState.winner.accentColor()
                gameState.selectedCellIndex != null -> gameState.currentPlayer.accentColor()
                lastLanding != null -> lastLanding.player.accentColor()
                else -> gameState.currentPlayer.accentColor()
            }

            val baseLightIntensity = when {
                gameState.winner != null -> 1.15f
                gameState.selectedCellIndex != null -> 1.05f
                lastLanding != null -> 0.44f
                else -> 0.22f
            }

            val animatedLightPos by animateOffsetAsState(
                targetValue = targetLightPos,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "boardLightPos",
            )

            val animatedLightColor by animateColorAsState(
                targetValue = targetLightColor,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                label = "boardLightColor",
            )

            val animatedBaseLightIntensity by animateFloatAsState(
                targetValue = baseLightIntensity,
                animationSpec = tween(durationMillis = 300),
                label = "boardBaseLightIntensity",
            )

            // Reactive landing flash & 450ms radial shockwave ripple
            val landingLightBoost = remember { Animatable(0f) }
            val rippleProgress = remember {
                Animatable(
                    if (isPreview && lastLanding != null && gameState.selectedCellIndex == null && !gameState.isGameOver) {
                        0.32f
                    } else {
                        0f
                    },
                )
            }

            LaunchedEffect(lastLanding?.sequence) {
                if (lastLanding == null) {
                    rippleProgress.snapTo(0f)
                    landingLightBoost.snapTo(0f)
                    return@LaunchedEffect
                }
                if (isPreview) return@LaunchedEffect

                if (lastLanding.isMove) {
                    delay(85L)
                }

                launch {
                    landingLightBoost.snapTo(0.68f)
                    landingLightBoost.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                    )
                }

                rippleProgress.snapTo(0f)
                rippleProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = RIPPLE_DURATION_MS,
                        easing = LinearOutSlowInEasing,
                    ),
                )
                rippleProgress.snapTo(0f)
            }

            val effectiveLightIntensity = (animatedBaseLightIntensity + landingLightBoost.value)
                .coerceIn(0f, 1.45f)

            val rippleOrigin = lastLanding?.let { cellCenterPx(it.cellIndex) } ?: boardCenter
            val rippleColor = lastLanding?.player?.accentColor() ?: animatedLightColor

            // LAYER 0 (GPU Surface): Smoked-glass / brushed dark metal + reactive point light + radial shockwave
            ReactiveBoardSurface(
                lightPos = animatedLightPos,
                lightIntensity = effectiveLightIntensity,
                lightColor = animatedLightColor,
                rippleOrigin = rippleOrigin,
                rippleProgress = rippleProgress.value,
                rippleColor = rippleColor,
                modifier = Modifier.fillMaxSize(),
            )

            // LAYER 1: Tactile recessed 3x3 wells with reactive bezel reflection + interactive hit areas
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(BoardInnerPadding),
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

                            val center = cellCenterPx(index)
                            val distToLight = hypot(
                                center.x - animatedLightPos.x,
                                center.y - animatedLightPos.y,
                            ) / fullSpanPx
                            val lightProximity = ((1f - (distToLight / 0.68f)).coerceIn(0f, 1f)).let {
                                it * it * effectiveLightIntensity.coerceIn(0f, 1.2f)
                            }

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
                                pulseProvider = { destinationPulseState?.value ?: 0f },
                                lightColor = animatedLightColor,
                                lightProximity = lightProximity,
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

            // LAYER 2: Animated tactile pieces tracked by stable UiPiece.id (Spring Physics preserved)
            pieces.forEach { piece ->
                key(piece.id) {
                    val isSelected = !gameState.isGameOver &&
                        gameState.phase == GamePhase.MOVEMENT &&
                        gameState.selectedCellIndex == piece.cellIndex
                    val isWinningPiece = piece.cellIndex in gameState.winningLine
                    val isDimmed = gameState.isGameOver && !isWinningPiece
                    val isMovableCandidate = isAwaitingMovementSelection &&
                        piece.player == gameState.currentPlayer

                    AnimatedBoardPiece(
                        piece = piece,
                        targetOffset = cellTopLeftPx(piece.cellIndex),
                        cellSizeDp = cellSizeDp,
                        isSelected = isSelected,
                        isWinningPiece = isWinningPiece,
                        isDimmed = isDimmed,
                        readyHeartbeatProvider = {
                            if (isMovableCandidate) readyHeartbeatState?.value ?: 0f else 0f
                        },
                    )
                }
            }

            // LAYER 3: Dual-stroke pulsing luminous winning beam & celebratory particle burst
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
private fun rememberPulseState(
    durationMillis: Int,
    previewValue: Float,
    label: String,
): State<Float> {
    val isPreview = LocalInspectionMode.current
    if (isPreview) return remember(previewValue) { mutableFloatStateOf(previewValue) }

    val transition = rememberInfiniteTransition(label = "${label}Transition")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = label,
    )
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
    pulseProvider: () -> Float,
    lightColor: Color,
    lightProximity: Float,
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
            val pulseFraction = pulseProvider()
            val cornerPx = CellCornerRadius.toPx()
            val cornerRadius = CornerRadius(cornerPx, cornerPx)

            // Recessed smoked cavity (semi-translucent so the GPU reactive light subtly bleeds through)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        CellWellTop.copy(alpha = 0.88f),
                        CellWellBottom.copy(alpha = 0.80f),
                    ),
                ),
                cornerRadius = cornerRadius,
            )

            // Soft inner top shadow simulating a physically carved socket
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

            // Reactive proximity sheen inside wells closest to the GPU point light
            val clampedProx = lightProximity.coerceIn(0f, 1f)
            if (clampedProx > 0.02f) {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            lightColor.copy(alpha = 0.13f * clampedProx),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.78f,
                    ),
                    cornerRadius = cornerRadius,
                )
            }

            // Quiet subtle socket depression beneath a lifted piece (no loud concentric halo)
            if (selectedTintAlpha > 0.01f) {
                drawRoundRect(
                    color = currentPlayer.containerColor().copy(alpha = 0.30f * selectedTintAlpha),
                    cornerRadius = cornerRadius,
                )
            }

            // Winning socket illumination
            if (winningTintAlpha > 0.01f && winner != null) {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            winnerAccent.copy(alpha = 0.30f * winningTintAlpha),
                            winner.containerColor().copy(alpha = 0.48f * winningTintAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.74f,
                    ),
                    cornerRadius = cornerRadius,
                )
            }

            // Soft illumination on available empty destinations in MOVEMENT phase
            if (isAvailableTarget) {
                val mistAlpha = 0.06f + 0.10f * pulseFraction
                val center = Offset(size.width / 2f, size.height / 2f)
                val dotRadius = size.minDimension * (0.072f + 0.016f * pulseFraction)

                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = mistAlpha),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.65f,
                    ),
                    cornerRadius = cornerRadius,
                )

                drawCircle(
                    color = activeAccent.copy(alpha = 0.46f + 0.36f * pulseFraction),
                    radius = dotRadius,
                    center = center,
                )
            }

            // Concave rim bevel catching both ambient light and nearby GPU point light
            val strokePx = 1.2.dp.toPx()
            val reactiveBevelBottom = lerp(
                CellBottomLipHighlight,
                lightColor.copy(alpha = 0.42f),
                clampedProx * 0.85f,
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.52f),
                        lightColor.copy(alpha = 0.14f * clampedProx),
                        reactiveBevelBottom,
                    ),
                ),
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = cornerRadius,
                style = Stroke(width = strokePx),
            )

            // Clean single contextual rim (winning > subtle selected > pulsing destination)
            val accentBorderColor = when {
                winningTintAlpha > 0.01f -> winnerAccent.copy(alpha = 0.85f * winningTintAlpha)
                selectedTintAlpha > 0.01f -> activeAccent.copy(alpha = 0.42f * selectedTintAlpha)
                isAvailableTarget -> activeAccent.copy(alpha = 0.24f + 0.38f * pulseFraction)
                else -> Color.Transparent
            }
            if (accentBorderColor.alpha > 0.01f) {
                val highlightStroke = if (isWinningCell) 2.dp.toPx() else 1.4.dp.toPx()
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
    readyHeartbeatProvider: () -> Float,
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

    // Physical "lift" when selected for movement (clean 1.10f scale + upward shift + soft shadow)
    val liftFractionState = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pieceLift_${piece.id}",
    )

    val stateScaleState = animateFloatAsState(
        targetValue = when {
            isSelected -> 1.10f
            isWinningPiece -> 1.06f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.66f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pieceStateScale_${piece.id}",
    )

    val dimAlphaState = animateFloatAsState(
        targetValue = if (isDimmed) 0.34f else 1f,
        animationSpec = tween(durationMillis = 240),
        label = "pieceDimAlpha_${piece.id}",
    )

    val liftUpPx = with(density) { 7.dp.toPx() }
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
                val readyBreath = 1f + 0.032f * readyHeartbeatProvider()
                val combinedScale = entryScale.value * stateScaleState.value * readyBreath
                scaleX = combinedScale
                scaleY = combinedScale
                translationY = -liftUpPx * liftFractionState.value
                alpha = entryAlpha.value * dimAlphaState.value
            },
        contentAlignment = Alignment.Center,
    ) {
        PieceView(
            player = piece.player,
            liftProvider = { liftFractionState.value },
            readyPulseProvider = readyHeartbeatProvider,
            isHighlighted = isSelected || isWinningPiece,
            strokeWidthFraction = 0.20f,
            showDepth = true,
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

    val beamPulse = if (isPreview) {
        0.72f
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "winningBeamPulseTransition")
        val value by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "winningBeamPulse",
        )
        value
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

            // Pulsing dual-stroke luminous winning line:
            // 1. Wide outer diffuse halo
            drawLine(
                color = accent.copy(alpha = 0.20f + 0.14f * beamPulse),
                start = lineStart,
                end = currentEnd,
                strokeWidth = (26.dp + 7.dp * beamPulse).toPx(),
                cap = StrokeCap.Round,
            )
            // 2. Intense colored bloom stroke
            drawLine(
                color = lerp(accent, highlight, 0.35f).copy(alpha = 0.56f + 0.22f * beamPulse),
                start = lineStart,
                end = currentEnd,
                strokeWidth = (11.dp + 3.dp * beamPulse).toPx(),
                cap = StrokeCap.Round,
            )
            // 3. Crisp pulsing bright white inner core
            drawLine(
                color = Color.White.copy(alpha = 0.88f + 0.12f * beamPulse),
                start = lineStart,
                end = currentEnd,
                strokeWidth = (4.0.dp + 1.1.dp * beamPulse).toPx(),
                cap = StrokeCap.Round,
            )

            // Leading spark while beam travels across the 3 cells
            if (progress < 0.99f) {
                drawCircle(
                    color = accent.copy(alpha = 0.45f),
                    radius = 12.dp.toPx(),
                    center = currentEnd,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.96f),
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
                    color = particleColor.copy(alpha = alpha * 0.34f),
                    radius = radiusPx * 2.2f,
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
