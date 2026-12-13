package com.sv.shiftxo.data.local

data class UserPreferences(
    val lastMode: String = DEFAULT_MODE,
    val lastDifficulty: String = DEFAULT_DIFFICULTY,
    val lastSeries: String = DEFAULT_SERIES,
    val lastVariant: String = DEFAULT_VARIANT,
    val isBlitzEnabled: Boolean = false,
    val isSoundEnabled: Boolean = true,
    val isHapticsEnabled: Boolean = true,
    val reduceAnimations: Boolean = false,
    val hasCompletedFirstRound: Boolean = false,
    val hasSeenShiftTip: Boolean = false,
) {
    companion object {
        const val DEFAULT_MODE = "VS_CPU"
        const val DEFAULT_DIFFICULTY = "EASY"
        const val DEFAULT_SERIES = "BEST_OF_3"
        const val DEFAULT_VARIANT = "SHIFT"
    }
}
