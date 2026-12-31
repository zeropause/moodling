package com.moodling.app.goal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalValidatorTest {

    @Test
    fun name_is_trimmed_and_valid() {
        val validated = GoalValidator.validate(
            name = "  Learn Kotlin  ",
            startDate = "2026-01-01",
            targetDate = "2026-01-31",
        )
        assertEquals("Learn Kotlin", validated.name)
        assertEquals(LocalDate.of(2026, 1, 1), validated.startDate)
        assertEquals(LocalDate.of(2026, 1, 31), validated.targetDate)
    }

    @Test
    fun empty_name_is_rejected() {
        val error = runCatching {
            GoalValidator.validate("   ", "2026-01-01", "2026-01-31")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.NAME, error?.field)
    }

    @Test
    fun name_over_60_characters_is_rejected_and_60_is_accepted() {
        val valid = GoalValidator.validate("a".repeat(60), "2026-01-01", "2026-01-02")
        assertEquals(60, valid.name.length)

        val error = runCatching {
            GoalValidator.validate("a".repeat(61), "2026-01-01", "2026-01-02")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.NAME, error?.field)
    }

    @Test
    fun invalid_dates_are_rejected() {
        val startErr = runCatching {
            GoalValidator.validate("Test", "2025-02-29", "2025-03-10")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.START_DATE, startErr?.field)

        val targetErr = runCatching {
            GoalValidator.validate("Test", "2025-02-01", "2025-04-31")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.TARGET_DATE, targetErr?.field)
    }

    @Test
    fun target_must_be_after_start() {
        val sameErr = runCatching {
            GoalValidator.validate("Test", "2026-05-10", "2026-05-10")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.TARGET_DATE, sameErr?.field)

        val beforeErr = runCatching {
            GoalValidator.validate("Test", "2026-05-10", "2026-05-09")
        }.exceptionOrNull() as? GoalValidationException
        assertEquals(GoalValidationField.TARGET_DATE, beforeErr?.field)
    }

    @Test
    fun range_is_at_most_3660_days() {
        val start = LocalDate.of(2026, 1, 1)
        val validTarget = start.plusDays(3659) // 3660 days inclusive
        val valid = GoalValidator.validate("Long", start.toString(), validTarget.toString())
        assertEquals(validTarget, valid.targetDate)

        val invalidTarget = start.plusDays(3660) // 3661 days inclusive
        val error = runCatching {
            GoalValidator.validate("Too long", start.toString(), invalidTarget.toString())
        }.exceptionOrNull() as? GoalValidationException
        assertTrue(error is GoalValidationException)
        assertEquals(GoalValidationField.TARGET_DATE, error?.field)
    }
}
