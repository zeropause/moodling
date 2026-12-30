package com.moodling.app.goal

import com.moodling.app.data.MoodEntryValidator
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class GoalValidationField {
    NAME,
    START_DATE,
    TARGET_DATE,
}

enum class GoalValidationError {
    NAME_EMPTY,
    NAME_TOO_LONG,
    START_DATE_INVALID,
    TARGET_DATE_INVALID,
    TARGET_NOT_AFTER_START,
    RANGE_TOO_LONG,
}

class GoalValidationException(
    val field: GoalValidationField,
    val error: GoalValidationError,
) : IllegalArgumentException(error.name)

data class ValidatedGoal(
    val name: String,
    val startDate: LocalDate,
    val targetDate: LocalDate,
)

object GoalValidator {
    const val MAX_NAME_LENGTH = 60
    const val MAX_RANGE_DAYS = 3660L

    fun validate(name: String, startDate: String, targetDate: String): ValidatedGoal {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            throw GoalValidationException(GoalValidationField.NAME, GoalValidationError.NAME_EMPTY)
        }
        if (trimmedName.length > MAX_NAME_LENGTH) {
            throw GoalValidationException(GoalValidationField.NAME, GoalValidationError.NAME_TOO_LONG)
        }

        val parsedStart = try {
            MoodEntryValidator.parseStrictDate(startDate)
        } catch (_: IllegalArgumentException) {
            throw GoalValidationException(GoalValidationField.START_DATE, GoalValidationError.START_DATE_INVALID)
        }

        val parsedTarget = try {
            MoodEntryValidator.parseStrictDate(targetDate)
        } catch (_: IllegalArgumentException) {
            throw GoalValidationException(GoalValidationField.TARGET_DATE, GoalValidationError.TARGET_DATE_INVALID)
        }

        if (!parsedTarget.isAfter(parsedStart)) {
            throw GoalValidationException(GoalValidationField.TARGET_DATE, GoalValidationError.TARGET_NOT_AFTER_START)
        }

        val inclusiveDays = ChronoUnit.DAYS.between(parsedStart, parsedTarget) + 1L
        if (inclusiveDays > MAX_RANGE_DAYS) {
            throw GoalValidationException(GoalValidationField.TARGET_DATE, GoalValidationError.RANGE_TOO_LONG)
        }

        return ValidatedGoal(
            name = trimmedName,
            startDate = parsedStart,
            targetDate = parsedTarget,
        )
    }
}
