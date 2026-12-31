package com.moodling.app.goal

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class GoalProgressTest {

    @Test
    fun before_start_is_not_started_at_0_percent() {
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
    fun start_day_is_0_percent_with_all_days_remaining() {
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
    fun mid_goal_is_rounded_down() {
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
    fun target_day_has_0_days_left_and_100_percent() {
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
    fun after_target_is_completed_with_0_days_left_at_100_percent() {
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
    fun cross_year_and_leap_year_are_counted_correctly() {
        val progress = calculateGoalProgress(
            startDate = LocalDate.of(2023, 12, 31),
            targetDate = LocalDate.of(2024, 3, 1),
            today = LocalDate.of(2024, 2, 29),
        )
        // Dec 31 -> Mar 1, 2024 (leap year) = 61-day span; Dec 31 -> Feb 29 = 60 days elapsed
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
    fun list_order_is_nearest_in_progress_then_not_started_then_completed() {
        val today = LocalDate.of(2026, 5, 10)
        val goals = listOf(
            GoalEntity(id = 1, name = "Completed", startDate = "2026-04-01", targetDate = "2026-05-01"),
            GoalEntity(id = 2, name = "Not started", startDate = "2026-05-20", targetDate = "2026-06-20"),
            GoalEntity(id = 3, name = "Far", startDate = "2026-05-01", targetDate = "2026-06-30"),
            GoalEntity(id = 4, name = "Near", startDate = "2026-05-01", targetDate = "2026-05-15"),
        )
        val sorted = sortGoalItems(goals, today)
        assertEquals(listOf("Near", "Far", "Not started", "Completed"), sorted.map { it.goal.name })
    }
}
