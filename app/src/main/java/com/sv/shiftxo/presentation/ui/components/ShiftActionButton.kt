package com.sv.shiftxo.presentation.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val GlassBaseDark = Color(0xFF12181E)

@Composable
fun ShiftActionButton(
    text: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    minWidth: Dp = 196.dp,
    maxWidth: Dp = 232.dp,
    horizontalPadding: Dp = 28.dp,
    enabled: Boolean = true,
    icon: (@Composable (tint: Color) -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "shiftActionButtonPressScale",
    )

    val enabledAlphaState = animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
        label = "shiftActionButtonEnabledAlpha",
    )

    val buttonHeight = if (compact) 46.dp else 50.dp
    val iconTint = lerp(accentColor, Color.White, 0.16f)

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
                alpha = enabledAlphaState.value
            }
            .drawBehind {
                // Soft, GPU-friendly diffuse outer halo (no Modifier.blur)
                val center = Offset(size.width / 2f, size.height / 2f)
                val glowRadius = size.height * 1.15f
                scale(scaleX = (size.width / size.height) * 0.56f, scaleY = 1.0f, pivot = center) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.24f),
                                accentColor.copy(alpha = 0.08f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = glowRadius,
                        ),
                        center = center,
                        radius = glowRadius,
                    )
                }
            }
            .wrapContentWidth()
            .widthIn(min = minWidth, max = maxWidth)
            .height(buttonHeight)
            .clip(CircleShape)
            .background(GlassBaseDark.copy(alpha = 0.90f))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        accentColor.copy(alpha = 0.14f),
                    ),
                ),
            )
            .drawBehind {
                // Delicate upper glass sheen catching overhead light
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.09f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.45f,
                    ),
                )
            }
            .border(
                width = 1.25.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.85f),
                        accentColor.copy(alpha = 0.35f),
                    ),
                ),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                icon(iconTint)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (compact) 15.sp else 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun ShiftSecondaryCapsuleButton(
    text: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: (@Composable (tint: Color) -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "shiftSecondaryButtonPressScale",
    )

    val enabledAlphaState = animateFloatAsState(
        targetValue = if (enabled) 1f else 0.42f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
        label = "shiftSecondaryButtonEnabledAlpha",
    )

    val iconTint = lerp(accentColor, Color.White, 0.22f)

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
                alpha = enabledAlphaState.value
            }
            .wrapContentWidth()
            .widthIn(min = 108.dp, max = 144.dp)
            .height(46.dp)
            .clip(CircleShape)
            .background(GlassBaseDark.copy(alpha = 0.88f))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.14f),
                        accentColor.copy(alpha = 0.05f),
                    ),
                ),
            )
            .border(
                width = 1.1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.58f),
                        accentColor.copy(alpha = 0.22f),
                    ),
                ),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (icon != null) {
                icon(iconTint)
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                ),
                color = Color.White.copy(alpha = 0.94f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun ShiftCircleIconButton(
    accentColor: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    enabled: Boolean = true,
    icon: @Composable (tint: Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScaleState = animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "shiftCircleButtonPressScale",
    )

    val enabledAlphaState = animateFloatAsState(
        targetValue = if (enabled) 1f else 0.45f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
        label = "shiftCircleButtonEnabledAlpha",
    )

    val iconTint = lerp(accentColor, Color.White, 0.20f)

    Box(
        modifier = modifier
            .semantics {
                this.contentDescription = contentDescription
            }
            .graphicsLayer {
                val s = pressScaleState.value
                scaleX = s
                scaleY = s
                alpha = enabledAlphaState.value
            }
            .drawBehind {
                val center = Offset(size.toPx() / 2f, size.toPx() / 2f)
                val glowRadius = size.toPx() * 0.92f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.24f),
                            accentColor.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = glowRadius,
                    ),
                    center = center,
                    radius = glowRadius,
                )
            }
            .size(size)
            .clip(CircleShape)
            .background(GlassBaseDark.copy(alpha = 0.90f))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        accentColor.copy(alpha = 0.14f),
                    ),
                ),
            )
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.09f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = this.size.height * 0.45f,
                    ),
                )
            }
            .border(
                width = 1.25.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.85f),
                        accentColor.copy(alpha = 0.35f),
                    ),
                ),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        icon(iconTint)
    }
}

@Composable
fun ShiftPlayIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.26f, h * 0.18f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.26f, h * 0.82f)
            close()
        }
        drawPath(path = path, color = tint, style = Fill)
        drawPath(
            path = path,
            color = tint,
            style = Stroke(
                width = 2.0.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
fun ShiftReplayIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.9.dp.toPx()
        val inset = strokePx * 1.15f
        val diameter = (size.minDimension - inset * 2f).coerceAtLeast(1f)
        val topLeft = Offset(
            x = (size.width - diameter) / 2f,
            y = (size.height - diameter) / 2f,
        )

        drawArc(
            color = tint,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(diameter, diameter),
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )

        val tipX = topLeft.x + diameter * 0.82f
        val tipY = topLeft.y + diameter * 0.14f
        val arrowLen = diameter * 0.26f
        val arrowPath = Path().apply {
            moveTo(tipX - arrowLen * 0.95f, tipY + arrowLen * 0.05f)
            lineTo(tipX, tipY)
            lineTo(tipX - arrowLen * 0.12f, tipY + arrowLen * 0.92f)
        }
        drawPath(
            path = arrowPath,
            color = tint,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
