package com.sv.shiftxo.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface ShiftStatsRepository {
    val preferencesFlow: Flow<UserPreferences>
    val statsFlow: Flow<PlayerStats>

    suspend fun saveMatchConfig(
        mode: String,
        difficulty: String,
        series: String,
        variant: String = UserPreferences.DEFAULT_VARIANT,
        isBlitzEnabled: Boolean = false,
    )
    suspend fun saveSoundEnabled(enabled: Boolean)
    suspend fun saveHapticsEnabled(enabled: Boolean)
    suspend fun saveReduceAnimations(enabled: Boolean)
    suspend fun markFirstRoundCompleted()
    suspend fun markShiftTipSeen()
    suspend fun recordCpuRoundResult(difficulty: String, outcome: CpuRoundOutcome)
    suspend fun recordCpuSeriesWin()
    suspend fun recordLocalRound()
    suspend fun recordDailyChallengeCompleted(todayDateKey: String, yesterdayDateKey: String)
    suspend fun resetStats()
}

class InMemoryShiftStatsRepository(
    initialPreferences: UserPreferences = UserPreferences(),
    initialStats: PlayerStats = PlayerStats(),
) : ShiftStatsRepository {

    private val _preferences = MutableStateFlow(initialPreferences)
    override val preferencesFlow: Flow<UserPreferences> = _preferences.asStateFlow()

    private val _stats = MutableStateFlow(initialStats)
    override val statsFlow: Flow<PlayerStats> = _stats.asStateFlow()

    override suspend fun saveMatchConfig(
        mode: String,
        difficulty: String,
        series: String,
        variant: String,
        isBlitzEnabled: Boolean,
    ) {
        _preferences.update {
            it.copy(
                lastMode = mode,
                lastDifficulty = difficulty,
                lastSeries = series,
                lastVariant = variant,
                isBlitzEnabled = isBlitzEnabled,
            )
        }
    }

    override suspend fun saveSoundEnabled(enabled: Boolean) {
        _preferences.update { it.copy(isSoundEnabled = enabled) }
    }

    override suspend fun saveHapticsEnabled(enabled: Boolean) {
        _preferences.update { it.copy(isHapticsEnabled = enabled) }
    }

    override suspend fun saveReduceAnimations(enabled: Boolean) {
        _preferences.update { it.copy(reduceAnimations = enabled) }
    }

    override suspend fun markFirstRoundCompleted() {
        _preferences.update { it.copy(hasCompletedFirstRound = true) }
    }

    override suspend fun markShiftTipSeen() {
        _preferences.update { it.copy(hasSeenShiftTip = true) }
    }

    override suspend fun recordCpuRoundResult(difficulty: String, outcome: CpuRoundOutcome) {
        _stats.update { current ->
            when (outcome) {
                CpuRoundOutcome.WIN -> {
                    val newStreak = current.currentCpuStreak + 1
                    current.copy(
                        cpuWinsEasy = if (difficulty == "EASY") current.cpuWinsEasy + 1 else current.cpuWinsEasy,
                        cpuWinsMedium = if (difficulty == "MEDIUM") current.cpuWinsMedium + 1 else current.cpuWinsMedium,
                        cpuWinsHard = if (difficulty == "HARD") current.cpuWinsHard + 1 else current.cpuWinsHard,
                        cpuWinsMaster = if (difficulty == "MASTER") current.cpuWinsMaster + 1 else current.cpuWinsMaster,
                        currentCpuStreak = newStreak,
                        bestCpuStreak = maxOf(current.bestCpuStreak, newStreak),
                    )
                }

                CpuRoundOutcome.LOSS -> current.copy(
                    cpuLosses = current.cpuLosses + 1,
                    currentCpuStreak = 0,
                )

                CpuRoundOutcome.DRAW -> current.copy(
                    cpuDraws = current.cpuDraws + 1,
                )
            }
        }
    }

    override suspend fun recordCpuSeriesWin() {
        _stats.update { it.copy(cpuSeriesWon = it.cpuSeriesWon + 1) }
    }

    override suspend fun recordLocalRound() {
        _stats.update { it.copy(localRoundsPlayed = it.localRoundsPlayed + 1) }
    }

    override suspend fun recordDailyChallengeCompleted(
        todayDateKey: String,
        yesterdayDateKey: String,
    ) {
        _stats.update { current ->
            if (current.lastCompletedDailyDate == todayDateKey) {
                return@update current
            }
            val newStreak = if (current.lastCompletedDailyDate == yesterdayDateKey) {
                current.dailyCurrentStreak + 1
            } else {
                1
            }
            current.copy(
                lastCompletedDailyDate = todayDateKey,
                dailyCurrentStreak = newStreak,
                dailyBestStreak = maxOf(current.dailyBestStreak, newStreak),
                totalDailiesCompleted = current.totalDailiesCompleted + 1,
            )
        }
    }

    override suspend fun resetStats() {
        _stats.value = PlayerStats()
    }
}
