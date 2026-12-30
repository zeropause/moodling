package com.moodling.app.calendar

import com.moodling.app.data.MoodEntry
import java.time.LocalDate
import java.time.YearMonth

const val CALENDAR_MONTHS = 12
const val CALENDAR_MAX_DAYS = 31

enum class DayCellStatus {
    NON_EXISTENT,
    EMPTY,
    FILLED,
    FUTURE,
}

data class DayCell(
    val month: Int,
    val dayOfMonth: Int,
    val date: LocalDate?,
    val status: DayCellStatus,
    val mood: Int?,
    val hasDescription: Boolean,
    val isToday: Boolean,
)

data class CalendarYearGrid(
    val year: Int,
    val rows: List<List<DayCell>>,
) {
    fun cellAt(month: Int, dayOfMonth: Int): DayCell = rows[dayOfMonth - 1][month - 1]
}

fun buildCalendarYearGrid(
    year: Int,
    today: LocalDate,
    entries: List<MoodEntry>,
): CalendarYearGrid {
    val entriesByDate = entries.associateBy { it.date }
    val monthLengths = IntArray(CALENDAR_MONTHS) { index ->
        YearMonth.of(year, index + 1).lengthOfMonth()
    }

    val rows = List(CALENDAR_MAX_DAYS) { dayIndex ->
        val dayOfMonth = dayIndex + 1
        List(CALENDAR_MONTHS) { monthIndex ->
            val month = monthIndex + 1
            if (dayOfMonth > monthLengths[monthIndex]) {
                DayCell(
                    month = month,
                    dayOfMonth = dayOfMonth,
                    date = null,
                    status = DayCellStatus.NON_EXISTENT,
                    mood = null,
                    hasDescription = false,
                    isToday = false,
                )
            } else {
                val date = LocalDate.of(year, month, dayOfMonth)
                val isToday = date == today
                if (date.isAfter(today)) {
                    DayCell(
                        month = month,
                        dayOfMonth = dayOfMonth,
                        date = date,
                        status = DayCellStatus.FUTURE,
                        mood = null,
                        hasDescription = false,
                        isToday = false,
                    )
                } else {
                    val entry = entriesByDate[date.toString()]
                    if (entry != null) {
                        DayCell(
                            month = month,
                            dayOfMonth = dayOfMonth,
                            date = date,
                            status = DayCellStatus.FILLED,
                            mood = entry.mood,
                            hasDescription = entry.description.isNotBlank(),
                            isToday = isToday,
                        )
                    } else {
                        DayCell(
                            month = month,
                            dayOfMonth = dayOfMonth,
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

    return CalendarYearGrid(year = year, rows = rows)
}
