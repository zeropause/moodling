package com.moodling.app.calendar

import com.moodling.app.data.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalendarGridTest {

    @Test
    fun feb_29_ada_di_2024_dan_tidak_ada_di_2025() {
        val today = LocalDate.of(2025, 6, 15)

        val grid2024 = buildCalendarYearGrid(2024, today, emptyList())
        val feb29_2024 = grid2024.cellAt(month = 2, dayOfMonth = 29)
        assertEquals(DayCellStatus.EMPTY, feb29_2024.status)
        assertEquals(LocalDate.of(2024, 2, 29), feb29_2024.date)

        val grid2025 = buildCalendarYearGrid(2025, today, emptyList())
        val feb29_2025 = grid2025.cellAt(month = 2, dayOfMonth = 29)
        assertEquals(DayCellStatus.NON_EXISTENT, feb29_2025.status)
        assertNull(feb29_2025.date)
    }

    @Test
    fun april_31_tidak_ada() {
        val grid = buildCalendarYearGrid(2025, LocalDate.of(2025, 6, 15), emptyList())
        val apr31 = grid.cellAt(month = 4, dayOfMonth = 31)
        assertEquals(DayCellStatus.NON_EXISTENT, apr31.status)
        assertNull(apr31.date)
    }

    @Test
    fun jumlah_hari_2024_adalah_366_dan_2025_adalah_365() {
        val today = LocalDate.of(2025, 6, 15)

        val count2024 = buildCalendarYearGrid(2024, today, emptyList())
            .rows.flatten().count { it.status != DayCellStatus.NON_EXISTENT }
        val count2025 = buildCalendarYearGrid(2025, today, emptyList())
            .rows.flatten().count { it.status != DayCellStatus.NON_EXISTENT }

        assertEquals(366, count2024)
        assertEquals(365, count2025)
    }

    @Test
    fun hari_ini_hanya_satu_dan_hanya_di_tahunnya() {
        val today = LocalDate.of(2025, 6, 15)

        val grid2025 = buildCalendarYearGrid(2025, today, emptyList())
        val todayCells2025 = grid2025.rows.flatten().filter { it.isToday }
        assertEquals(1, todayCells2025.size)
        assertEquals(today, todayCells2025.first().date)

        val grid2024 = buildCalendarYearGrid(2024, today, emptyList())
        val todayCells2024 = grid2024.rows.flatten().filter { it.isToday }
        assertTrue(todayCells2024.isEmpty())
    }

    @Test
    fun hari_setelah_hari_ini_terkunci_sebagai_future() {
        val today = LocalDate.of(2025, 6, 15)
        val entries = listOf(
            MoodEntry(date = "2025-06-15", mood = 5, description = "Hari ini", updatedAt = 1L),
            MoodEntry(date = "2025-06-16", mood = 6, description = "Masa depan", updatedAt = 2L),
        )

        val grid = buildCalendarYearGrid(2025, today, entries)

        val todayCell = grid.cellAt(month = 6, dayOfMonth = 15)
        assertEquals(DayCellStatus.FILLED, todayCell.status)
        assertTrue(todayCell.isToday)
        assertEquals(5, todayCell.mood)
        assertTrue(todayCell.hasDescription)

        val tomorrowCell = grid.cellAt(month = 6, dayOfMonth = 16)
        assertEquals(DayCellStatus.FUTURE, tomorrowCell.status)
        assertFalse(tomorrowCell.isToday)
        assertNull(tomorrowCell.mood)
        assertFalse(tomorrowCell.hasDescription)

        val dec31Cell = grid.cellAt(month = 12, dayOfMonth = 31)
        assertEquals(DayCellStatus.FUTURE, dec31Cell.status)
    }

    @Test
    fun entri_terisi_dengan_dan_tanpa_deskripsi() {
        val today = LocalDate.of(2025, 6, 15)
        val entries = listOf(
            MoodEntry(date = "2025-01-01", mood = 2, description = "Lelah", updatedAt = 1L),
            MoodEntry(date = "2025-01-02", mood = 4, description = "", updatedAt = 2L),
        )

        val grid = buildCalendarYearGrid(2025, today, entries)

        val jan1 = grid.cellAt(month = 1, dayOfMonth = 1)
        assertEquals(DayCellStatus.FILLED, jan1.status)
        assertEquals(2, jan1.mood)
        assertTrue(jan1.hasDescription)

        val jan2 = grid.cellAt(month = 1, dayOfMonth = 2)
        assertEquals(DayCellStatus.FILLED, jan2.status)
        assertEquals(4, jan2.mood)
        assertFalse(jan2.hasDescription)

        val jan3 = grid.cellAt(month = 1, dayOfMonth = 3)
        assertEquals(DayCellStatus.EMPTY, jan3.status)
        assertNull(jan3.mood)
        assertFalse(jan3.hasDescription)
    }
}
