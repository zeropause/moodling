package com.moodling.app.story

import com.moodling.app.data.MoodEntry
import java.time.LocalDate
import java.time.YearMonth

data class StoryMonthGroup(
    val yearMonth: YearMonth,
    val entries: List<MoodEntry>,
)

/**
 * Groups story entries (with a non-empty description) by month,
 * newest month first and newest date first within each month.
 */
fun groupStoriesByMonth(entries: List<MoodEntry>): List<StoryMonthGroup> {
    val nonEmpty = entries
        .filter { it.description.isNotBlank() }
        .sortedByDescending { it.date }

    return nonEmpty
        .groupBy { YearMonth.from(LocalDate.parse(it.date)) }
        .entries
        .sortedByDescending { it.key }
        .map { (yearMonth, list) -> StoryMonthGroup(yearMonth = yearMonth, entries = list) }
}
