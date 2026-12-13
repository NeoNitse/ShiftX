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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.R
import com.sv.shiftxo.data.local.PlayerStats
import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.Player
import com.sv.shiftxo.presentation.state.GameMode
import com.sv.shiftxo.presentation.state.MatchConfig
import com.sv.shiftxo.presentation.state.MatchSeries
import com.sv.shiftxo.presentation.state.labelRes
import com.sv.shiftxo.presentation.state.subtitleRes
import com.sv.shiftxo.presentation.ui.components.PieceView
import com.sv.shiftxo.presentation.ui.components.ShiftActionButton
import com.sv.shiftxo.presentation.ui.components.ShiftPlayIcon
import com.sv.shiftxo.presentation.ui.components.StatsBottomSheet
import com.sv.shiftxo.presentation.ui.shaders.AmbientMeshBackground
import com.sv.shiftxo.presentation.ui.theme.CardTopRim
import com.sv.shiftxo.presentation.ui.theme.CellWellTop
import com.sv.shiftxo.presentation.ui.theme.PlayerOColor
import com.sv.shiftxo.presentation.ui.theme.PlayerOContainer
import com.sv.shiftxo.presentation.ui.theme.PlayerXColor
import com.sv.shiftxo.presentation.ui.theme.PlayerXContainer
import com.sv.shiftxo.presentation.ui.theme.ShiftXOTheme
import com.sv.shiftxo.presentation.ui.theme.SubtleOutline
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevated
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedBottom
import com.sv.shiftxo.presentation.ui.theme.SurfaceElevatedTop
import com.sv.shiftxo.presentation.ui.theme.TextHudBright
import com.sv.shiftxo.presentation.ui.theme.TextPrimary
import com.sv.shiftxo.presentation.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    initialConfig: MatchConfig,
    onPlayClick: (MatchConfig) -> Unit,
    modifier: Modifier = Modifier,
    playerStats: PlayerStats = PlayerStats(),
    todayDateKey: String = "",
    todayPuzzleNumber: Int = 1,
    reduceAnimations: Boolean = false,
    onDailyChallengeClick: () -> Unit = {},
    onOnlineClick: () -> Unit = {},
    onResetStats: () -> Unit = {},
) {
    var selectedMode by remember(initialConfig) { mutableStateOf(initialConfig.mode) }
    var selectedDifficulty by remember(initialConfig) { mutableStateOf(initialConfig.cpuDifficulty) }
    var selectedSeries by remember(initialConfig) { mutableStateOf(initialConfig.series) }
    var selectedVariant by remember(initialConfig) { mutableStateOf(initialConfig.variant) }
    var isBlitzEnabled by remember(initialConfig) { mutableStateOf(initialConfig.isBlitzEnabled) }
    var showHowToPlayDialog by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }

    val isDailyCompletedToday = todayDateKey.isNotEmpty() &&
        playerStats.lastCompletedDailyDate == todayDateKey
    val activeAccent = if (selectedMode == GameMode.VS_CPU) PlayerXColor else PlayerOColor
    val animatedCtaAccent by animateColorAsState(
        targetValue = activeAccent,
        animationSpec = tween(durationMillis = 280),
        label = "homePlayButtonAccent",
    )

    Box(modifier = modifier.fillMaxSize()) {
        AmbientMeshBackground(
            accentColor = activeAccent,
            reduceAnimations = reduceAnimations,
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
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Discreet top-right Stats & "Cómo jugar" controls
                Row(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HomeStatsButton(onClick = { showStatsSheet = true })
                    HomeHelpPill(onClick = { showHowToPlayDialog = true })
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    HomeBrandHero(currentCpuStreak = playerStats.currentCpuStreak)

                    Spacer(modifier = Modifier.height(22.dp))

                    DailyChallengeCard(
                        puzzleNumber = todayPuzzleNumber,
                        dailyCurrentStreak = playerStats.dailyCurrentStreak,
                        isCompletedToday = isDailyCompletedToday,
                        onClick = onDailyChallengeClick,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OnlineRoomsCard(
                        onClick = onOnlineClick,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Primary Mode Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ModeCard(
                            title = stringResource(R.string.home_mode_vs_cpu_title),
                            subtitle = stringResource(R.string.home_mode_vs_cpu_subtitle),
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
                            title = stringResource(R.string.home_mode_local_title),
                            subtitle = stringResource(R.string.home_mode_local_subtitle),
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

                    Spacer(modifier = Modifier.height(14.dp))

                    // Rules (Shift vs Classic) + Compact Blitz 5s Toggle
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            SelectorLabel(text = stringResource(R.string.home_label_rules))
                            BlitzToggleCapsule(
                                isEnabled = isBlitzEnabled,
                                onToggle = { isBlitzEnabled = !isBlitzEnabled },
                            )
                        }
                        VariantSelectorRow(
                            selectedVariant = selectedVariant,
                            accent = activeAccent,
                            container = if (selectedMode == GameMode.VS_CPU) PlayerXContainer else PlayerOContainer,
                            onSelect = { selectedVariant = it },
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
                                .padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SelectorLabel(text = stringResource(R.string.home_label_difficulty))
                            SegmentedPillRow(
                                items = CpuDifficulty.entries,
                                selectedItem = selectedDifficulty,
                                labelFor = { stringResource(it.labelRes()) },
                                accent = PlayerXColor,
                                container = PlayerXContainer,
                                onSelect = { selectedDifficulty = it },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Match Series Format Selector
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelectorLabel(text = stringResource(R.string.home_label_format))
                        SegmentedPillRow(
                            items = MatchSeries.entries,
                            selectedItem = selectedSeries,
                            labelFor = { stringResource(it.labelRes()) },
                            accent = activeAccent,
                            container = if (selectedMode == GameMode.VS_CPU) PlayerXContainer else PlayerOContainer,
                            onSelect = { selectedSeries = it },
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Centered floating glass capsule CTA in natural thumb zone
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ShiftActionButton(
                        text = stringResource(R.string.action_play),
                        accentColor = animatedCtaAccent,
                        compact = false,
                        onClick = {
                            onPlayClick(
                                MatchConfig(
                                    mode = selectedMode,
                                    cpuDifficulty = selectedDifficulty,
                                    series = selectedSeries,
                                    variant = selectedVariant,
                                    isBlitzEnabled = isBlitzEnabled,
                                ),
                            )
                        },
                        icon = { tint ->
                            ShiftPlayIcon(
                                tint = tint,
                                modifier = Modifier.size(19.dp),
                            )
                        },
                    )
                }
            }
        }

        if (showHowToPlayDialog) {
            HomeHowToPlayDialog(onDismiss = { showHowToPlayDialog = false })
        }

        if (showStatsSheet) {
            StatsBottomSheet(
                stats = playerStats,
                onResetStats = onResetStats,
                onDismiss = { showStatsSheet = false },
            )
        }
    }
}

@Composable
private fun HomeStatsButton(onClick: () -> Unit) {
    val statsContentDesc = stringResource(R.string.a11y_open_stats)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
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
                shape = CircleShape,
            )
            .semantics { contentDescription = statsContentDesc }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        StatsBarChartIcon(
            tint = TextHudBright,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun StatsBarChartIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barWidth = size.width * 0.20f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val bottom = size.height * 0.88f

        val bars = listOf(
            Pair(size.width * 0.14f, size.height * 0.44f),
            Pair(size.width * 0.40f, size.height * 0.74f),
            Pair(size.width * 0.66f, size.height * 0.58f),
        )
        bars.forEach { (left, barHeight) ->
            drawRoundRect(
                color = tint,
                topLeft = Offset(left, bottom - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
        }
    }
}

@Composable
private fun HomeHelpPill(onClick: () -> Unit) {
    val pillShape = CircleShape
    val howToPlayLabel = stringResource(R.string.home_how_to_play_button)
    Row(
        modifier = Modifier
            .clip(pillShape)
            .background(
                Brush.verticalGradient(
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
                shape = pillShape,
            )
            .semantics { contentDescription = howToPlayLabel }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .border(1.2.dp, TextHudBright, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "?",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = TextHudBright,
                maxLines = 1,
                softWrap = false,
            )
        }
        Text(
            text = howToPlayLabel,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = TextHudBright,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun HomeHowToPlayDialog(onDismiss: () -> Unit) {
    val step1Bold = stringResource(R.string.howto_step1_bold)
    val step1Body = stringResource(R.string.howto_step1_body)
    val step2Bold = stringResource(R.string.howto_step2_bold)
    val step2Prefix = stringResource(R.string.howto_step2_body_prefix)
    val step2Highlight = stringResource(R.string.howto_step2_body_highlight)
    val step2Suffix = stringResource(R.string.howto_step2_body_suffix)
    val step3Bold = stringResource(R.string.howto_step3_bold)
    val step3Body = stringResource(R.string.howto_step3_body)
    val step4Bold = stringResource(R.string.howto_step4_bold)
    val step4Body = stringResource(R.string.howto_step4_body)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        titleContentColor = Color.White,
        textContentColor = TextHudBright,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.howto_dialog_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HowToPlayBullet(
                    badge = {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(PlayerXColor),
                                )
                            }
                        }
                    },
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(step1Bold)
                        }
                        append(step1Body)
                    },
                )

                HowToPlayBullet(
                    badge = {
                        Text(
                            text = "⇄",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PlayerOColor,
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(step2Bold)
                        }
                        append(step2Prefix)
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(step2Highlight)
                        }
                        append(step2Suffix)
                    },
                )

                HowToPlayBullet(
                    badge = {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(PlayerXColor),
                        )
                    },
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(step3Bold)
                        }
                        append(step3Body)
                    },
                )

                HowToPlayBullet(
                    badge = {
                        DailySparkIcon(
                            tint = PlayerOColor,
                            completed = false,
                            modifier = Modifier.size(14.dp),
                        )
                    },
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                            append(step4Bold)
                        }
                        append(step4Body)
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_got_it),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = PlayerXColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    )
}

@Composable
private fun HowToPlayBullet(
    badge: @Composable () -> Unit,
    text: androidx.compose.ui.text.AnnotatedString,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 26.dp, height = 22.dp)
                .padding(top = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            badge()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextHudBright,
        )
    }
}

@Composable
private fun HomeBrandHero(
    currentCpuStreak: Int,
) {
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
                color = TextHudBright,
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
            text = stringResource(R.string.home_tagline),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp,
            ),
            color = TextHudBright,
            maxLines = 1,
            softWrap = false,
        )

        if (currentCpuStreak >= 2) {
            Row(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(CircleShape)
                    .background(PlayerXContainer.copy(alpha = 0.72f))
                    .border(
                        width = 1.dp,
                        color = PlayerXColor.copy(alpha = 0.55f),
                        shape = CircleShape,
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(PlayerXColor),
                )
                Text(
                    text = stringResource(R.string.home_cpu_streak_pill, currentCpuStreak),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = PlayerXColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun OnlineRoomsCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(20.dp)
    val accent = PlayerOColor
    val container = PlayerOContainer
    val cardContentDesc = stringResource(R.string.a11y_online_card_open)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        container.copy(alpha = 0.58f),
                        SurfaceElevatedBottom.copy(alpha = 0.88f),
                    ),
                ),
            )
            .border(
                width = 1.15.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.72f),
                        SubtleOutline.copy(alpha = 0.85f),
                    ),
                ),
                shape = cardShape,
            )
            .semantics { contentDescription = cardContentDesc }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(container.copy(alpha = 0.92f))
                .border(1.dp, accent.copy(alpha = 0.68f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            OnlineNodesIcon(
                tint = accent,
                modifier = Modifier.size(19.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.home_online_card_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = stringResource(R.string.home_online_card_subtitle),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = TextHudBright,
                maxLines = 1,
                softWrap = false,
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(container.copy(alpha = 0.95f))
                .border(1.dp, accent.copy(alpha = 0.78f), CircleShape)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            ShiftPlayIcon(
                tint = accent,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = stringResource(R.string.home_online_card_badge),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun OnlineNodesIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.8.dp.toPx()
        val w = size.width
        val h = size.height
        val r = w * 0.38f
        val center = Offset(w * 0.50f, h * 0.50f)

        drawCircle(
            color = tint,
            radius = r,
            center = center,
            style = Stroke(width = strokePx),
        )
        drawLine(
            color = tint.copy(alpha = 0.85f),
            start = Offset(center.x - r, center.y),
            end = Offset(center.x + r, center.y),
            strokeWidth = strokePx * 0.85f,
            cap = StrokeCap.Round,
        )
        drawArc(
            color = tint.copy(alpha = 0.85f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(center.x - r * 0.48f, center.y - r),
            size = Size(r * 0.96f, r * 2f),
            style = Stroke(width = strokePx * 0.85f),
        )
    }
}

@Composable
private fun DailyChallengeCard(
    puzzleNumber: Int,
    dailyCurrentStreak: Int,
    isCompletedToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(20.dp)
    val accent = if (isCompletedToday) PlayerOColor else PlayerXColor
    val container = if (isCompletedToday) PlayerOContainer else PlayerXContainer

    val subtitle = if (dailyCurrentStreak > 0) {
        stringResource(R.string.daily_card_subtitle_with_streak, dailyCurrentStreak)
    } else {
        stringResource(R.string.daily_card_subtitle)
    }
    val cardContentDesc = if (isCompletedToday) {
        stringResource(R.string.a11y_daily_card_completed, puzzleNumber)
    } else {
        stringResource(R.string.a11y_daily_card_play, puzzleNumber)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        container.copy(alpha = if (isCompletedToday) 0.56f else 0.62f),
                        SurfaceElevatedBottom.copy(alpha = 0.88f),
                    ),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.72f),
                        SubtleOutline.copy(alpha = 0.85f),
                    ),
                ),
                shape = cardShape,
            )
            .semantics {
                contentDescription = cardContentDesc
            }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(container.copy(alpha = 0.92f))
                .border(1.dp, accent.copy(alpha = 0.68f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            DailySparkIcon(
                tint = accent,
                completed = isCompletedToday,
                modifier = Modifier.size(19.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.daily_title_numbered, puzzleNumber),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
                color = TextHudBright,
                maxLines = 1,
                softWrap = false,
            )
        }

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(container.copy(alpha = 0.95f))
                .border(1.dp, accent.copy(alpha = 0.78f), CircleShape)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (!isCompletedToday) {
                ShiftPlayIcon(
                    tint = accent,
                    modifier = Modifier.size(11.dp),
                )
            }
            Text(
                text = stringResource(
                    if (isCompletedToday) R.string.daily_badge_done else R.string.action_play,
                ),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isCompletedToday) accent else Color.White,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DailySparkIcon(
    tint: Color,
    completed: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 1.9.dp.toPx()

        if (completed) {
            val checkPath = Path().apply {
                moveTo(w * 0.18f, h * 0.54f)
                lineTo(w * 0.41f, h * 0.76f)
                lineTo(w * 0.84f, h * 0.26f)
            }
            drawPath(
                path = checkPath,
                color = tint,
                style = Stroke(
                    width = strokePx * 1.15f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        } else {
            val boltPath = Path().apply {
                moveTo(w * 0.56f, h * 0.08f)
                lineTo(w * 0.22f, h * 0.55f)
                lineTo(w * 0.50f, h * 0.55f)
                lineTo(w * 0.42f, h * 0.92f)
                lineTo(w * 0.78f, h * 0.44f)
                lineTo(w * 0.50f, h * 0.44f)
                close()
            }
            drawPath(
                path = boltPath,
                color = tint,
            )
        }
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
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                    ),
                    color = if (isSelected) accent.copy(alpha = 0.96f) else TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun VariantSelectorRow(
    selectedVariant: GameVariant,
    accent: Color,
    container: Color,
    onSelect: (GameVariant) -> Unit,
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
        GameVariant.entries.forEach { variant ->
            val isSelected = variant == selectedVariant
            val title = stringResource(variant.labelRes())
            val subtitle = stringResource(variant.subtitleRes())
            val bg by animateColorAsState(
                targetValue = if (isSelected) container.copy(alpha = 0.90f) else Color.Transparent,
                animationSpec = tween(200),
                label = "variantBg_${variant.name}",
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) accent.copy(alpha = 0.72f) else Color.Transparent,
                animationSpec = tween(200),
                label = "variantBorder_${variant.name}",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(itemShape)
                    .background(bg)
                    .border(1.dp, border, itemShape)
                    .clickable(role = Role.RadioButton) { onSelect(variant) }
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (isSelected) Color.White else TextPrimary.copy(alpha = 0.85f),
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                    ),
                    color = if (isSelected) accent.copy(alpha = 0.96f) else TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun BlitzToggleCapsule(
    isEnabled: Boolean,
    onToggle: () -> Unit,
) {
    val blitzAccent = Color(0xFFFF7A45)
    val blitzContainer = Color(0xFF3A1E15)
    val pillShape = CircleShape
    val contentDesc = stringResource(R.string.a11y_blitz_toggle)

    val bgColor by animateColorAsState(
        targetValue = if (isEnabled) blitzContainer.copy(alpha = 0.92f) else CellWellTop.copy(alpha = 0.82f),
        animationSpec = tween(200),
        label = "blitzToggleBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isEnabled) blitzAccent.copy(alpha = 0.85f) else SubtleOutline.copy(alpha = 0.85f),
        animationSpec = tween(200),
        label = "blitzToggleBorder",
    )
    val iconColor by animateColorAsState(
        targetValue = if (isEnabled) blitzAccent else TextSecondary,
        animationSpec = tween(200),
        label = "blitzToggleIcon",
    )

    Row(
        modifier = Modifier
            .clip(pillShape)
            .background(bgColor)
            .border(1.dp, borderColor, pillShape)
            .semantics { contentDescription = contentDesc }
            .clickable(role = Role.Switch, onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        DailySparkIcon(
            tint = iconColor,
            completed = false,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = stringResource(R.string.home_blitz_title),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = if (isEnabled) Color.White else TextHudBright,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = stringResource(R.string.home_blitz_subtitle),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (isEnabled) blitzAccent else TextSecondary,
            maxLines = 1,
            softWrap = false,
        )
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
    labelFor: @Composable (T) -> String,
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
            val itemLabel = labelFor(item)
            val bg by animateColorAsState(
                targetValue = if (isSelected) container.copy(alpha = 0.90f) else Color.Transparent,
                animationSpec = tween(200),
                label = "segBg_$itemLabel",
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) accent.copy(alpha = 0.72f) else Color.Transparent,
                animationSpec = tween(200),
                label = "segBorder_$itemLabel",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else TextSecondary,
                animationSpec = tween(200),
                label = "segText_$itemLabel",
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
                    text = itemLabel,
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
    name = "1. Home — Contra CPU (Reto Diario pendiente)",
    showBackground = true,
    backgroundColor = 0xFF0C0E13,
)
@Composable
private fun HomeScreenVsCpuPreview() {
    ShiftXOTheme {
        HomeScreen(
            initialConfig = MatchConfig(
                mode = GameMode.VS_CPU,
                cpuDifficulty = CpuDifficulty.EASY,
                series = MatchSeries.BEST_OF_3,
            ),
            playerStats = PlayerStats(
                cpuWinsEasy = 4,
                cpuWinsMedium = 2,
                currentCpuStreak = 3,
                bestCpuStreak = 5,
                dailyCurrentStreak = 3,
                dailyBestStreak = 7,
                totalDailiesCompleted = 10,
            ),
            todayDateKey = "2026-04-12",
            todayPuzzleNumber = 102,
            onPlayClick = {},
        )
    }
}

@Preview(
    name = "2. Home — Clásico + Blitz + 2 Jugadores",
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
                variant = GameVariant.CLASSIC,
                isBlitzEnabled = true,
            ),
            playerStats = PlayerStats(
                lastCompletedDailyDate = "2026-04-12",
                dailyCurrentStreak = 4,
                dailyBestStreak = 4,
                totalDailiesCompleted = 4,
            ),
            todayDateKey = "2026-04-12",
            todayPuzzleNumber = 102,
            onPlayClick = {},
        )
    }
}
