package com.sv.shiftxo.presentation.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sv.shiftxo.R
import com.sv.shiftxo.data.local.PlayerStats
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
import com.sv.shiftxo.presentation.ui.theme.TextMuted
import com.sv.shiftxo.presentation.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsBottomSheet(
    stats: PlayerStats,
    onResetStats: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showConfirmResetDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceElevated,
        contentColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    ) {
        StatsBottomSheetContent(
            stats = stats,
            onRequestResetStats = { showConfirmResetDialog = true },
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        )
    }

    if (showConfirmResetDialog) {
        ResetStatsConfirmDialog(
            onConfirm = {
                showConfirmResetDialog = false
                onResetStats()
            },
            onDismiss = { showConfirmResetDialog = false },
        )
    }
}

@Composable
fun StatsBottomSheetContent(
    stats: PlayerStats,
    onRequestResetStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasAnyStats = stats.totalCpuRounds > 0 ||
        stats.localRoundsPlayed > 0 ||
        stats.cpuSeriesWon > 0 ||
        stats.totalDailiesCompleted > 0

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.stats_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = Color.White,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = stringResource(R.string.stats_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }

        // Row of 3 highlight summary cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SummaryMetricCard(
                label = stringResource(R.string.stats_metric_current_streak),
                value = stats.currentCpuStreak.toString(),
                accent = if (stats.currentCpuStreak > 0) PlayerXColor else TextHudBright,
                container = if (stats.currentCpuStreak > 0) PlayerXContainer else null,
                modifier = Modifier.weight(1f),
            )
            SummaryMetricCard(
                label = stringResource(R.string.stats_metric_best_streak),
                value = stats.bestCpuStreak.toString(),
                accent = PlayerOColor,
                container = if (stats.bestCpuStreak > 0) PlayerOContainer else null,
                modifier = Modifier.weight(1f),
            )
            SummaryMetricCard(
                label = stringResource(R.string.stats_metric_win_rate),
                value = if (stats.totalCpuRounds == 0) "—" else "${stats.cpuWinRatePercent}%",
                accent = if (stats.totalCpuRounds > 0 && stats.cpuWinRatePercent >= 50) {
                    PlayerXColor
                } else {
                    TextHudBright
                },
                container = null,
                modifier = Modifier.weight(1f),
            )
        }

        // CPU rounds overview bar
        CpuOverviewBar(stats = stats)

        // Wins breakdown by CPU difficulty
        DifficultyBreakdownSection(stats = stats)

        // Daily Challenge stats summary
        DailyChallengeStatsSection(stats = stats)

        HorizontalDivider(color = SubtleOutline.copy(alpha = 0.75f))

        // Footer: local rounds + discreet reset stats trigger
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (stats.localRoundsPlayed == 1) {
                    stringResource(R.string.stats_local_rounds_one)
                } else {
                    stringResource(R.string.stats_local_rounds_other, stats.localRoundsPlayed)
                },
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
            )

            TextButton(
                onClick = onRequestResetStats,
                enabled = hasAnyStats,
            ) {
                Text(
                    text = stringResource(R.string.stats_action_reset),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (hasAnyStats) PlayerOColor.copy(alpha = 0.90f) else TextMuted,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    value: String,
    accent: Color,
    container: Color?,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(18.dp)
    val bgTop = container?.copy(alpha = 0.78f) ?: SurfaceElevatedTop.copy(alpha = 0.85f)
    val bgBottom = container?.copy(alpha = 0.48f) ?: SurfaceElevatedBottom.copy(alpha = 0.92f)
    val borderTop = if (container != null) accent.copy(alpha = 0.65f) else CardTopRim

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(Brush.verticalGradient(colors = listOf(bgTop, bgBottom)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(colors = listOf(borderTop, SubtleOutline)),
                shape = cardShape,
            )
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = TextHudBright,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun CpuOverviewBar(stats: PlayerStats) {
    val barShape = RoundedCornerShape(18.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(barShape)
            .background(CellWellTop.copy(alpha = 0.88f))
            .border(1.dp, SubtleOutline.copy(alpha = 0.85f), barShape)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OverviewStatCell(
            value = stats.totalCpuWins.toString(),
            label = stringResource(R.string.stats_overview_wins),
            valueColor = PlayerXColor,
            modifier = Modifier.weight(1f),
        )
        OverviewStatCell(
            value = stats.cpuDraws.toString(),
            label = stringResource(R.string.stats_overview_draws),
            valueColor = TextHudBright,
            modifier = Modifier.weight(1f),
        )
        OverviewStatCell(
            value = stats.cpuLosses.toString(),
            label = stringResource(R.string.stats_overview_losses),
            valueColor = PlayerOColor,
            modifier = Modifier.weight(1f),
        )
        OverviewStatCell(
            value = stats.cpuSeriesWon.toString(),
            label = stringResource(R.string.stats_overview_series),
            valueColor = Color.White,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun OverviewStatCell(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = valueColor,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = TextSecondary,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DifficultyBreakdownSection(stats: PlayerStats) {
    val rows = listOf(
        Triple(stringResource(R.string.difficulty_easy), stats.cpuWinsEasy, false),
        Triple(stringResource(R.string.difficulty_medium), stats.cpuWinsMedium, false),
        Triple(stringResource(R.string.difficulty_hard), stats.cpuWinsHard, false),
        Triple(stringResource(R.string.difficulty_master), stats.cpuWinsMaster, true),
    )
    val maxWins = rows.maxOf { it.second }.coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.stats_section_by_difficulty),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = TextHudBright,
            maxLines = 1,
            softWrap = false,
        )

        rows.forEach { (label, wins, isMaster) ->
            val masterDominated = isMaster && wins > 0
            val fraction = (wins.toFloat() / maxWins.toFloat()).coerceIn(0f, 1f)
            val rowShape = RoundedCornerShape(14.dp)
            val barAccent = if (masterDominated) PlayerOColor else PlayerXColor

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(rowShape)
                    .background(
                        if (masterDominated) {
                            PlayerOContainer.copy(alpha = 0.45f)
                        } else {
                            CellWellTop.copy(alpha = 0.72f)
                        },
                    )
                    .border(
                        width = if (masterDominated) 1.15.dp else 0.9.dp,
                        color = if (masterDominated) {
                            PlayerOColor.copy(alpha = 0.65f)
                        } else {
                            SubtleOutline.copy(alpha = 0.72f)
                        },
                        shape = rowShape,
                    )
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (masterDominated) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                        )
                        if (masterDominated) {
                            Surface(
                                shape = CircleShape,
                                color = PlayerOContainer.copy(alpha = 0.95f),
                                border = BorderStroke(0.9.dp, PlayerOColor.copy(alpha = 0.75f)),
                            ) {
                                Text(
                                    text = stringResource(R.string.stats_badge_mastered),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = PlayerOColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = wins.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (wins > 0) barAccent else TextSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                // Clean proportional progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(SubtleOutline.copy(alpha = 0.55f)),
                ) {
                    if (wins > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction.coerceAtLeast(0.06f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            barAccent.copy(alpha = 0.65f),
                                            barAccent,
                                        ),
                                    ),
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyChallengeStatsSection(stats: PlayerStats) {
    val barShape = RoundedCornerShape(18.dp)
    val hasActiveDailyStreak = stats.dailyCurrentStreak > 0

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.stats_section_daily),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = TextHudBright,
            maxLines = 1,
            softWrap = false,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(barShape)
                .background(
                    if (hasActiveDailyStreak) {
                        PlayerXContainer.copy(alpha = 0.36f)
                    } else {
                        CellWellTop.copy(alpha = 0.88f)
                    },
                )
                .border(
                    width = 1.dp,
                    color = if (hasActiveDailyStreak) {
                        PlayerXColor.copy(alpha = 0.50f)
                    } else {
                        SubtleOutline.copy(alpha = 0.85f)
                    },
                    shape = barShape,
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OverviewStatCell(
                value = stats.totalDailiesCompleted.toString(),
                label = stringResource(R.string.stats_daily_solved),
                valueColor = if (stats.totalDailiesCompleted > 0) PlayerXColor else TextHudBright,
                modifier = Modifier.weight(1f),
            )
            OverviewStatCell(
                value = stats.dailyCurrentStreak.toString(),
                label = stringResource(R.string.stats_daily_streak),
                valueColor = if (stats.dailyCurrentStreak > 0) PlayerOColor else TextHudBright,
                modifier = Modifier.weight(1f),
            )
            OverviewStatCell(
                value = stats.dailyBestStreak.toString(),
                label = stringResource(R.string.stats_daily_best_streak),
                valueColor = Color.White,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ResetStatsConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated,
        titleContentColor = Color.White,
        textContentColor = TextHudBright,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = stringResource(R.string.stats_reset_dialog_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.stats_reset_dialog_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.action_reset),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = PlayerOColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    )
}

@Preview(
    name = "1. Estadísticas — Vacío",
    showBackground = true,
    backgroundColor = 0xFF161A23,
)
@Composable
private fun StatsContentEmptyPreview() {
    ShiftXOTheme {
        StatsBottomSheetContent(
            stats = PlayerStats(),
            onRequestResetStats = {},
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceElevated)
                .padding(20.dp),
        )
    }
}

@Preview(
    name = "2. Estadísticas — Maestro Dominado",
    showBackground = true,
    backgroundColor = 0xFF161A23,
)
@Composable
private fun StatsContentMasterDominatedPreview() {
    ShiftXOTheme {
        StatsBottomSheetContent(
            stats = PlayerStats(
                cpuWinsEasy = 7,
                cpuWinsMedium = 5,
                cpuWinsHard = 4,
                cpuWinsMaster = 2,
                cpuLosses = 5,
                cpuDraws = 2,
                cpuSeriesWon = 6,
                localRoundsPlayed = 11,
                currentCpuStreak = 3,
                bestCpuStreak = 6,
                lastCompletedDailyDate = "2026-04-12",
                dailyCurrentStreak = 4,
                dailyBestStreak = 9,
                totalDailiesCompleted = 14,
            ),
            onRequestResetStats = {},
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceElevated)
                .padding(20.dp),
        )
    }
}
