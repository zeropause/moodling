package com.moodling.app.story

import com.moodling.app.data.MoodEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class StoryGroupingTest {

    @Test
    fun cerita_dikelompokkan_per_bulan_terbaru_di_atas_dan_tanpa_kosong() {
        val entries = listOf(
            MoodEntry("2025-04-02", 4, "April awal", 1L),
            MoodEntry("2025-06-05", 5, "", 2L),
            MoodEntry("2025-06-15", 6, "Juni pertengahan", 3L),
            MoodEntry("2025-06-01", 3, "Juni awal", 4L),
            MoodEntry("2024-12-31", 2, "Akhir tahun lalu", 5L),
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
    fun daftar_kosong_menghasilkan_nol_grup() {
        assertTrue(groupStoriesByMonth(emptyList()).isEmpty())
    }
}
