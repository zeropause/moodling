package com.moodling.app.calendar

import com.moodling.app.data.MoodEntry
import java.time.LocalDate
import java.time.YearMonth

const val DAYS_IN_WEEK = 7
const val MAX_WEEKS_IN_MONTH = 6
const val MONTHS_IN_YEAR = 12

enum class DayCellStatus {
    EMPTY,
    FILLED,
    FUTURE,
}

data class DayCell(
    val date: LocalDate,
    val status: DayCellStatus,
    val mood: Int?,
    val hasDescription: Boolean,
    val isToday: Boolean,
)

data class MonthBlockGrid(
    val year: Int,
    val month: Int,
    val isFutureMonth: Boolean,
    val isCurrentMonth: Boolean,
    val filledCount: Int,
    val weeks: List<List<DayCell?>>,
) {
    val yearMonth: YearMonth get() = YearMonth.of(year, month)

    fun cellForDay(dayOfMonth: Int): DayCell? =
        weeks.flatten().firstOrNull { it?.date?.dayOfMonth == dayOfMonth }
}

/**
 * Returns the column index with weeks starting on Sunday (0 = Sunday, ..., 6 = Saturday).
 */
fun sundayBasedColumn(date: LocalDate): Int = date.dayOfWeek.value % DAYS_IN_WEEK

fun buildMonthBlockGrid(
    year: Int,
    month: Int,
    today: LocalDate,
    entriesByDate: Map<String, MoodEntry>,
): MonthBlockGrid {
    val yearMonth = YearMonth.of(year, month)
    val todayYearMonth = YearMonth.from(today)
    val isFutureMonth = yearMonth.isAfter(todayYearMonth)
    val isCurrentMonth = yearMonth == todayYearMonth

    val firstDay = yearMonth.atDay(1)
    val startOffset = sundayBasedColumn(firstDay)
    val daysInMonth = yearMonth.lengthOfMonth()

    var filledCount = 0
    val weeks = List(MAX_WEEKS_IN_MONTH) { weekIndex ->
        List(DAYS_IN_WEEK) { dayOfWeekIndex ->
            val slot = weekIndex * DAYS_IN_WEEK + dayOfWeekIndex
            val dayOfMonth = slot - startOffset + 1
            if (dayOfMonth !in 1..daysInMonth) {
                null
            } else {
                val date = yearMonth.atDay(dayOfMonth)
                val isToday = date == today
                if (date.isAfter(today)) {
                    DayCell(
                        date = date,
                        status = DayCellStatus.FUTURE,
                        mood = null,
                        hasDescription = false,
                        isToday = false,
                    )
                } else {
                    val entry = entriesByDate[date.toString()]
                    if (entry != null) {
                        filledCount++
                        DayCell(
                            date = date,
                            status = DayCellStatus.FILLED,
                            mood = entry.mood,
                            hasDescription = entry.description.isNotBlank(),
                            isToday = isToday,
                        )
                    } else {
                        DayCell(
                            date = date,
                            status = DayCellStatus.EMPTY,
                            mood = null,
                            hasDescription = false,
                            isToday = isToday,
                        )
                    }
                }
            }
        }
    }

    return MonthBlockGrid(
        year = year,
        month = month,
        isFutureMonth = isFutureMonth,
        isCurrentMonth = isCurrentMonth,
        filledCount = filledCount,
        weeks = weeks,
    )
}

fun buildYearMonthBlocks(
    year: Int,
    today: LocalDate,
    entries: List<MoodEntry>,
): List<MonthBlockGrid> {
    val entriesByDate = entries.associateBy { it.date }
    return List(MONTHS_IN_YEAR) { index ->
        buildMonthBlockGrid(
            year = year,
            month = index + 1,
            today = today,
            entriesByDate = entriesByDate,
        )
    }
}
