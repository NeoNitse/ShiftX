package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.R
import com.sv.shiftxo.domain.model.GamePhase
import com.sv.shiftxo.domain.model.GameState
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameMode
import com.sv.shiftxo.presentation.state.MatchConfig
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
import com.sv.shiftxo.presentation.ui.theme.TextHudBright
import com.sv.shiftxo.presentation.ui.theme.TextScoreInactive
import com.sv.shiftxo.presentation.ui.theme.TextSecondary
import com.sv.shiftxo.presentation.ui.theme.accentColor
import com.sv.shiftxo.presentation.ui.theme.containerColor
import com.sv.shiftxo.presentation.ui.theme.highlightColor

private val PillOuterShape = RoundedCornerShape(20.dp)
private val PillHalfShape = RoundedCornerShape(16.dp)

@Composable
fun ScoreHeader(
    scoreX: Int,
    scoreO: Int,
    draws: Int,
    currentPlayer: Player,
    phase: GamePhase,
    winner: Player?,
    isDraw: Boolean,
    remainingPiecesX: Int,
    remainingPiecesO: Int,
    matchConfig: MatchConfig,
    isCpuThinking: Boolean,
    modifier: Modifier = Modifier,
) {
    val isXHighlighted = (!isDraw && winner == null && currentPlayer == Player.X) || winner == Player.X
    val isOHighlighted = (!isDraw && winner == null && currentPlayer == Player.O) || winner == Player.O
    val targetWins = matchConfig.series.targetWins
    val isVsCpu = matchConfig.mode == GameMode.VS_CPU

    val cpuPulseState = if (isVsCpu && isCpuThinking) {
        rememberCpuThinkingPulse()
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(PillOuterShape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SurfaceElevatedTop.copy(alpha = 0.78f),
                        SurfaceElevatedBottom.copy(alpha = 0.86f),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(CardTopRim, SubtleOutline.copy(alpha = 0.90f)),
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
                targetWins = targetWins,
                phase = phase,
                variant = matchConfig.variant,
                remainingPieces = remainingPiecesX,
                isHighlighted = isXHighlighted,
                isNeutralDraw = isDraw,
                isCpuSide = false,
                thinkingPulseProvider = { 0f },
                mirrorLayout = false,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )

            CenterDividerOrDraws(draws = draws)

            ScoreHalf(
                player = Player.O,
                score = scoreO,
                targetWins = targetWins,
                phase = phase,
                variant = matchConfig.variant,
                remainingPieces = remainingPiecesO,
                isHighlighted = isOHighlighted,
                isNeutralDraw = isDraw,
                isCpuSide = isVsCpu,
                thinkingPulseProvider = { cpuPulseState?.value ?: 0f },
                mirrorLayout = true,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun rememberCpuThinkingPulse(): State<Float> {
    val isPreview = LocalInspectionMode.current
    if (isPreview) return remember { mutableFloatStateOf(0.75f) }

    val transition = rememberInfiniteTransition(label = "cpuThinkingTransition")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "cpuThinkingPulse",
    )
}

@Composable
private fun CenterDividerOrDraws(draws: Int) {
    AnimatedContent(
        targetState = draws > 0,
        transitionSpec = {
            fadeIn(tween(200)) togetherWith fadeOut(tween(160))
        },
        label = "drawsDividerTransition",
    ) { hasDraws ->
        if (hasDraws) {
            val drawsDescription = if (draws == 1) {
                stringResource(R.string.a11y_draws_one)
            } else {
                stringResource(R.string.a11y_draws_other, draws)
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CellWellTop.copy(alpha = 0.90f))
                    .border(0.9.dp, SubtleOutline.copy(alpha = 0.90f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp)
                    .semantics { contentDescription = drawsDescription },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "= $draws",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.2.sp,
                    ),
                    color = TextScoreInactive,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .padding(horizontal = 5.dp)
                    .width(1.dp)
                    .height(24.dp)
                    .background(SubtleOutline.copy(alpha = 0.85f)),
            )
        }
    }
}

@Composable
private fun ScoreHalf(
    player: Player,
    score: Int,
    targetWins: Int?,
    phase: GamePhase,
    variant: GameVariant,
    remainingPieces: Int,
    isHighlighted: Boolean,
    isNeutralDraw: Boolean,
    isCpuSide: Boolean,
    thinkingPulseProvider: () -> Float,
    mirrorLayout: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = player.accentColor()
    val container = player.containerColor()

    val halfAlphaState = animateFloatAsState(
        targetValue = when {
            isNeutralDraw -> 0.86f
            isHighlighted -> 1f
            else -> 0.64f
        },
        animationSpec = tween(durationMillis = 240),
        label = "scoreHalfAlpha_${player.name}",
    )

    val glowStrengthState = animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "scoreHalfGlow_${player.name}",
    )

    val bgColor by animateColorAsState(
        targetValue = if (isHighlighted) container.copy(alpha = 0.84f) else Color.Transparent,
        animationSpec = tween(durationMillis = 240),
        label = "scoreHalfBg_${player.name}",
    )

    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) accent.copy(alpha = 0.82f) else Color.Transparent,
        animationSpec = tween(durationMillis = 240),
        label = "scoreHalfBorder_${player.name}",
    )

    // High-contrast typography: pure white when active, crisp light gray when inactive
    val scoreColor by animateColorAsState(
        targetValue = if (isHighlighted) Color.White else TextScoreInactive,
        animationSpec = tween(durationMillis = 220),
        label = "scoreTextColor_${player.name}",
    )

    val sideName = if (isCpuSide) {
        stringResource(R.string.label_cpu)
    } else {
        stringResource(R.string.a11y_player_label, player.name)
    }
    val scoreText = if (targetWins != null) {
        stringResource(R.string.a11y_score_points_of_target, score, targetWins)
    } else {
        stringResource(R.string.a11y_score_points, score)
    }
    val phaseText = when {
        variant == GameVariant.CLASSIC -> stringResource(R.string.a11y_classic_phase)
        phase == GamePhase.PLACEMENT -> stringResource(R.string.a11y_pieces_left_to_place, remainingPieces)
        else -> stringResource(R.string.a11y_movement_phase)
    }
    val activeSuffix = if (isHighlighted) ", ${stringResource(R.string.a11y_active_turn)}" else ""
    val accessibilityLabel = "$sideName, $scoreText, $phaseText$activeSuffix"

    Box(
        modifier = modifier
            .semantics { contentDescription = accessibilityLabel }
            .graphicsLayer { alpha = halfAlphaState.value }
            .clip(PillHalfShape)
            .background(bgColor)
            .drawBehind {
                val glow = glowStrengthState.value
                val cpuPulse = thinkingPulseProvider()
                val totalGlow = (glow * 0.24f + cpuPulse * 0.20f).coerceIn(0f, 0.45f)
                if (totalGlow > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accent.copy(alpha = totalGlow),
                                Color.Transparent,
                            ),
                            center = Offset(
                                x = if (mirrorLayout) size.width * 0.78f else size.width * 0.22f,
                                y = size.height / 2f,
                            ),
                            radius = size.maxDimension * (0.72f + 0.14f * cpuPulse),
                        ),
                    )
                }
            }
            .border(
                width = 1.35.dp,
                color = borderColor,
                shape = PillHalfShape,
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (!mirrorLayout) {
                // Left half (X): [Icon X] + [Score X] paired on left, phase indicator toward center
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PieceView(
                        player = player,
                        modifier = Modifier.size(19.dp),
                        isHighlighted = isHighlighted,
                        strokeWidthFraction = 0.23f,
                        showDepth = false,
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    ScoreDigitWithGems(
                        score = score,
                        targetWins = targetWins,
                        color = scoreColor,
                        accent = accent,
                        highlight = player.highlightColor(),
                        gemsBeforeScore = false,
                        playerName = player.name,
                    )
                }

                if (variant == GameVariant.SHIFT) {
                    PhaseReserveIndicator(
                        phase = phase,
                        remainingPieces = remainingPieces,
                        accent = accent,
                        isActive = isHighlighted,
                        playerName = player.name,
                    )
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            } else {
                // Right half (O) mirrored: phase indicator toward center, [Gems + Score O] + [Icon O / CPU] on right
                if (variant == GameVariant.SHIFT) {
                    PhaseReserveIndicator(
                        phase = phase,
                        remainingPieces = remainingPieces,
                        accent = accent,
                        isActive = isHighlighted,
                        playerName = player.name,
                    )
                } else {
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScoreDigitWithGems(
                        score = score,
                        targetWins = targetWins,
                        color = scoreColor,
                        accent = accent,
                        highlight = player.highlightColor(),
                        gemsBeforeScore = true,
                        playerName = player.name,
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        PieceView(
                            player = player,
                            modifier = Modifier.size(if (isCpuSide) 16.dp else 19.dp),
                            isHighlighted = isHighlighted,
                            strokeWidthFraction = 0.24f,
                            showDepth = false,
                        )
                        if (isCpuSide) {
                            Text(
                                text = stringResource(R.string.label_cpu),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.4.sp,
                                ),
                                color = if (isHighlighted) accent else TextHudBright,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.graphicsLayer {
                                    alpha = 0.80f + 0.20f * thinkingPulseProvider()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreDigitWithGems(
    score: Int,
    targetWins: Int?,
    color: Color,
    accent: Color,
    highlight: Color,
    gemsBeforeScore: Boolean,
    playerName: String,
) {
    val bounceScale = remember(playerName) { Animatable(1f) }
    var previousScore by remember(playerName) { mutableIntStateOf(score) }

    LaunchedEffect(score) {
        if (score > previousScore) {
            bounceScale.snapTo(1.36f)
            bounceScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.42f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
        previousScore = score
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (gemsBeforeScore && targetWins != null) {
            SeriesProgressGems(
                wins = score,
                targetWins = targetWins,
                accent = accent,
                highlight = highlight,
                reverseFill = true,
            )
        }

        Box(
            modifier = Modifier.graphicsLayer {
                val scale = bounceScale.value
                scaleX = scale
                scaleY = scale
            },
            contentAlignment = Alignment.Center,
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
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (!gemsBeforeScore && targetWins != null) {
            SeriesProgressGems(
                wins = score,
                targetWins = targetWins,
                accent = accent,
                highlight = highlight,
                reverseFill = false,
            )
        }
    }
}

@Composable
private fun SeriesProgressGems(
    wins: Int,
    targetWins: Int,
    accent: Color,
    highlight: Color,
    reverseFill: Boolean,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until targetWins) {
            val logicalIndex = if (reverseFill) targetWins - 1 - i else i
            val isLit = logicalIndex < wins
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (isLit) {
                            Brush.verticalGradient(colors = listOf(highlight, accent))
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(CellWellTop, CellWellTop.copy(alpha = 0.85f)),
                            )
                        },
                    )
                    .border(
                        width = 0.85.dp,
                        color = if (isLit) Color.White.copy(alpha = 0.55f) else SubtleOutline,
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun PhaseReserveIndicator(
    phase: GamePhase,
    remainingPieces: Int,
    accent: Color,
    isActive: Boolean,
    playerName: String,
) {
    AnimatedContent(
        targetState = phase,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(initialScale = 0.78f, animationSpec = tween(220))) togetherWith
                (fadeOut(tween(160)) + scaleOut(targetScale = 0.78f, animationSpec = tween(160)))
        },
        label = "phaseReserve_$playerName",
    ) { currentPhase ->
        when (currentPhase) {
            GamePhase.PLACEMENT -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(GameState.MAX_PIECES_PER_PLAYER) { index ->
                        val isRemaining = index < remainingPieces
                        val dotColor = if (isRemaining) accent else CellWellTop.copy(alpha = 0.90f)
                        val borderColor = if (isRemaining) {
                            Color.White.copy(alpha = 0.35f)
                        } else {
                            SubtleOutline.copy(alpha = 0.90f)
                        }

                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(width = 0.85.dp, color = borderColor, shape = CircleShape),
                        )
                    }
                }
            }

            GamePhase.MOVEMENT -> {
                SwapArrowsIcon(
                    tint = if (isActive) accent else TextSecondary.copy(alpha = 0.85f),
                    modifier = Modifier.size(width = 20.dp, height = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun SwapArrowsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.75.dp.toPx()
        val padX = size.width * 0.10f
        val topY = size.height * 0.28f
        val botY = size.height * 0.72f
        val headX = size.width * 0.22f
        val headY = size.height * 0.20f

        // Upper arrow pointing right (->)
        val rightX = size.width - padX
        drawLine(
            color = tint,
            start = Offset(padX, topY),
            end = Offset(rightX, topY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        val rightHead = Path().apply {
            moveTo(rightX - headX, topY - headY)
            lineTo(rightX, topY)
            lineTo(rightX - headX, topY + headY)
        }
        drawPath(
            path = rightHead,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Lower arrow pointing left (<-)
        val leftX = padX
        drawLine(
            color = tint,
            start = Offset(rightX, botY),
            end = Offset(leftX, botY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        val leftHead = Path().apply {
            moveTo(leftX + headX, botY - headY)
            lineTo(leftX, botY)
            lineTo(leftX + headX, botY + headY)
        }
        drawPath(
            path = leftHead,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
