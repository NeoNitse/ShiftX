package com.sv.shiftxo.data.local

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class DailyDateInfo(
    val todayDateKey: String,
    val yesterdayDateKey: String,
    val dayIndex: Long,
)

class DailyDateProvider {

    fun currentDateInfo(): DailyDateInfo {
        val localNow = Calendar.getInstance()
        val year = localNow.get(Calendar.YEAR)
        val month = localNow.get(Calendar.MONTH)
        val day = localNow.get(Calendar.DAY_OF_MONTH)

        val todayDateKey = formatDateKey(year = year, monthZeroBased = month, day = day)

        val yesterdayCalendar = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayDateKey = formatDateKey(
            year = yesterdayCalendar.get(Calendar.YEAR),
            monthZeroBased = yesterdayCalendar.get(Calendar.MONTH),
            day = yesterdayCalendar.get(Calendar.DAY_OF_MONTH),
        )

        val utcTimeZone = TimeZone.getTimeZone("UTC")
        val todayUtc = Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val epochUtc = Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(EPOCH_YEAR, Calendar.JANUARY, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val dayIndex = (todayUtc.timeInMillis - epochUtc.timeInMillis) / MILLIS_PER_DAY

        return DailyDateInfo(
            todayDateKey = todayDateKey,
            yesterdayDateKey = yesterdayDateKey,
            dayIndex = dayIndex,
        )
    }

    private fun formatDateKey(year: Int, monthZeroBased: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)
    }

    companion object {
        private const val EPOCH_YEAR = 2026
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}
