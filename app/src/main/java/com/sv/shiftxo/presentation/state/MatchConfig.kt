package com.sv.shiftxo.presentation.state

import androidx.annotation.StringRes
import com.sv.shiftxo.R
import com.sv.shiftxo.domain.model.CpuDifficulty
import com.sv.shiftxo.domain.model.GameVariant
import com.sv.shiftxo.domain.model.GameMode as DomainGameMode

enum class GameMode {
    VS_CPU,
    LOCAL_TWO_PLAYERS;

    fun toDomainMode(): DomainGameMode = when (this) {
        VS_CPU -> DomainGameMode.VS_CPU
        LOCAL_TWO_PLAYERS -> DomainGameMode.LOCAL_PVP
    }
}

enum class MatchSeries(val targetWins: Int?) {
    FREE(null),
    BEST_OF_3(2),
    BEST_OF_5(3),
}

data class MatchConfig(
    val mode: GameMode = GameMode.VS_CPU,
    val cpuDifficulty: CpuDifficulty = CpuDifficulty.EASY,
    val series: MatchSeries = MatchSeries.BEST_OF_3,
    val variant: GameVariant = GameVariant.SHIFT,
    val isBlitzEnabled: Boolean = false,
)

@StringRes
fun GameVariant.labelRes(): Int = when (this) {
    GameVariant.SHIFT -> R.string.variant_shift_title
    GameVariant.CLASSIC -> R.string.variant_classic_title
}

@StringRes
fun GameVariant.subtitleRes(): Int = when (this) {
    GameVariant.SHIFT -> R.string.variant_shift_subtitle
    GameVariant.CLASSIC -> R.string.variant_classic_subtitle
}

@StringRes
fun CpuDifficulty.labelRes(): Int = when (this) {
    CpuDifficulty.EASY -> R.string.difficulty_easy
    CpuDifficulty.MEDIUM -> R.string.difficulty_medium
    CpuDifficulty.HARD -> R.string.difficulty_hard
    CpuDifficulty.MASTER -> R.string.difficulty_master
}

fun CpuDifficulty.nextHarder(): CpuDifficulty? = when (this) {
    CpuDifficulty.EASY -> CpuDifficulty.MEDIUM
    CpuDifficulty.MEDIUM -> CpuDifficulty.HARD
    CpuDifficulty.HARD -> CpuDifficulty.MASTER
    CpuDifficulty.MASTER -> null
}

fun CpuDifficulty.nextEasier(): CpuDifficulty? = when (this) {
    CpuDifficulty.EASY -> null
    CpuDifficulty.MEDIUM -> CpuDifficulty.EASY
    CpuDifficulty.HARD -> CpuDifficulty.MEDIUM
    CpuDifficulty.MASTER -> CpuDifficulty.HARD
}

@StringRes
fun MatchSeries.labelRes(): Int = when (this) {
    MatchSeries.FREE -> R.string.series_free
    MatchSeries.BEST_OF_3 -> R.string.series_best_of_3
    MatchSeries.BEST_OF_5 -> R.string.series_best_of_5
}

@StringRes
fun MatchSeries.hudLabelRes(): Int = when (this) {
    MatchSeries.FREE -> R.string.series_hud_free
    MatchSeries.BEST_OF_3 -> R.string.series_hud_first_to_2
    MatchSeries.BEST_OF_5 -> R.string.series_hud_first_to_3
}
