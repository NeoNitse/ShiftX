package com.sv.shiftxo.presentation.state

import com.sv.shiftxo.domain.model.CpuDifficulty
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
)

fun CpuDifficulty.displayLabel(): String = when (this) {
    CpuDifficulty.EASY -> "Fácil"
    CpuDifficulty.MEDIUM -> "Medio"
    CpuDifficulty.HARD -> "Difícil"
    CpuDifficulty.MASTER -> "Maestro"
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

fun MatchSeries.displayLabel(): String = when (this) {
    MatchSeries.FREE -> "Libre"
    MatchSeries.BEST_OF_3 -> "Mejor de 3"
    MatchSeries.BEST_OF_5 -> "Mejor de 5"
}

fun MatchSeries.hudLabel(): String = when (this) {
    MatchSeries.FREE -> "Libre"
    MatchSeries.BEST_OF_3 -> "Primero a 2"
    MatchSeries.BEST_OF_5 -> "Primero a 3"
}
