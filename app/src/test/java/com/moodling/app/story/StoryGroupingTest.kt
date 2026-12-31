package com.moodling.app.story

import com.moodling.app.data.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class StoryGroupingTest {

    @Test
    fun stories_are_grouped_by_month_newest_first_without_empty_ones() {
        val entries = listOf(
            MoodEntry("2025-04-02", 4, "Early April", 1L),
            MoodEntry("2025-06-05", 5, "", 2L),
            MoodEntry("2025-06-15", 6, "Mid June", 3L),
            MoodEntry("2025-06-01", 3, "Early June", 4L),
            MoodEntry("2024-12-31", 2, "End of last year", 5L),
            MoodEntry("2025-06-10", 4, "   ", 6L),
        )

        val groups = groupStoriesByMonth(entries)
        assertEquals(
            listOf(YearMonth.of(2025, 6), YearMonth.of(2025, 4), YearMonth.of(2024, 12)),
            groups.map { it.yearMonth },
        )
        assertEquals(listOf("2025-06-15", "2025-06-01"), groups[0].entries.map { it.date })
        assertEquals(listOf("2025-04-02"), groups[1].entries.map { it.date })
        assertEquals(listOf("2024-12-31"), groups[2].entries.map { it.date })
    }

    @Test
    fun empty_list_produces_no_groups() {
        assertTrue(groupStoriesByMonth(emptyList()).isEmpty())
    }
}
