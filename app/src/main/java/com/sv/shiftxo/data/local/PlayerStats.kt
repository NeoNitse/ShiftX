package com.sv.shiftxo.data.local

import kotlin.math.roundToInt

enum class CpuRoundOutcome {
    WIN,
    LOSS,
    DRAW,
}

data class PlayerStats(
    val cpuWinsEasy: Int = 0,
    val cpuWinsMedium: Int = 0,
    val cpuWinsHard: Int = 0,
    val cpuWinsMaster: Int = 0,
    val cpuLosses: Int = 0,
    val cpuDraws: Int = 0,
    val cpuSeriesWon: Int = 0,
    val localRoundsPlayed: Int = 0,
    val currentCpuStreak: Int = 0,
    val bestCpuStreak: Int = 0,
    val lastCompletedDailyDate: String? = null,
    val dailyCurrentStreak: Int = 0,
    val dailyBestStreak: Int = 0,
    val totalDailiesCompleted: Int = 0,
) {
    val totalCpuWins: Int
        get() = cpuWinsEasy + cpuWinsMedium + cpuWinsHard + cpuWinsMaster

    val totalCpuRounds: Int
        get() = totalCpuWins + cpuLosses + cpuDraws

    val cpuWinRatePercent: Int
        get() = if (totalCpuRounds == 0) {
            0
        } else {
            ((totalCpuWins.toDouble() / totalCpuRounds.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        }
}
