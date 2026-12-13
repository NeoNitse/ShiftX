package com.sv.shiftxo.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.shiftXoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shiftxo_prefs",
)

class ShiftDataStoreRepository(context: Context) : ShiftStatsRepository {

    private val dataStore: DataStore<Preferences> = context.applicationContext.shiftXoDataStore

    private val safeData: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) {
            emit(emptyPreferences())
        } else {
            throw exception
        }
    }

    override val preferencesFlow: Flow<UserPreferences> = safeData.map { prefs ->
        UserPreferences(
            lastMode = prefs[Keys.LAST_MODE] ?: UserPreferences.DEFAULT_MODE,
            lastDifficulty = prefs[Keys.LAST_DIFFICULTY] ?: UserPreferences.DEFAULT_DIFFICULTY,
            lastSeries = prefs[Keys.LAST_SERIES] ?: UserPreferences.DEFAULT_SERIES,
            lastVariant = prefs[Keys.LAST_VARIANT] ?: UserPreferences.DEFAULT_VARIANT,
            isBlitzEnabled = prefs[Keys.IS_BLITZ_ENABLED] ?: false,
            isSoundEnabled = prefs[Keys.IS_SOUND_ENABLED] ?: true,
            isHapticsEnabled = prefs[Keys.IS_HAPTICS_ENABLED] ?: true,
            reduceAnimations = prefs[Keys.REDUCE_ANIMATIONS] ?: false,
            hasCompletedFirstRound = prefs[Keys.HAS_COMPLETED_FIRST_ROUND] ?: false,
            hasSeenShiftTip = prefs[Keys.HAS_SEEN_SHIFT_TIP] ?: false,
        )
    }

    override val statsFlow: Flow<PlayerStats> = safeData.map { prefs ->
        PlayerStats(
            cpuWinsEasy = prefs[Keys.CPU_WINS_EASY] ?: 0,
            cpuWinsMedium = prefs[Keys.CPU_WINS_MEDIUM] ?: 0,
            cpuWinsHard = prefs[Keys.CPU_WINS_HARD] ?: 0,
            cpuWinsMaster = prefs[Keys.CPU_WINS_MASTER] ?: 0,
            cpuLosses = prefs[Keys.CPU_LOSSES] ?: 0,
            cpuDraws = prefs[Keys.CPU_DRAWS] ?: 0,
            cpuSeriesWon = prefs[Keys.CPU_SERIES_WON] ?: 0,
            localRoundsPlayed = prefs[Keys.LOCAL_ROUNDS_PLAYED] ?: 0,
            currentCpuStreak = prefs[Keys.CURRENT_CPU_STREAK] ?: 0,
            bestCpuStreak = prefs[Keys.BEST_CPU_STREAK] ?: 0,
            lastCompletedDailyDate = prefs[Keys.LAST_COMPLETED_DAILY_DATE],
            dailyCurrentStreak = prefs[Keys.DAILY_CURRENT_STREAK] ?: 0,
            dailyBestStreak = prefs[Keys.DAILY_BEST_STREAK] ?: 0,
            totalDailiesCompleted = prefs[Keys.TOTAL_DAILIES_COMPLETED] ?: 0,
        )
    }

    override suspend fun saveMatchConfig(
        mode: String,
        difficulty: String,
        series: String,
        variant: String,
        isBlitzEnabled: Boolean,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_MODE] = mode
            prefs[Keys.LAST_DIFFICULTY] = difficulty
            prefs[Keys.LAST_SERIES] = series
            prefs[Keys.LAST_VARIANT] = variant
            prefs[Keys.IS_BLITZ_ENABLED] = isBlitzEnabled
        }
    }

    override suspend fun saveSoundEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_SOUND_ENABLED] = enabled
        }
    }

    override suspend fun saveHapticsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_HAPTICS_ENABLED] = enabled
        }
    }

    override suspend fun saveReduceAnimations(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.REDUCE_ANIMATIONS] = enabled
        }
    }

    override suspend fun markFirstRoundCompleted() {
        dataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_FIRST_ROUND] = true
        }
    }

    override suspend fun markShiftTipSeen() {
        dataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_SHIFT_TIP] = true
        }
    }

    override suspend fun recordCpuRoundResult(difficulty: String, outcome: CpuRoundOutcome) {
        dataStore.edit { prefs ->
            when (outcome) {
                CpuRoundOutcome.WIN -> {
                    when (difficulty) {
                        "EASY" -> prefs[Keys.CPU_WINS_EASY] = (prefs[Keys.CPU_WINS_EASY] ?: 0) + 1
                        "MEDIUM" -> prefs[Keys.CPU_WINS_MEDIUM] = (prefs[Keys.CPU_WINS_MEDIUM] ?: 0) + 1
                        "HARD" -> prefs[Keys.CPU_WINS_HARD] = (prefs[Keys.CPU_WINS_HARD] ?: 0) + 1
                        "MASTER" -> prefs[Keys.CPU_WINS_MASTER] = (prefs[Keys.CPU_WINS_MASTER] ?: 0) + 1
                    }
                    val newStreak = (prefs[Keys.CURRENT_CPU_STREAK] ?: 0) + 1
                    prefs[Keys.CURRENT_CPU_STREAK] = newStreak
                    val currentBest = prefs[Keys.BEST_CPU_STREAK] ?: 0
                    prefs[Keys.BEST_CPU_STREAK] = maxOf(currentBest, newStreak)
                }

                CpuRoundOutcome.LOSS -> {
                    prefs[Keys.CPU_LOSSES] = (prefs[Keys.CPU_LOSSES] ?: 0) + 1
                    prefs[Keys.CURRENT_CPU_STREAK] = 0
                }

                CpuRoundOutcome.DRAW -> {
                    prefs[Keys.CPU_DRAWS] = (prefs[Keys.CPU_DRAWS] ?: 0) + 1
                }
            }
        }
    }

    override suspend fun recordCpuSeriesWin() {
        dataStore.edit { prefs ->
            prefs[Keys.CPU_SERIES_WON] = (prefs[Keys.CPU_SERIES_WON] ?: 0) + 1
        }
    }

    override suspend fun recordLocalRound() {
        dataStore.edit { prefs ->
            prefs[Keys.LOCAL_ROUNDS_PLAYED] = (prefs[Keys.LOCAL_ROUNDS_PLAYED] ?: 0) + 1
        }
    }

    override suspend fun recordDailyChallengeCompleted(
        todayDateKey: String,
        yesterdayDateKey: String,
    ) {
        dataStore.edit { prefs ->
            val lastCompleted = prefs[Keys.LAST_COMPLETED_DAILY_DATE]
            if (lastCompleted == todayDateKey) {
                return@edit
            }
            val newStreak = if (lastCompleted == yesterdayDateKey) {
                (prefs[Keys.DAILY_CURRENT_STREAK] ?: 0) + 1
            } else {
                1
            }
            val currentBest = prefs[Keys.DAILY_BEST_STREAK] ?: 0
            prefs[Keys.LAST_COMPLETED_DAILY_DATE] = todayDateKey
            prefs[Keys.DAILY_CURRENT_STREAK] = newStreak
            prefs[Keys.DAILY_BEST_STREAK] = maxOf(currentBest, newStreak)
            prefs[Keys.TOTAL_DAILIES_COMPLETED] = (prefs[Keys.TOTAL_DAILIES_COMPLETED] ?: 0) + 1
        }
    }

    override suspend fun resetStats() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.CPU_WINS_EASY)
            prefs.remove(Keys.CPU_WINS_MEDIUM)
            prefs.remove(Keys.CPU_WINS_HARD)
            prefs.remove(Keys.CPU_WINS_MASTER)
            prefs.remove(Keys.CPU_LOSSES)
            prefs.remove(Keys.CPU_DRAWS)
            prefs.remove(Keys.CPU_SERIES_WON)
            prefs.remove(Keys.LOCAL_ROUNDS_PLAYED)
            prefs.remove(Keys.CURRENT_CPU_STREAK)
            prefs.remove(Keys.BEST_CPU_STREAK)
            prefs.remove(Keys.LAST_COMPLETED_DAILY_DATE)
            prefs.remove(Keys.DAILY_CURRENT_STREAK)
            prefs.remove(Keys.DAILY_BEST_STREAK)
            prefs.remove(Keys.TOTAL_DAILIES_COMPLETED)
        }
    }

    private object Keys {
        val LAST_MODE = stringPreferencesKey("last_mode")
        val LAST_DIFFICULTY = stringPreferencesKey("last_difficulty")
        val LAST_SERIES = stringPreferencesKey("last_series")
        val LAST_VARIANT = stringPreferencesKey("last_variant")
        val IS_BLITZ_ENABLED = booleanPreferencesKey("is_blitz_enabled")
        val IS_SOUND_ENABLED = booleanPreferencesKey("is_sound_enabled")
        val IS_HAPTICS_ENABLED = booleanPreferencesKey("is_haptics_enabled")
        val REDUCE_ANIMATIONS = booleanPreferencesKey("reduce_animations")
        val HAS_COMPLETED_FIRST_ROUND = booleanPreferencesKey("has_completed_first_round")
        val HAS_SEEN_SHIFT_TIP = booleanPreferencesKey("has_seen_shift_tip")

        val CPU_WINS_EASY = intPreferencesKey("cpu_wins_easy")
        val CPU_WINS_MEDIUM = intPreferencesKey("cpu_wins_medium")
        val CPU_WINS_HARD = intPreferencesKey("cpu_wins_hard")
        val CPU_WINS_MASTER = intPreferencesKey("cpu_wins_master")
        val CPU_LOSSES = intPreferencesKey("cpu_losses")
        val CPU_DRAWS = intPreferencesKey("cpu_draws")
        val CPU_SERIES_WON = intPreferencesKey("cpu_series_won")
        val LOCAL_ROUNDS_PLAYED = intPreferencesKey("local_rounds_played")
        val CURRENT_CPU_STREAK = intPreferencesKey("current_cpu_streak")
        val BEST_CPU_STREAK = intPreferencesKey("best_cpu_streak")
        val LAST_COMPLETED_DAILY_DATE = stringPreferencesKey("last_completed_daily_date")
        val DAILY_CURRENT_STREAK = intPreferencesKey("daily_current_streak")
        val DAILY_BEST_STREAK = intPreferencesKey("daily_best_streak")
        val TOTAL_DAILIES_COMPLETED = intPreferencesKey("total_dailies_completed")
    }
}
