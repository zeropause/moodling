package com.moodling.app.calendar

import com.moodling.app.data.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MonthCalendarGridTest {

    @Test
    fun january_1_2026_is_a_thursday_in_column_5() {
        val today = LocalDate.of(2026, 1, 10)
        val block = buildMonthBlockGrid(
            year = 2026,
            month = 1,
            today = today,
            entriesByDate = emptyMap(),
        )

        // Columns start on Sunday: 0=Sun, 1=Mon, 2=Tue, 3=Wed, 4=Thu (5th column)
        assertEquals(4, sundayBasedColumn(LocalDate.of(2026, 1, 1)))
        for (col in 0..3) {
            assertNull(block.weeks[0][col])
        }
        assertEquals(LocalDate.of(2026, 1, 1), block.weeks[0][4]?.date)
    }

    @Test
    fun six_week_months_may_2026_and_august_2026() {
        val today = LocalDate.of(2026, 12, 1)

        val may2026 = buildMonthBlockGrid(2026, 5, today, emptyMap())
        val mayActiveWeeks = may2026.weeks.count { week -> week.any { it != null } }
        assertEquals(6, mayActiveWeeks)
        assertEquals(LocalDate.of(2026, 5, 31), may2026.weeks[5][0]?.date)

        val aug2026 = buildMonthBlockGrid(2026, 8, today, emptyMap())
        val augActiveWeeks = aug2026.weeks.count { week -> week.any { it != null } }
        assertEquals(6, augActiveWeeks)
        assertEquals(LocalDate.of(2026, 8, 31), aug2026.weeks[5][1]?.date)
    }

    @Test
    fun february_has_29_days_in_leap_years_and_28_otherwise() {
        val today = LocalDate.of(2026, 6, 15)

        val feb2024 = buildMonthBlockGrid(2024, 2, today, emptyMap())
        assertEquals(29, feb2024.weeks.flatten().count { it != null })
        assertNotNull(feb2024.cellForDay(29))

        val feb2025 = buildMonthBlockGrid(2025, 2, today, emptyMap())
        assertEquals(28, feb2025.weeks.flatten().count { it != null })
        assertNull(feb2025.cellForDay(29))
    }

    @Test
    fun today_and_next_month_and_filled_count() {
        val today = LocalDate.of(2025, 6, 15)
        val entries = listOf(
            MoodEntry(date = "2025-06-01", mood = 4, description = "Start", updatedAt = 1L),
            MoodEntry(date = "2025-06-15", mood = 5, description = "", updatedAt = 2L),
            MoodEntry(date = "2025-06-16", mood = 6, description = "Future", updatedAt = 3L),
        )

        val blocks = buildYearMonthBlocks(2025, today, entries)
        assertEquals(12, blocks.size)

        val june = blocks[5]
        assertTrue(june.isCurrentMonth)
        assertFalse(june.isFutureMonth)
        assertEquals(2, june.filledCount)
        assertTrue(june.cellForDay(1)?.hasDescription == true)
        assertTrue(june.cellForDay(15)?.isToday == true)
        assertFalse(june.cellForDay(15)?.hasDescription == true)
        assertEquals(DayCellStatus.FUTURE, june.cellForDay(16)?.status)
        assertNull(june.cellForDay(16)?.mood)

        val july = blocks[6]
        assertTrue(july.isFutureMonth)
        assertFalse(july.isCurrentMonth)

        val may = blocks[4]
        assertFalse(may.isFutureMonth)
        assertFalse(may.isCurrentMonth)

        val totalToday = blocks.flatMap { it.weeks.flatten() }.count { it?.isToday == true }
        assertEquals(1, totalToday)
    }
}
