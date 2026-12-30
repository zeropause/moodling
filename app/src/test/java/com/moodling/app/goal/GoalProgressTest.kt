package com.moodling.app.goal

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class GoalProgressTest {

    @Test
    fun sebelum_mulai_berstatus_belum_mulai_0_persen() {
        val progress = calculateGoalProgress(
            startDate = LocalDate.of(2026, 5, 10),
            targetDate = LocalDate.of(2026, 5, 20),
            today = LocalDate.of(2026, 5, 5),
        )
        assertEquals(GoalStatus.NOT_STARTED, progress.status)
        assertEquals(15L, progress.daysRemaining)
        assertEquals(0, progress.percent)
    }

    @Test
    fun hari_mulai_0_persen_dan_sisa_penuh() {
        val progress = calculateGoalProgress(
            startDate = LocalDate.of(2026, 5, 10),
            targetDate = LocalDate.of(2026, 5, 20),
            today = LocalDate.of(2026, 5, 10),
        )
        assertEquals(GoalStatus.IN_PROGRESS, progress.status)
        assertEquals(10L, progress.daysRemaining)
        assertEquals(0, progress.percent)
    }

    @Test
    fun pertengahan_goal_dibulatkan_ke_bawah() {
        val progress = calculateGoalProgress(
            startDate = LocalDate.of(2026, 5, 1),
            targetDate = LocalDate.of(2026, 5, 4),
            today = LocalDate.of(2026, 5, 2),
        )
        assertEquals(GoalStatus.IN_PROGRESS, progress.status)
        assertEquals(2L, progress.daysRemaining)
        assertEquals(33, progress.percent)
    }

    @Test
    fun hari_target_0_hari_lagi_dan_100_persen() {
        val progress = calculateGoalProgress(
            startDate = LocalDate.of(2026, 5, 10),
            targetDate = LocalDate.of(2026, 5, 20),
            today = LocalDate.of(2026, 5, 20),
        )
        assertEquals(GoalStatus.IN_PROGRESS, progress.status)
        assertEquals(0L, progress.daysRemaining)
        assertEquals(100, progress.percent)
    }

    @Test
    fun setelah_target_berstatus_selesai_0_hari_lagi_100_persen() {
        val progress = calculateGoalProgress(
            startDate = LocalDate.of(2026, 5, 10),
            targetDate = LocalDate.of(2026, 5, 20),
            today = LocalDate.of(2026, 5, 25),
        )
        assertEquals(GoalStatus.COMPLETED, progress.status)
        assertEquals(0L, progress.daysRemaining)
        assertEquals(100, progress.percent)
    }

    @Test
    fun lintas_tahun_dan_kabisat_dihitung_benar() {
        val progress = calculateGoalProgress(
            startDate = LocalDate.of(2023, 12, 31),
            targetDate = LocalDate.of(2024, 3, 1),
            today = LocalDate.of(2024, 2, 29),
        )
        // 31 Des -> 1 Mar 2024 (kabisat) = 61 hari span; 31 Des -> 29 Feb = 60 hari lewat
        assertEquals(GoalStatus.IN_PROGRESS, progress.status)
        assertEquals(1L, progress.daysRemaining)
        assertEquals(98, progress.percent)

        val cells = buildGoalDayCells(
            startDate = LocalDate.of(2023, 12, 31),
            targetDate = LocalDate.of(2024, 3, 1),
            today = LocalDate.of(2024, 2, 29),
            entries = emptyList(),
        )
        assertEquals(62, cells.size)
    }

    @Test
    fun urutan_daftar_berjalan_terdekat_belum_mulai_lalu_selesai() {
        val today = LocalDate.of(2026, 5, 10)
        val goals = listOf(
            GoalEntity(id = 1, name = "Selesai", startDate = "2026-04-01", targetDate = "2026-05-01"),
            GoalEntity(id = 2, name = "Belum mulai", startDate = "2026-05-20", targetDate = "2026-06-20"),
            GoalEntity(id = 3, name = "Jauh", startDate = "2026-05-01", targetDate = "2026-06-30"),
            GoalEntity(id = 4, name = "Dekat", startDate = "2026-05-01", targetDate = "2026-05-15"),
        )
        val sorted = sortGoalItems(goals, today)
        assertEquals(listOf("Dekat", "Jauh", "Belum mulai", "Selesai"), sorted.map { it.goal.name })
    }
}
