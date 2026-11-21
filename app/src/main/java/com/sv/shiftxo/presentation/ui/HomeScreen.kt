package com.sv.shiftxo.presentation.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameMode
import com.sv.shiftxo.presentation.state.MatchConfig
import com.sv.shiftxo.presentation.state.MatchSeries
import com.sv.shiftxo.presentation.state.displayLabel
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.shaders.AmbientMeshBackground
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.PlayerOColor
import com.sv.shiftxo.presentation.ui.theme.PlayerOContainer
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
import com.sv.shiftxo.presentation.ui.theme.PlayerXContainer
import com.sv.shiftxo.presentation.ui.theme.PlayerXOnAccent
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
import com.sv.shiftxo.presentation.ui.theme.TextMuted
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    initialConfig: MatchConfig,
    onPlayClick: (MatchConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedMode by remember(initialConfig) { mutableStateOf(initialConfig.mode) }
    var selectedDifficulty by remember(initialConfig) { mutableStateOf(initialConfig.cpuDifficulty) }
    var selectedSeries by remember(initialConfig) { mutableStateOf(initialConfig.series) }

    val activeAccent = if (selectedMode == GameMode.VS_CPU) PlayerXColor else PlayerOColor

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMeshBackground(
            accentColor = activeAccent,
            modifier = Modifier.fillMaxSize(),
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Spacer(modifier = Modifier.height(12.dp))

                    HomeBrandHero()

                    Spacer(modifier = Modifier.height(34.dp))

                    // Primary Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ModeCard(
                            title = "Contra CPU",
                            subtitle = "Tú (X) vs IA (O)",
                            accent = PlayerXColor,
                            container = PlayerXContainer,
                            isSelected = selectedMode == GameMode.VS_CPU,
                            onClick = { selectedMode = GameMode.VS_CPU },
                            icon = { tint ->
                                CpuChipIcon(tint = tint, modifier = Modifier.size(24.dp))
                            },
                            modifier = Modifier.weight(1f),
                        )

                        ModeCard(
                            title = "2 Jugadores",
                            subtitle = "Mismo dispositivo",
                            accent = PlayerOColor,
                            container = PlayerOContainer,
                            isSelected = selectedMode == GameMode.LOCAL_TWO_PLAYERS,
                            onClick = { selectedMode = GameMode.LOCAL_TWO_PLAYERS },
                            icon = { tint ->
                                DualPlayersIcon(tint = tint, modifier = Modifier.size(24.dp))
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // CPU Difficulty Selector (animated reveal when VS_CPU is active)
                    AnimatedVisibility(
                        visible = selectedMode == GameMode.VS_CPU,
                        enter = fadeIn(tween(220)) + expandVertically(animationSpec = tween(240)),
                        exit = fadeOut(tween(160)) + shrinkVertically(animationSpec = tween(200)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SelectorLabel(text = "Dificultad")
                            SegmentedPillRow(
                                items = CpuDifficulty.entries,
                                selectedItem = selectedDifficulty,
                                labelFor = { it.displayLabel() },
                                accent = PlayerXColor,
                                container = PlayerXContainer,
                                onSelect = { selectedDifficulty = it },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Match Series Format Selector
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelectorLabel(text = "Formato")
                        SegmentedPillRow(
                            items = MatchSeries.entries,
                            selectedItem = selectedSeries,
                            labelFor = { it.displayLabel() },
                            accent = activeAccent,
                            container = if (selectedMode == GameMode.VS_CPU) PlayerXContainer else PlayerOContainer,
                            onSelect = { selectedSeries = it },
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Protagonist CTA anchored in natural thumb zone
                val ctaShape = RoundedCornerShape(18.dp)
                Button(
                    onClick = {
                        onPlayClick(
                            MatchConfig(
                                mode = selectedMode,
                                cpuDifficulty = selectedDifficulty,
                                series = selectedSeries,
                            ),
                        )
                    },
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .height(56.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = ctaShape,
                            ambientColor = PlayerXColor,
                            spotColor = PlayerXColor,
                        ),
                    shape = ctaShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlayerXColor,
                        contentColor = PlayerXOnAccent,
                    ),
                ) {
                    Text(
                        text = "Jugar",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.2.sp,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeBrandHero() {
    val emblemShape = RoundedCornerShape(18.dp)
    val brandStyle = MaterialTheme.typography.headlineLarge.copy(
        fontSize = 40.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.0).sp,
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(emblemShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SurfaceElevatedTop.copy(alpha = 0.80f),
                            SurfaceElevatedBottom.copy(alpha = 0.88f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(CardTopRim, SubtleOutline),
                    ),
                    shape = emblemShape,
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PieceView(
                player = Player.X,
                modifier = Modifier.size(26.dp),
                isHighlighted = true,
                strokeWidthFraction = 0.22f,
                showDepth = true,
            )
            Text(
                text = "⇄",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = TextMuted,
                maxLines = 1,
                softWrap = false,
            )
            PieceView(
                player = Player.O,
                modifier = Modifier.size(26.dp),
                isHighlighted = true,
                strokeWidthFraction = 0.22f,
                showDepth = true,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Shift",
                style = brandStyle,
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = "X",
                style = brandStyle,
                color = PlayerXColor,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = "O",
                style = brandStyle,
                color = PlayerOColor,
                maxLines = 1,
                softWrap = false,
            )
        }

        Text(
            text = "3 fichas · Coloca y desliza",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp,
            ),
            color = TextSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    accent: Color,
    container: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(22.dp)

    val scaleState = animateFloatAsState(
        targetValue = if (isSelected) 1.02f else 0.99f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "modeCardScale_$title",
    )

    val bgTop by animateColorAsState(
        targetValue = if (isSelected) container.copy(alpha = 0.90f) else SurfaceElevatedTop.copy(alpha = 0.74f),
        animationSpec = tween(220),
        label = "modeCardBgTop_$title",
    )
    val bgBottom by animateColorAsState(
        targetValue = if (isSelected) container.copy(alpha = 0.65f) else SurfaceElevatedBottom.copy(alpha = 0.84f),
        animationSpec = tween(220),
        label = "modeCardBgBottom_$title",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accent.copy(alpha = 0.85f) else SubtleOutline.copy(alpha = 0.85f),
        animationSpec = tween(220),
        label = "modeCardBorder_$title",
    )
    val iconColor by animateColorAsState(
        targetValue = if (isSelected) accent else TextSecondary,
        animationSpec = tween(220),
        label = "modeCardIcon_$title",
    )

    Box(
        modifier = modifier
            .height(108.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(cardShape)
            .background(Brush.verticalGradient(colors = listOf(bgTop, bgBottom)))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = cardShape,
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            icon(iconColor)

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isSelected) Color.White else TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) accent.copy(alpha = 0.92f) else TextMuted,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun SelectorLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun <T> SegmentedPillRow(
    items: List<T>,
    selectedItem: T,
    labelFor: (T) -> String,
    accent: Color,
    container: Color,
    onSelect: (T) -> Unit,
) {
    val outerShape = RoundedCornerShape(16.dp)
    val itemShape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(CellWellTop.copy(alpha = 0.85f))
            .border(1.dp, SubtleOutline.copy(alpha = 0.85f), outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { item ->
            val isSelected = item == selectedItem
            val bg by animateColorAsState(
                targetValue = if (isSelected) container.copy(alpha = 0.90f) else Color.Transparent,
                animationSpec = tween(200),
                label = "segBg_${labelFor(item)}",
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) accent.copy(alpha = 0.72f) else Color.Transparent,
                animationSpec = tween(200),
                label = "segBorder_${labelFor(item)}",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else TextSecondary,
                animationSpec = tween(200),
                label = "segText_${labelFor(item)}",
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(itemShape)
                    .background(bg)
                    .border(1.dp, border, itemShape)
                    .clickable(role = Role.RadioButton) { onSelect(item) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = labelFor(item),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.1.sp,
                    ),
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun CpuChipIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.7.dp.toPx()
        val pad = size.minDimension * 0.22f
        val bodySize = size.minDimension - pad * 2f

        drawRoundRect(
            color = tint,
            topLeft = Offset(pad, pad),
            size = Size(bodySize, bodySize),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = strokePx),
        )

        val corePad = size.minDimension * 0.38f
        val coreSize = size.minDimension - corePad * 2f
        drawRoundRect(
            color = tint.copy(alpha = 0.85f),
            topLeft = Offset(corePad, corePad),
            size = Size(coreSize, coreSize),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )

        val pinLen = pad * 0.62f
        val p1 = pad + bodySize * 0.30f
        val p2 = pad + bodySize * 0.70f
        for (p in listOf(p1, p2)) {
            drawLine(tint, Offset(p, pad - pinLen), Offset(p, pad), strokePx, StrokeCap.Round)
            drawLine(tint, Offset(p, pad + bodySize), Offset(p, pad + bodySize + pinLen), strokePx, StrokeCap.Round)
            drawLine(tint, Offset(pad - pinLen, p), Offset(pad, p), strokePx, StrokeCap.Round)
            drawLine(tint, Offset(pad + bodySize, p), Offset(pad + bodySize + pinLen, p), strokePx, StrokeCap.Round)
        }
    }
}

@Composable
private fun DualPlayersIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.7.dp.toPx()
        val w = size.width
        val h = size.height

        // Left person head + shoulders
        drawCircle(
            color = tint,
            radius = w * 0.14f,
            center = Offset(w * 0.33f, h * 0.32f),
            style = Stroke(width = strokePx),
        )
        drawArc(
            color = tint,
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.08f, h * 0.56f),
            size = Size(w * 0.50f, h * 0.44f),
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )

        // Right person head + shoulders
        drawCircle(
            color = tint.copy(alpha = 0.78f),
            radius = w * 0.13f,
            center = Offset(w * 0.69f, h * 0.35f),
            style = Stroke(width = strokePx),
        )
        drawArc(
            color = tint.copy(alpha = 0.78f),
            startAngle = 200f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.46f, h * 0.58f),
            size = Size(w * 0.46f, h * 0.42f),
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
    }
}

@Preview(
    name = "1. Home — Contra CPU (Mejor de 3)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun HomeScreenVsCpuPreview() {
    ShiftXOTheme {
        HomeScreen(
            initialConfig = MatchConfig(
                mode = GameMode.VS_CPU,
                cpuDifficulty = CpuDifficulty.MEDIUM,
                series = MatchSeries.BEST_OF_3,
            ),
            onPlayClick = {},
        )
    }
}

@Preview(
    name = "2. Home — 2 Jugadores (Libre)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun HomeScreenLocalPvpPreview() {
    ShiftXOTheme {
        HomeScreen(
            initialConfig = MatchConfig(
                mode = GameMode.LOCAL_TWO_PLAYERS,
                series = MatchSeries.FREE,
            ),
            onPlayClick = {},
        )
    }
}
