package com.moodling.app.goal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalValidatorTest {

    @Test
    fun nama_dirapikan_dan_valid() {
        val validated = GoalValidator.validate(
            name = "  Belajar Kotlin  ",
            startDate = "2026-01-01",
            targetDate = "2026-01-31",
        )
        assertEquals("Belajar Kotlin", validated.name)
        assertEquals(LocalDate.of(2026, 1, 1), validated.startDate)
        assertEquals(LocalDate.of(2026, 1, 31), validated.targetDate)
    }

    @Test
    fun nama_kosong_ditolak() {
        val error = runCatching {
            GoalValidator.validate("   ", "2026-01-01", "2026-01-31")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.NAME, error?.field)
    }

    @Test
    fun nama_lebih_dari_60_karakter_ditolak_dan_60_diterima() {
        val valid = GoalValidator.validate("a".repeat(60), "2026-01-01", "2026-01-02")
        assertEquals(60, valid.name.length)

        val error = runCatching {
            GoalValidator.validate("a".repeat(61), "2026-01-01", "2026-01-02")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.NAME, error?.field)
    }

    @Test
    fun tanggal_tidak_valid_ditolak() {
        val startErr = runCatching {
            GoalValidator.validate("Tes", "2025-02-29", "2025-03-10")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.START_DATE, startErr?.field)

        val targetErr = runCatching {
            GoalValidator.validate("Tes", "2025-02-01", "2025-04-31")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.TARGET_DATE, targetErr?.field)
    }

    @Test
    fun target_harus_setelah_mulai() {
        val sameErr = runCatching {
            GoalValidator.validate("Tes", "2026-05-10", "2026-05-10")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.TARGET_DATE, sameErr?.field)

        val beforeErr = runCatching {
            GoalValidator.validate("Tes", "2026-05-10", "2026-05-09")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.TARGET_DATE, beforeErr?.field)
    }

    @Test
    fun rentang_maksimal_3660_hari() {
        val start = LocalDate.of(2026, 1, 1)
        val validTarget = start.plusDays(3659) // 3660 hari inklusif
        val valid = GoalValidator.validate("Panjang", start.toString(), validTarget.toString())
        assertEquals(validTarget, valid.targetDate)

        val invalidTarget = start.plusDays(3660) // 3661 hari inklusif
        val error = runCatching {
            GoalValidator.validate("Terlalu panjang", start.toString(), invalidTarget.toString())
        }.exceptionOrNull() as? GoalValidationException
        assertTrue(error is GoalValidationException)
        assertEquals(GoalValidationField.TARGET_DATE, error?.field)
    }
}
