package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sv.shiftxo.R
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.LandingPulse
import com.sv.shiftxo.presentation.state.LastMove
import com.sv.shiftxo.presentation.state.UiPiece
import com.sv.shiftxo.presentation.ui.shaders.ReactiveBoardSurface
import com.sv.shiftxo.presentation.ui.theme.BoardRimHighlight
import com.sv.shiftxo.presentation.ui.theme.BoardRimShadow
import com.sv.shiftxo.presentation.ui.theme.CellIdleRimBottom
import com.sv.shiftxo.presentation.ui.theme.CellIdleRimTop
import com.sv.shiftxo.presentation.ui.theme.CellWellBottom
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor
import com.sv.shiftxo.presentation.ui.theme.highlightColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private val BoardCornerRadius = 26.dp
private val BoardInnerPadding = 10.dp
private val CellGap = 9.dp
private val CellCornerRadius = 16.dp
private const val GAP_EDGE_CUSHION_FRACTION = 0.33f

internal fun hitTestBoardCell(
    posX: Float,
    posY: Float,
    paddingPx: Float,
    cellSizePx: Float,
    gapPx: Float,
): Int? {
    if (cellSizePx <= 0f) return null
    val gridSpanPx = cellSizePx * 3f + gapPx * 2f
    val localX = posX - paddingPx
    val localY = posY - paddingPx
    if (localX < 0f || localY < 0f || localX > gridSpanPx || localY > gridSpanPx) {
        return null
    }
    val col = resolveGridAxisIndex(localX, cellSizePx, gapPx) ?: return null
    val row = resolveGridAxisIndex(localY, cellSizePx, gapPx) ?: return null
    return row * 3 + col
}

private fun resolveGridAxisIndex(
    localCoord: Float,
    cellSizePx: Float,
    gapPx: Float,
): Int? {
    val step = cellSizePx + gapPx
    val cushion = gapPx * GAP_EDGE_CUSHION_FRACTION
    val cellIndex = (localCoord / step).toInt().coerceIn(0, 2)
    val offsetInStep = localCoord - cellIndex * step
    return when {
        offsetInStep <= cellSizePx + cushion -> cellIndex
        offsetInStep >= cellSizePx + gapPx - cushion && cellIndex < 2 -> cellIndex + 1
        else -> null
    }
}
private const val RIPPLE_DURATION_MS = 450
private const val WIN_GLIDE_DURATION_MS = 360
private const val WIN_COMET_DURATION_MS = 420
private const val WIN_BREATH_PAUSE_MS = 240L
private const val REPLAY_ORIGIN_PULSE_MS = 280
private const val REPLAY_PLACEMENT_PULSE_MS = 240
private const val REPLAY_SLOWMO_GLIDE_MS = 620
private const val REPLAY_BREATH_PAUSE_MS = 200L

data class BoardChoreographyCallbacks(
    val onCelebrationReady: () -> Unit = {},
    val onReplayStarted: () -> Unit = {},
    val onReplayPickup: () -> Unit = {},
    val onReplayLand: (isMove: Boolean) -> Unit = {},
    val onReplayVictory: () -> Unit = {},
    val onReplayFinished: () -> Unit = {},
)

@Composable
fun BoardGrid(
    gameState: GameState,
    pieces: List<UiPiece>,
    lastMove: LastMove?,
    lastLanding: LandingPulse?,
    onCellTap: (Int) -> Unit,
    onDragMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onDragPickup: (fromIndex: Int) -> Unit,
    onDragInvalidDrop: () -> Unit,
    modifier: Modifier = Modifier,
    onDeselectCell: (cellIndex: Int) -> Unit = {},
    notifyOccupiedPlacementTap: Boolean = false,
    isInputEnabled: Boolean = true,
    showValidMoveHints: Boolean = true,
    showVictoryParticles: Boolean = true,
    reduceAnimations: Boolean = false,
    highlightShiftTipPieces: Boolean = false,
    fadingCells: Set<Int> = emptySet(),
    replayTrigger: Int = 0,
    choreographyCallbacks: BoardChoreographyCallbacks = BoardChoreographyCallbacks(),
) {
    val isPreview = LocalInspectionMode.current
    val boardShape = RoundedCornerShape(BoardCornerRadius)

    val latestCallbacks = rememberUpdatedState(choreographyCallbacks)

    // Staggered celebration & slow-motion replay visual states (never mutate domain state)
    var celebrationVisible by remember { mutableStateOf(isPreview && gameState.winner != null) }
    var celebrationPlayKey by remember { mutableIntStateOf(0) }
    var replayPieceId by remember { mutableStateOf<String?>(null) }
    var isReplayMovementMode by remember { mutableStateOf(false) }

    val cometProgress = remember { Animatable(0f) }
    var cometIntensity by remember { mutableFloatStateOf(1f) }
    val replayOriginPulse = remember { Animatable(0f) }
    val replayMoveProgress = remember { Animatable(1f) }
    val replayLift = remember { Animatable(0f) }
    val replayScale = remember { Animatable(1f) }
    val replayPlacementAlpha = remember { Animatable(1f) }

    val winnerRimTint by animateColorAsState(
        targetValue = if (celebrationVisible && gameState.winner != null) {
            gameState.winner.accentColor().copy(alpha = 0.68f)
        } else {
            BoardRimHighlight
        },
        animationSpec = tween(durationMillis = 320),
        label = "boardRimTint",
    )

    val boardBorderBrush = Brush.verticalGradient(
        colors = listOf(winnerRimTint, BoardRimShadow),
    )

    // Drag & Drop state (only changes at drag start/end or cell hover crossing; live delta is deferred)
    var draggingPieceId by remember { mutableStateOf<String?>(null) }
    var draggingOriginCell by remember { mutableIntStateOf(-1) }
    var hoveredCellIndex by remember { mutableStateOf<Int?>(null) }
    val dragDeltaState = remember { mutableStateOf(Offset.Zero) }
    val pendingReleaseDeltas = remember { mutableMapOf<String, Offset>() }

    // Smooth exit animation for vanishing pieces (e.g., oldest cola[0] piece disappearing in INFINITO)
    var previousTrackedPieces by remember { mutableStateOf(pieces) }
    var vanishingPieces by remember { mutableStateOf<List<UiPiece>>(emptyList()) }

    LaunchedEffect(pieces) {
        if (pieces.isEmpty()) {
            vanishingPieces = emptyList()
            previousTrackedPieces = emptyList()
            return@LaunchedEffect
        }
        val activeIds = pieces.mapTo(HashSet(pieces.size)) { it.id }
        val newlyRemoved = previousTrackedPieces.filter { it.id !in activeIds }
        if (newlyRemoved.isNotEmpty() && !isPreview) {
            val existingVanishingIds = vanishingPieces.mapTo(HashSet(vanishingPieces.size)) { it.id }
            val toAdd = newlyRemoved.filter { it.id !in existingVanishingIds }
            if (toAdd.isNotEmpty()) {
                vanishingPieces = vanishingPieces + toAdd
            }
        }
        previousTrackedPieces = pieces
    }

    // Clear stale drag state if round resets or game ends
    LaunchedEffect(gameState.isGameOver, pieces.isEmpty()) {
        if (gameState.isGameOver || pieces.isEmpty()) {
            draggingPieceId = null
            draggingOriginCell = -1
            hoveredCellIndex = null
            dragDeltaState.value = Offset.Zero
            pendingReleaseDeltas.clear()
        }
    }

    // Staggered winning choreography on initial win detection
    LaunchedEffect(gameState.winner, lastLanding?.sequence) {
        if (gameState.winner == null) {
            celebrationVisible = false
            cometProgress.snapTo(0f)
            return@LaunchedEffect
        }
        if (isPreview) {
            celebrationVisible = true
            return@LaunchedEffect
        }

        celebrationVisible = false
        val winningMove = lastMove
        val isMovedWin = winningMove?.fromIndex != null && gameState.timedOutPlayer == null

        if (reduceAnimations || gameState.timedOutPlayer != null) {
            delay(100L)
        } else if (isMovedWin) {
            cometIntensity = 1.0f
            cometProgress.snapTo(0f)
            launch {
                cometProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = WIN_COMET_DURATION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                )
                cometProgress.snapTo(0f)
            }
            val slideWaitMs = if (lastLanding?.isDragDrop == true) 80L else WIN_GLIDE_DURATION_MS.toLong()
            delay(slideWaitMs + WIN_BREATH_PAUSE_MS)
        } else {
            delay(WIN_BREATH_PAUSE_MS)
        }

        celebrationPlayKey++
        celebrationVisible = true
        latestCallbacks.value.onCelebrationReady()
    }

    val isDraggingActive = draggingPieceId != null
    val hasAvailableDestinations = showValidMoveHints &&
        !gameState.isGameOver &&
        gameState.phase == GamePhase.MOVEMENT &&
        (gameState.selectedCellIndex != null || isDraggingActive)

    val isAwaitingMovementSelection = showValidMoveHints &&
        !gameState.isGameOver &&
        gameState.phase == GamePhase.MOVEMENT &&
        gameState.selectedCellIndex == null &&
        !isDraggingActive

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

    val fadingPulseState = if (fadingCells.isNotEmpty() && !gameState.isGameOver) {
        rememberPulseState(durationMillis = 620, previewValue = 0.36f, label = "infiniteFadingPulse")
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

            fun hitTestCell(pos: Offset): Int? = hitTestBoardCell(
                posX = pos.x,
                posY = pos.y,
                paddingPx = paddingPx,
                cellSizePx = cellSizePx,
                gapPx = gapPx,
            )

            val latestGameState = rememberUpdatedState(gameState)
            val latestPieces = rememberUpdatedState(pieces)
            val latestInputEnabled = rememberUpdatedState(isInputEnabled)
            val latestOnCellTap = rememberUpdatedState(onCellTap)
            val latestOnDragMove = rememberUpdatedState(onDragMove)
            val latestOnDragPickup = rememberUpdatedState(onDragPickup)
            val latestOnDragInvalidDrop = rememberUpdatedState(onDragInvalidDrop)
            val latestOnDeselectCell = rememberUpdatedState(onDeselectCell)
            val latestNotifyOccupiedPlacementTap = rememberUpdatedState(notifyOccupiedPlacementTap)

            // Reactive GPU Point Light state (tracks dragging finger & slow-mo replay live in Draw phase)
            val boardCenter = Offset(fullSpanPx / 2f, fullSpanPx / 2f)
            val targetLightPos = when {
                gameState.winner != null && gameState.winningLine.size == GameState.MAX_PIECES_PER_PLAYER -> {
                    cellCenterPx(gameState.winningLine[1])
                }

                gameState.isDraw -> boardCenter

                hoveredCellIndex != null -> {
                    cellCenterPx(hoveredCellIndex!!)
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
                gameState.isDraw -> Color(0xFF8FA2C2)
                isDraggingActive || gameState.selectedCellIndex != null -> gameState.currentPlayer.accentColor()
                lastLanding != null -> lastLanding.player.accentColor()
                else -> gameState.currentPlayer.accentColor()
            }

            val baseLightIntensity = when {
                replayPieceId != null -> 1.18f
                gameState.winner != null -> 1.15f
                gameState.isDraw -> 0.24f
                isDraggingActive -> 1.12f
                gameState.selectedCellIndex != null -> 1.05f
                lastLanding != null -> 0.44f
                else -> 0.22f
            }

            val animatedLightPosState = animateOffsetAsState(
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

            val animatedBaseLightIntensityState = animateFloatAsState(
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

                // Immediate shockwave on placement or Drag & Drop; brief sync delay on 2-tap / winning glide
                if (lastLanding.isMove && !lastLanding.isDragDrop) {
                    val isWinMove = lastMove?.isWinningMove == true
                    delay(if (isWinMove) 260L else 85L)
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

            // On-demand slow-motion replay choreography (purely visual, cancels cleanly on round reset)
            LaunchedEffect(replayTrigger, gameState.winner) {
                val moveToReplay = lastMove
                if (replayTrigger <= 0 || gameState.winner == null || moveToReplay == null || isPreview) {
                    return@LaunchedEffect
                }

                latestCallbacks.value.onReplayStarted()
                try {
                    celebrationVisible = false
                    replayPieceId = moveToReplay.pieceId

                    if (moveToReplay.fromIndex != null) {
                        isReplayMovementMode = true
                        replayMoveProgress.snapTo(0f)
                        replayLift.snapTo(0f)
                        replayScale.snapTo(1f)
                        replayOriginPulse.snapTo(0f)
                        cometIntensity = 1.55f
                        cometProgress.snapTo(0f)

                        // 1. Origin pulse (~280 ms) + pickup audio/haptic + piece lift
                        latestCallbacks.value.onReplayPickup()
                        launch {
                            replayLift.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                        }
                        launch {
                            replayScale.animateTo(1.12f, tween(220, easing = FastOutSlowInEasing))
                        }
                        replayOriginPulse.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(REPLAY_ORIGIN_PULSE_MS, easing = FastOutSlowInEasing),
                        )
                        replayOriginPulse.snapTo(0f)

                        // 2. Slow-motion glide (~620 ms) + intense comet trail
                        launch {
                            cometProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(REPLAY_SLOWMO_GLIDE_MS, easing = FastOutSlowInEasing),
                            )
                            cometProgress.snapTo(0f)
                        }
                        replayMoveProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(REPLAY_SLOWMO_GLIDE_MS, easing = FastOutSlowInEasing),
                        )

                        // 3. Landing shockwave + move sound/haptic + settle
                        latestCallbacks.value.onReplayLand(true)
                        launch {
                            landingLightBoost.snapTo(0.75f)
                            landingLightBoost.animateTo(0f, tween(500, easing = FastOutSlowInEasing))
                        }
                        launch {
                            rippleProgress.snapTo(0f)
                            rippleProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(RIPPLE_DURATION_MS, easing = LinearOutSlowInEasing),
                            )
                            rippleProgress.snapTo(0f)
                        }
                        launch { replayLift.animateTo(0f, tween(140)) }
                        replayScale.animateTo(1f, tween(140))
                    } else {
                        isReplayMovementMode = false
                        replayPlacementAlpha.snapTo(0f)
                        replayScale.snapTo(0.24f)
                        replayOriginPulse.snapTo(0f)

                        // 1. Destination pulse (~240 ms)
                        replayOriginPulse.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(REPLAY_PLACEMENT_PULSE_MS, easing = FastOutSlowInEasing),
                        )
                        replayOriginPulse.snapTo(0f)

                        // 2. Slow elastic pop-in (~450 ms) + shockwave + place sound/haptic
                        latestCallbacks.value.onReplayLand(false)
                        launch {
                            landingLightBoost.snapTo(0.70f)
                            landingLightBoost.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
                        }
                        launch {
                            rippleProgress.snapTo(0f)
                            rippleProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(RIPPLE_DURATION_MS, easing = LinearOutSlowInEasing),
                            )
                            rippleProgress.snapTo(0f)
                        }
                        launch {
                            replayPlacementAlpha.animateTo(1f, tween(180))
                        }
                        replayScale.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.56f,
                                stiffness = 175f,
                            ),
                        )
                    }

                    // 4. Short breath (~200 ms) then re-ignite winning beam, particles & victory chord
                    delay(REPLAY_BREATH_PAUSE_MS)
                    replayPieceId = null
                    celebrationPlayKey++
                    celebrationVisible = true
                    latestCallbacks.value.onReplayVictory()
                    latestCallbacks.value.onCelebrationReady()
                } finally {
                    replayPieceId = null
                    replayOriginPulse.snapTo(0f)
                    cometProgress.snapTo(0f)
                    replayMoveProgress.snapTo(1f)
                    replayLift.snapTo(0f)
                    replayScale.snapTo(1f)
                    replayPlacementAlpha.snapTo(1f)
                    latestCallbacks.value.onReplayFinished()
                }
            }

            val liveLightPosProvider: () -> Offset = {
                val activeReplayMove = if (replayPieceId != null) lastMove else null
                when {
                    activeReplayMove != null && activeReplayMove.fromIndex != null -> {
                        val fromCenter = cellCenterPx(activeReplayMove.fromIndex)
                        val toCenter = cellCenterPx(activeReplayMove.toIndex)
                        val p = replayMoveProgress.value
                        Offset(
                            x = fromCenter.x + (toCenter.x - fromCenter.x) * p,
                            y = fromCenter.y + (toCenter.y - fromCenter.y) * p,
                        )
                    }

                    activeReplayMove != null -> {
                        cellCenterPx(activeReplayMove.toIndex)
                    }

                    draggingPieceId != null && draggingOriginCell in 0 until GameState.BOARD_SIZE -> {
                        cellCenterPx(draggingOriginCell) + dragDeltaState.value
                    }

                    else -> animatedLightPosState.value
                }
            }

            val liveLightIntensityProvider: () -> Float = {
                (animatedBaseLightIntensityState.value + landingLightBoost.value).coerceIn(0f, 1.45f)
            }

            val rippleOrigin = lastMove?.let { cellCenterPx(it.toIndex) }
                ?: lastLanding?.let { cellCenterPx(it.cellIndex) }
                ?: boardCenter
            val rippleColor = lastMove?.player?.accentColor()
                ?: lastLanding?.player?.accentColor()
                ?: animatedLightColor

            // Unified gesture surface: instant PLACEMENT tap + Drag & Drop & 2-Tap coexistence in MOVEMENT
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(fullSpanPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (!latestInputEnabled.value) return@awaitEachGesture
                            val state = latestGameState.value
                            if (state.isGameOver) return@awaitEachGesture

                            val startCell = hitTestCell(down.position) ?: return@awaitEachGesture
                            val downPos = down.position
                            val touchSlop = viewConfiguration.touchSlop

                            // PLACEMENT: instant tap on empty cell (zero delay)
                            if (state.phase == GamePhase.PLACEMENT) {
                                down.consume()
                                if (state.board[startCell] == null || latestNotifyOccupiedPlacementTap.value) {
                                    latestOnCellTap.value(startCell)
                                }
                                waitForUpOrCancellation()
                                return@awaitEachGesture
                            }

                            // MOVEMENT: check if finger landed on an active player's piece
                            val pieceAtStart = latestPieces.value.firstOrNull {
                                it.cellIndex == startCell && it.player == state.currentPlayer
                            }

                            // Tapping an empty cell (2-tap move destination) or opponent cell
                            if (pieceAtStart == null) {
                                val up = waitForUpOrCancellation()
                                if (up != null && hitTestCell(up.position) == startCell) {
                                    latestOnCellTap.value(startCell)
                                }
                                return@awaitEachGesture
                            }

                            // Own piece pressed: determine tap vs drag using touchSlop
                            val wasSelectedBeforeDown = state.selectedCellIndex == startCell
                            var isDragging = false
                            var hasLeftOrigin = false
                            val pointerId = down.id

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                                if (!change.pressed) {
                                    if (isDragging) {
                                        val dropCell = hitTestCell(change.position)
                                        val currentState = latestGameState.value
                                        val validDropCell = dropCell?.takeIf {
                                            it != startCell && currentState.board[it] == null
                                        }

                                        // Capture release delta for zero-flicker spring settle/snap-back
                                        pendingReleaseDeltas[pieceAtStart.id] = dragDeltaState.value
                                        dragDeltaState.value = Offset.Zero
                                        draggingPieceId = null
                                        draggingOriginCell = -1
                                        hoveredCellIndex = null

                                        if (validDropCell != null) {
                                            latestOnDragMove.value(startCell, validDropCell)
                                        } else if (hasLeftOrigin || dropCell != startCell) {
                                            latestOnDragInvalidDrop.value()
                                        } else if (wasSelectedBeforeDown) {
                                            // Micro-slide within already-selected cell: toggle selection off cleanly
                                            latestOnDeselectCell.value(startCell)
                                        }
                                        // Else: micro-slide within unselected/other cell already synced
                                        // selectedCellIndex = startCell inside onDragPickup(startCell).
                                    } else {
                                        // Pure tap (< touchSlop): preserves 100% of 2-tap selection/deselection
                                        latestOnCellTap.value(startCell)
                                    }
                                    break
                                }

                                val totalDelta = change.position - downPos
                                if (!isDragging) {
                                    if (hypot(totalDelta.x, totalDelta.y) > touchSlop) {
                                        isDragging = true
                                        draggingPieceId = pieceAtStart.id
                                        draggingOriginCell = startCell
                                        dragDeltaState.value = totalDelta
                                        latestOnDragPickup.value(startCell)
                                        change.consume()
                                    }
                                } else {
                                    dragDeltaState.value = totalDelta
                                    val currentCell = hitTestCell(change.position)
                                    if (currentCell != null && currentCell != startCell) {
                                        hasLeftOrigin = true
                                    }
                                    val currentState = latestGameState.value
                                    hoveredCellIndex = if (
                                        currentCell != null &&
                                        currentCell != startCell &&
                                        currentState.board[currentCell] == null
                                    ) {
                                        currentCell
                                    } else {
                                        null
                                    }
                                    change.consume()
                                }
                            }
                        }
                    },
            ) {
                // LAYER 0 (GPU Surface): Smoked-glass / brushed dark metal + reactive point light + radial shockwave
                ReactiveBoardSurface(
                    lightPosProvider = liveLightPosProvider,
                    lightIntensityProvider = liveLightIntensityProvider,
                    lightColor = animatedLightColor,
                    rippleOrigin = rippleOrigin,
                    rippleProgressProvider = { rippleProgress.value },
                    rippleColor = rippleColor,
                    reduceAnimations = reduceAnimations,
                    modifier = Modifier.fillMaxSize(),
                )

                // LAYER 1: Tactile recessed 3x3 wells with reactive bezel reflection + hover highlight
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
                                val isWinningCell = celebrationVisible && index in gameState.winningLine
                                val isSelected = !gameState.isGameOver &&
                                    gameState.phase == GamePhase.MOVEMENT &&
                                    (gameState.selectedCellIndex == index || draggingOriginCell == index)
                                val isAvailableTarget = hasAvailableDestinations && occupant == null
                                val isDragHovered = hoveredCellIndex == index && isAvailableTarget
                                val isFadingCell = !gameState.isGameOver && index in fadingCells

                                val center = cellCenterPx(index)

                                RecessedBoardWell(
                                    index = index,
                                    occupant = occupant,
                                    currentPlayer = gameState.currentPlayer,
                                    winner = gameState.winner,
                                    isSelected = isSelected,
                                    isAvailableTarget = isAvailableTarget,
                                    isDragHovered = isDragHovered,
                                    isWinningCell = isWinningCell,
                                    isFadingCell = isFadingCell,
                                    pulseProvider = { destinationPulseState?.value ?: 0f },
                                    fadingPulseProvider = { fadingPulseState?.value ?: 0f },
                                    lightColor = animatedLightColor,
                                    lightProximityProvider = {
                                        val lp = liveLightPosProvider()
                                        val intensity = liveLightIntensityProvider()
                                        val dist = hypot(center.x - lp.x, center.y - lp.y) / fullSpanPx
                                        val norm = (1f - (dist / 0.68f)).coerceIn(0f, 1f)
                                        (norm * norm * intensity.coerceIn(0f, 1.2f)).coerceIn(0f, 1f)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                        }
                    }
                }

                // LAYER 1.5: Persistent Ghost Trail (origin silhouette + subtle trajectory for last MOVEMENT)
                if (lastMove != null && lastMove.fromIndex != null) {
                    val hideGhostDuringReplayStart = replayPieceId == lastMove.pieceId && isReplayMovementMode
                    GhostTrailOverlay(
                        lastMove = lastMove,
                        originTopLeft = cellTopLeftPx(lastMove.fromIndex),
                        fromCenter = cellCenterPx(lastMove.fromIndex),
                        toCenter = cellCenterPx(lastMove.toIndex),
                        cellSizePx = cellSizePx,
                        isOriginEmpty = gameState.board[lastMove.fromIndex] == null && !hideGhostDuringReplayStart,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(0.5f),
                    )
                }

                // LAYER 1.8: Winning / Replay Comet Trail + Origin/Destination Pulse (100% deferred Draw reads)
                if (lastMove != null) {
                    val pulseCellIndex = lastMove.fromIndex ?: lastMove.toIndex
                    CometAndPulseOverlay(
                        lastMove = lastMove,
                        fromCenter = lastMove.fromIndex?.let(::cellCenterPx),
                        toCenter = cellCenterPx(lastMove.toIndex),
                        pulseCenter = cellCenterPx(pulseCellIndex),
                        cellSizePx = cellSizePx,
                        cometProgressProvider = { cometProgress.value },
                        cometIntensityProvider = { cometIntensity },
                        originPulseProvider = { replayOriginPulse.value },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1.5f),
                    )
                }

                // LAYER 1.9: Departing pieces dissolving smoothly (used by INFINITO cola[0] disappearance)
                vanishingPieces.forEach { vanishingPiece ->
                    key("vanish_${vanishingPiece.id}") {
                        VanishingBoardPiece(
                            piece = vanishingPiece,
                            originOffset = cellTopLeftPx(vanishingPiece.cellIndex),
                            cellSizeDp = cellSizeDp,
                            reduceAnimations = reduceAnimations,
                            onFinished = {
                                vanishingPieces = vanishingPieces.filterNot { it.id == vanishingPiece.id }
                            },
                        )
                    }
                }

                // LAYER 2: Animated tactile pieces tracked by stable UiPiece.id (Spring Physics + Drag + Slow-Mo Replay)
                pieces.forEach { piece ->
                    key(piece.id) {
                        val isDragged = draggingPieceId == piece.id
                        val isSelected = !gameState.isGameOver &&
                            gameState.phase == GamePhase.MOVEMENT &&
                            gameState.selectedCellIndex == piece.cellIndex &&
                            !isDragged
                        val isWinningPiece = celebrationVisible && piece.cellIndex in gameState.winningLine
                        val isDimmed = gameState.winner != null &&
                            gameState.winningLine.isNotEmpty() &&
                            celebrationVisible &&
                            !isWinningPiece
                        val isMovableCandidate = isAwaitingMovementSelection &&
                            piece.player == gameState.currentPlayer
                        val isFadingPiece = !gameState.isGameOver &&
                            piece.cellIndex in fadingCells &&
                            !isDragged &&
                            !isSelected
                        val isExpressiveWinningGlide = lastMove?.isWinningMove == true &&
                            lastMove.pieceId == piece.id &&
                            lastMove.fromIndex != null &&
                            lastLanding?.isDragDrop != true

                        val isThisPieceReplaying = replayPieceId == piece.id
                        val replayStartDelta = if (isThisPieceReplaying && lastMove?.fromIndex != null) {
                            cellTopLeftPx(lastMove.fromIndex) - cellTopLeftPx(lastMove.toIndex)
                        } else {
                            Offset.Zero
                        }

                        AnimatedBoardPiece(
                            piece = piece,
                            targetOffset = cellTopLeftPx(piece.cellIndex),
                            cellSizeDp = cellSizeDp,
                            isSelected = isSelected,
                            isDragged = isDragged,
                            isWinningPiece = isWinningPiece,
                            isDimmed = isDimmed,
                            isExpressiveWinningGlide = isExpressiveWinningGlide,
                            isReplaying = isThisPieceReplaying,
                            isReplayMovement = isThisPieceReplaying && isReplayMovementMode,
                            replayOriginDelta = replayStartDelta,
                            replayMoveProgressProvider = { replayMoveProgress.value },
                            replayLiftProvider = { replayLift.value },
                            replayScaleProvider = { replayScale.value },
                            replayPlacementAlphaProvider = { replayPlacementAlpha.value },
                            dragDeltaProvider = { dragDeltaState.value },
                            peekReleaseDelta = { pendingReleaseDeltas[piece.id] ?: Offset.Zero },
                            consumeReleaseDelta = { pendingReleaseDeltas.remove(piece.id) ?: Offset.Zero },
                            readyHeartbeatProvider = {
                                if (isMovableCandidate) readyHeartbeatState?.value ?: 0f else 0f
                            },
                            isFadingPiece = isFadingPiece,
                            fadingPulseProvider = { fadingPulseState?.value ?: 0f },
                            reduceAnimations = reduceAnimations,
                        )
                    }
                }

                // LAYER 2.5: Live Shift Tip pulsing halos around current player's movable pieces
                if (highlightShiftTipPieces && !isDraggingActive && gameState.selectedCellIndex == null) {
                    val tipPieceCenters = remember(pieces, gameState.currentPlayer, fullSpanPx) {
                        pieces
                            .filter { it.player == gameState.currentPlayer }
                            .map { cellCenterPx(it.cellIndex) }
                    }
                    ShiftTipPieceHalosOverlay(
                        centers = tipPieceCenters,
                        accentColor = gameState.currentPlayer.accentColor(),
                        cellSizePx = cellSizePx,
                        pulseProvider = {
                            if (reduceAnimations) 0.55f else (readyHeartbeatState?.value ?: 0.5f)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(4f),
                    )
                }

                // LAYER 3: Dual-stroke pulsing luminous winning beam + dedicated 120 FPS victory particles
                val winner = gameState.winner
                if (winner != null &&
                    celebrationVisible &&
                    gameState.winningLine.size == GameState.MAX_PIECES_PER_PLAYER
                ) {
                    val winningCenters = remember(gameState.winningLine, fullSpanPx) {
                        gameState.winningLine.map(::cellCenterPx)
                    }
                    WinBeamOverlay(
                        winner = winner,
                        winningCenters = winningCenters,
                        cellSizePx = cellSizePx,
                        playKey = celebrationPlayKey,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(10f),
                    )
                    if (showVictoryParticles && !reduceAnimations) {
                        VictoryParticlesOverlay(
                            winner = winner,
                            winningCenters = winningCenters,
                            cellSizePx = cellSizePx,
                            playKey = celebrationPlayKey,
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(11f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GhostTrailOverlay(
    lastMove: LastMove,
    originTopLeft: Offset,
    fromCenter: Offset,
    toCenter: Offset,
    cellSizePx: Float,
    isOriginEmpty: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = lastMove.player.accentColor()
    val highlight = lastMove.player.highlightColor()
    val isWinning = lastMove.isWinningMove

    val dashEffect = remember {
        PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
    }

    Canvas(modifier = modifier) {
        val cornerPx = CellCornerRadius.toPx()
        val cornerRadius = CornerRadius(cornerPx, cornerPx)

        // 1. Origin cell subtle rim + translucent dashed piece silhouette (when empty)
        if (isOriginEmpty) {
            val rimAlpha = if (isWinning) 0.42f else 0.24f
            val silhouetteAlpha = if (isWinning) 0.36f else 0.26f

            drawRoundRect(
                color = accent.copy(alpha = rimAlpha),
                topLeft = originTopLeft + Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(cellSizePx - 2.dp.toPx(), cellSizePx - 2.dp.toPx()),
                cornerRadius = cornerRadius,
                style = Stroke(width = 1.25.dp.toPx(), pathEffect = dashEffect),
            )

            val ghostSpan = cellSizePx * 0.46f
            val half = ghostSpan / 2f
            val strokePx = (cellSizePx * 0.085f).coerceAtLeast(3f)

            when (lastMove.player) {
                Player.X -> {
                    drawLine(
                        color = accent.copy(alpha = silhouetteAlpha),
                        start = Offset(fromCenter.x - half, fromCenter.y - half),
                        end = Offset(fromCenter.x + half, fromCenter.y + half),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                        pathEffect = dashEffect,
                    )
                    drawLine(
                        color = accent.copy(alpha = silhouetteAlpha),
                        start = Offset(fromCenter.x + half, fromCenter.y - half),
                        end = Offset(fromCenter.x - half, fromCenter.y + half),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                        pathEffect = dashEffect,
                    )
                }

                Player.O -> {
                    drawCircle(
                        color = accent.copy(alpha = silhouetteAlpha),
                        radius = half,
                        center = fromCenter,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            pathEffect = dashEffect,
                        ),
                    )
                }
            }
        }

        // 2. Clean gradient trajectory connecting origin center -> destination center
        val dx = toCenter.x - fromCenter.x
        val dy = toCenter.y - fromCenter.y
        val dist = hypot(dx, dy)
        if (dist > cellSizePx * 0.4f) {
            val ux = dx / dist
            val uy = dy / dist
            val trimStart = cellSizePx * 0.27f
            val trimEnd = cellSizePx * 0.31f
            val lineStart = Offset(fromCenter.x + ux * trimStart, fromCenter.y + uy * trimStart)
            val lineEnd = Offset(toCenter.x - ux * trimEnd, toCenter.y - uy * trimEnd)

            val startAlpha = if (isWinning) 0.12f else 0.06f
            val endAlpha = if (isWinning) 0.56f else 0.36f
            val lineStroke = if (isWinning) 2.5.dp.toPx() else 2.0.dp.toPx()

            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = startAlpha),
                        lerp(accent, highlight, 0.3f).copy(alpha = endAlpha),
                    ),
                    start = lineStart,
                    end = lineEnd,
                ),
                start = lineStart,
                end = lineEnd,
                strokeWidth = lineStroke,
                cap = StrokeCap.Round,
            )

            // Crisp minimal directional chevron at tip pointing toward destination
            val headLen = 6.5.dp.toPx()
            val perpX = -uy
            val perpY = ux
            val backX = lineEnd.x - ux * headLen
            val backY = lineEnd.y - uy * headLen
            val wing = headLen * 0.58f

            val chevron = Path().apply {
                moveTo(backX + perpX * wing, backY + perpY * wing)
                lineTo(lineEnd.x, lineEnd.y)
                lineTo(backX - perpX * wing, backY - perpY * wing)
            }
            drawPath(
                path = chevron,
                color = lerp(accent, highlight, 0.35f).copy(alpha = endAlpha * 1.1f),
                style = Stroke(
                    width = lineStroke,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
private fun CometAndPulseOverlay(
    lastMove: LastMove,
    fromCenter: Offset?,
    toCenter: Offset,
    pulseCenter: Offset,
    cellSizePx: Float,
    cometProgressProvider: () -> Float,
    cometIntensityProvider: () -> Float,
    originPulseProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val accent = lastMove.player.accentColor()
    val highlight = lastMove.player.highlightColor()

    Canvas(modifier = modifier) {
        // 1. Origin / Destination replay highlight pulse
        val pulse = originPulseProvider()
        if (pulse in 0.005f..0.995f) {
            val fade = (1f - pulse) * (1f - pulse)
            val ringRadius = cellSizePx * (0.20f + 0.32f * pulse)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.34f * fade),
                        Color.Transparent,
                    ),
                    center = pulseCenter,
                    radius = cellSizePx * 0.56f,
                ),
                center = pulseCenter,
                radius = cellSizePx * 0.56f,
            )
            drawCircle(
                color = lerp(accent, Color.White, 0.35f).copy(alpha = 0.80f * fade),
                radius = ringRadius,
                center = pulseCenter,
                style = Stroke(width = (3.2.dp.toPx() * (1f - pulse * 0.45f)).coerceAtLeast(1.2f)),
            )
        }

        // 2. Luminous Comet Trail following the winning / replayed piece from origin to destination
        val p = cometProgressProvider()
        if (fromCenter != null && p in 0.005f..0.995f) {
            val intensity = cometIntensityProvider().coerceIn(0.5f, 1.8f)
            val tailT = (p - 0.58f).coerceAtLeast(0f)
            val tailPos = Offset(
                x = fromCenter.x + (toCenter.x - fromCenter.x) * tailT,
                y = fromCenter.y + (toCenter.y - fromCenter.y) * tailT,
            )
            val headPos = Offset(
                x = fromCenter.x + (toCenter.x - fromCenter.x) * p,
                y = fromCenter.y + (toCenter.y - fromCenter.y) * p,
            )

            val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
            val fadeOut = (1f - ((p - 0.72f) / 0.28f).coerceIn(0f, 1f))
            val env = fadeIn * fadeOut

            // Wide diffuse colored aura ribbon
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        accent.copy(alpha = (0.34f * intensity * env).coerceIn(0f, 0.75f)),
                    ),
                    start = tailPos,
                    end = headPos,
                ),
                start = tailPos,
                end = headPos,
                strokeWidth = (22.dp * intensity).toPx(),
                cap = StrokeCap.Round,
            )

            // Crisp luminous comet core
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        lerp(highlight, Color.White, 0.55f).copy(
                            alpha = (0.68f * intensity * env).coerceIn(0f, 0.95f),
                        ),
                    ),
                    start = tailPos,
                    end = headPos,
                ),
                start = tailPos,
                end = headPos,
                strokeWidth = (6.5.dp * intensity).toPx(),
                cap = StrokeCap.Round,
            )

            // Glowing comet head spark
            drawCircle(
                color = Color.White.copy(alpha = (0.72f * env).coerceIn(0f, 0.9f)),
                radius = (5.5.dp * intensity).toPx(),
                center = headPos,
            )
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
    isDragHovered: Boolean,
    isWinningCell: Boolean,
    isFadingCell: Boolean,
    pulseProvider: () -> Float,
    fadingPulseProvider: () -> Float,
    lightColor: Color,
    lightProximityProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val wellShape = RoundedCornerShape(CellCornerRadius)
    val activeAccent = currentPlayer.accentColor()
    val winnerAccent = winner?.accentColor() ?: activeAccent
    val fadingDashEffect = remember {
        PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
    }

    val cellPrefix = stringResource(R.string.a11y_board_cell_prefix, index + 1)
    val cellStateDesc = when {
        occupant != null -> stringResource(R.string.a11y_board_cell_piece, occupant.name)
        isAvailableTarget -> stringResource(R.string.a11y_board_cell_available)
        else -> stringResource(R.string.a11y_board_cell_empty)
    }
    val selectedSuffix = if (isSelected) stringResource(R.string.a11y_board_cell_selected) else ""
    val winningSuffix = if (isWinningCell) stringResource(R.string.a11y_board_cell_winning) else ""
    val fadingSuffix = if (isFadingCell) stringResource(R.string.a11y_board_cell_fading) else ""
    val wellDescription = cellPrefix + cellStateDesc + selectedSuffix + winningSuffix + fadingSuffix

    val selectedTintAlphaState = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "wellSelectedAlpha",
    )

    val hoverTintAlphaState = animateFloatAsState(
        targetValue = if (isDragHovered) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "wellHoverAlpha",
    )

    val winningTintAlphaState = animateFloatAsState(
        targetValue = if (isWinningCell) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "wellWinningAlpha",
    )

    Box(
        modifier = modifier
            .clip(wellShape)
            .semantics {
                contentDescription = wellDescription
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pulseFraction = pulseProvider()
            val clampedProx = lightProximityProvider().coerceIn(0f, 1f)
            val selectedTintAlpha = selectedTintAlphaState.value
            val hoverTintAlpha = hoverTintAlphaState.value
            val winningTintAlpha = winningTintAlphaState.value

            val cornerPx = CellCornerRadius.toPx()
            val cornerRadius = CornerRadius(cornerPx, cornerPx)

            // Crisp dark-graphite well (clear figure-ground contrast vs obsidian chassis while letting GPU light glow through)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        CellWellTop.copy(alpha = 0.90f),
                        CellWellBottom.copy(alpha = 0.86f),
                    ),
                ),
                cornerRadius = cornerRadius,
            )

            // Soft inner top shadow simulating a subtly recessed tactile tile without darkening it into the frame
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.30f),
                        Color.Black.copy(alpha = 0.08f),
                        Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height * 0.32f,
                ),
                cornerRadius = cornerRadius,
            )

            // Reactive proximity sheen inside wells closest to the GPU point light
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

            // Quiet subtle socket depression beneath a lifted/dragged piece
            if (selectedTintAlpha > 0.01f) {
                drawRoundRect(
                    color = currentPlayer.containerColor().copy(alpha = 0.28f * selectedTintAlpha),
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

            // Soft illumination on available empty destinations (+ stronger live hover glow during drag)
            if (isAvailableTarget) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val mistAlpha = (0.06f + 0.09f * pulseFraction + 0.18f * hoverTintAlpha).coerceIn(0f, 0.38f)
                val dotRadius = size.minDimension * (0.070f + 0.014f * pulseFraction + 0.022f * hoverTintAlpha)

                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = mistAlpha),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = size.minDimension * 0.68f,
                    ),
                    cornerRadius = cornerRadius,
                )

                drawCircle(
                    color = activeAccent.copy(alpha = (0.44f + 0.34f * pulseFraction + 0.22f * hoverTintAlpha).coerceIn(0f, 1f)),
                    radius = dotRadius,
                    center = center,
                )
            }

            // Defined graphite-slate rim bevel catching both ambient light and nearby GPU point light
            val strokePx = 1.25.dp.toPx()
            val reactiveBevelTop = lerp(
                CellIdleRimTop,
                lightColor.copy(alpha = 0.45f),
                clampedProx * 0.45f,
            )
            val reactiveBevelBottom = lerp(
                CellIdleRimBottom,
                lightColor.copy(alpha = 0.65f),
                clampedProx * 0.72f,
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        reactiveBevelTop,
                        lerp(CellIdleRimTop, CellIdleRimBottom, 0.5f),
                        reactiveBevelBottom,
                    ),
                ),
                topLeft = Offset(strokePx / 2f, strokePx / 2f),
                size = Size(size.width - strokePx, size.height - strokePx),
                cornerRadius = cornerRadius,
                style = Stroke(width = strokePx),
            )

            // Clean single contextual rim (winning > hovered drag target > subtle selected > pulsing destination)
            val accentBorderColor = when {
                winningTintAlpha > 0.01f -> winnerAccent.copy(alpha = 0.85f * winningTintAlpha)
                hoverTintAlpha > 0.01f -> activeAccent.copy(alpha = (0.35f + 0.55f * hoverTintAlpha).coerceIn(0f, 0.92f))
                selectedTintAlpha > 0.01f -> activeAccent.copy(alpha = 0.40f * selectedTintAlpha)
                isAvailableTarget -> activeAccent.copy(alpha = 0.24f + 0.36f * pulseFraction)
                else -> Color.Transparent
            }
            if (accentBorderColor.alpha > 0.01f) {
                val highlightStroke = if (isWinningCell || isDragHovered) 2.dp.toPx() else 1.4.dp.toPx()
                drawRoundRect(
                    color = accentBorderColor,
                    topLeft = Offset(highlightStroke / 2f, highlightStroke / 2f),
                    size = Size(size.width - highlightStroke, size.height - highlightStroke),
                    cornerRadius = cornerRadius,
                    style = Stroke(width = highlightStroke),
                )
            }

            if (isFadingCell && occupant != null && winningTintAlpha <= 0.01f) {
                val fadePulse = fadingPulseProvider().coerceIn(0f, 1f)
                val fadeStroke = 1.6.dp.toPx()
                drawRoundRect(
                    color = occupant.accentColor().copy(alpha = (0.28f + 0.54f * fadePulse).coerceIn(0f, 0.9f)),
                    topLeft = Offset(fadeStroke / 2f, fadeStroke / 2f),
                    size = Size(size.width - fadeStroke, size.height - fadeStroke),
                    cornerRadius = cornerRadius,
                    style = Stroke(width = fadeStroke, pathEffect = fadingDashEffect),
                )
            }
        }
    }
}

@Composable
private fun ShiftTipPieceHalosOverlay(
    centers: List<Offset>,
    accentColor: Color,
    cellSizePx: Float,
    pulseProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val pulse = pulseProvider().coerceIn(0f, 1f)
        val baseRadius = cellSizePx * 0.34f
        val ringRadius = baseRadius + cellSizePx * 0.06f * pulse
        val ringAlpha = 0.28f + 0.42f * pulse
        val strokePx = 2.0.dp.toPx()

        for (i in centers.indices) {
            val center = centers[i]
            drawCircle(
                color = accentColor.copy(alpha = ringAlpha * 0.22f),
                radius = ringRadius + 4.dp.toPx(),
                center = center,
                style = Stroke(width = strokePx * 2.2f),
            )
            drawCircle(
                color = accentColor.copy(alpha = ringAlpha),
                radius = ringRadius,
                center = center,
                style = Stroke(width = strokePx),
            )
        }
    }
}

@Composable
private fun VanishingBoardPiece(
    piece: UiPiece,
    originOffset: Offset,
    cellSizeDp: Dp,
    reduceAnimations: Boolean,
    onFinished: () -> Unit,
) {
    val latestOnFinished = rememberUpdatedState(onFinished)
    val scale = remember(piece.id) { Animatable(1f) }
    val alpha = remember(piece.id) { Animatable(0.84f) }

    LaunchedEffect(piece.id) {
        val durationMs = if (reduceAnimations) 80 else 190
        launch {
            scale.animateTo(
                targetValue = if (reduceAnimations) 0.85f else 0.28f,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            )
        }
        alpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        )
        latestOnFinished.value()
    }

    Box(
        modifier = Modifier
            .zIndex(0.9f)
            .offset {
                IntOffset(
                    x = originOffset.x.roundToInt(),
                    y = originOffset.y.roundToInt(),
                )
            }
            .size(cellSizeDp)
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
                this.alpha = alpha.value
            },
        contentAlignment = Alignment.Center,
    ) {
        PieceView(
            player = piece.player,
            isHighlighted = false,
            strokeWidthFraction = 0.20f,
            showDepth = true,
            modifier = Modifier.fillMaxSize(0.76f),
        )
    }
}

@Composable
private fun AnimatedBoardPiece(
    piece: UiPiece,
    targetOffset: Offset,
    cellSizeDp: Dp,
    isSelected: Boolean,
    isDragged: Boolean,
    isWinningPiece: Boolean,
    isDimmed: Boolean,
    isExpressiveWinningGlide: Boolean,
    isReplaying: Boolean,
    isReplayMovement: Boolean,
    replayOriginDelta: Offset,
    replayMoveProgressProvider: () -> Float,
    replayLiftProvider: () -> Float,
    replayScaleProvider: () -> Float,
    replayPlacementAlphaProvider: () -> Float,
    dragDeltaProvider: () -> Offset,
    peekReleaseDelta: () -> Offset,
    consumeReleaseDelta: () -> Offset,
    readyHeartbeatProvider: () -> Float,
    isFadingPiece: Boolean,
    fadingPulseProvider: () -> Float,
    reduceAnimations: Boolean,
) {
    val isPreview = LocalInspectionMode.current
    val density = LocalDensity.current

    // Spring-driven board position (supports 2-tap slide, expressive winning glide, drag settle & snap-back)
    val pieceOffset = remember(piece.id) { Animatable(targetOffset, Offset.VectorConverter) }

    LaunchedEffect(isDragged, targetOffset, reduceAnimations) {
        if (isDragged) return@LaunchedEffect

        val releaseDelta = consumeReleaseDelta()
        if (releaseDelta != Offset.Zero) {
            pieceOffset.snapTo(pieceOffset.value + releaseDelta)
        }
        if (pieceOffset.value != targetOffset) {
            val spec: AnimationSpec<Offset> = when {
                reduceAnimations -> tween<Offset>(durationMillis = 150, easing = FastOutSlowInEasing)
                isExpressiveWinningGlide && releaseDelta == Offset.Zero ->
                    tween<Offset>(durationMillis = WIN_GLIDE_DURATION_MS, easing = FastOutSlowInEasing)

                else -> spring<Offset>(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow,
                )
            }
            pieceOffset.animateTo(
                targetValue = targetOffset,
                animationSpec = spec,
            )
        }
    }

    // Elastic pop-in entrance when placed on the board
    val entryScale = remember(piece.id) { Animatable(if (isPreview || reduceAnimations) 1f else 0.30f) }
    val entryAlpha = remember(piece.id) { Animatable(if (isPreview) 1f else 0f) }

    LaunchedEffect(piece.id) {
        if (!isPreview) {
            launch {
                entryAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = if (reduceAnimations) 90 else 130),
                )
            }
            if (!reduceAnimations) {
                entryScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.54f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
        }
    }

    // Physical "lift" (1.10f when tapped/selected, 1.15f + -18.dp thumb offset when dragged)
    val liftFractionState = animateFloatAsState(
        targetValue = if (isSelected || isDragged) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pieceLift_${piece.id}",
    )

    val dragLiftFractionState = animateFloatAsState(
        targetValue = if (isDragged) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pieceDragLift_${piece.id}",
    )

    val stateScaleState = animateFloatAsState(
        targetValue = when {
            isDragged -> 1.15f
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

    val selectLiftUpPx = with(density) { 7.dp.toPx() }
    val dragExtraLiftUpPx = with(density) { 11.dp.toPx() }
    val replayLiftUpPx = with(density) { 10.dp.toPx() }

    val isSpringMoving = pieceOffset.isRunning
    val zOrder = when {
        isDragged || isReplaying -> 6f
        isSelected -> 4f
        isSpringMoving -> 3f
        isWinningPiece -> 2f
        else -> 1f
    }

    Box(
        modifier = Modifier
            .zIndex(zOrder)
            .offset {
                val pos = pieceOffset.value
                IntOffset(
                    x = pos.x.roundToInt(),
                    y = pos.y.roundToInt(),
                )
            }
            .size(cellSizeDp)
            .graphicsLayer {
                val activeDelta = if (isDragged) dragDeltaProvider() else peekReleaseDelta()
                val readyBreath = 1f + 0.032f * readyHeartbeatProvider()

                val replayOffsetX: Float
                val replayOffsetY: Float
                val replayScaleMult: Float
                val replayAlphaMult: Float

                if (isReplaying) {
                    if (isReplayMovement) {
                        val remaining = 1f - replayMoveProgressProvider()
                        replayOffsetX = replayOriginDelta.x * remaining
                        replayOffsetY = replayOriginDelta.y * remaining - replayLiftUpPx * replayLiftProvider()
                        replayScaleMult = replayScaleProvider()
                        replayAlphaMult = 1f
                    } else {
                        replayOffsetX = 0f
                        replayOffsetY = 0f
                        replayScaleMult = replayScaleProvider()
                        replayAlphaMult = replayPlacementAlphaProvider()
                    }
                } else {
                    replayOffsetX = 0f
                    replayOffsetY = 0f
                    replayScaleMult = 1f
                    replayAlphaMult = 1f
                }

                val combinedScale = entryScale.value * stateScaleState.value * readyBreath * replayScaleMult
                val fadingScale = if (isFadingPiece && !reduceAnimations) {
                    0.94f + 0.06f * fadingPulseProvider().coerceIn(0f, 1f)
                } else {
                    1f
                }
                val fadingAlpha = if (isFadingPiece) {
                    if (reduceAnimations) {
                        0.48f
                    } else {
                        0.28f + 0.62f * fadingPulseProvider().coerceIn(0f, 1f)
                    }
                } else {
                    1f
                }
                scaleX = combinedScale * fadingScale
                scaleY = combinedScale * fadingScale
                translationX = activeDelta.x + replayOffsetX
                translationY = activeDelta.y + replayOffsetY -
                    (selectLiftUpPx * liftFractionState.value) -
                    (dragExtraLiftUpPx * dragLiftFractionState.value)
                alpha = entryAlpha.value * dimAlphaState.value * replayAlphaMult * fadingAlpha
            },
        contentAlignment = Alignment.Center,
    ) {
        PieceView(
            player = piece.player,
            liftProvider = {
                if (isReplaying && isReplayMovement) {
                    replayLiftProvider()
                } else {
                    liftFractionState.value
                }
            },
            readyPulseProvider = readyHeartbeatProvider,
            isHighlighted = isSelected || isDragged || isWinningPiece || isReplaying,
            strokeWidthFraction = 0.20f,
            showDepth = true,
            modifier = Modifier.fillMaxSize(0.76f),
        )
    }
}

@Composable
private fun WinBeamOverlay(
    winner: Player,
    winningCenters: List<Offset>,
    cellSizePx: Float,
    playKey: Int,
    modifier: Modifier = Modifier,
) {
    val isPreview = LocalInspectionMode.current
    val accent = winner.accentColor()
    val highlight = winner.highlightColor()

    val lineProgress = remember(winningCenters, playKey) {
        Animatable(if (isPreview) 1f else 0f)
    }

    val beamPulseState = if (isPreview) {
        remember { mutableFloatStateOf(0.72f) }
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "winningBeamPulseTransition")
        pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "winningBeamPulse",
        )
    }

    LaunchedEffect(winningCenters, playKey) {
        if (!isPreview) {
            lineProgress.snapTo(0f)
            lineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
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
        val beamPulse = beamPulseState.value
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
    }
}
