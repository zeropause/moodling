package com.moodling.app.goal

import com.moodling.app.calendar.DayCell
import com.moodling.app.calendar.DayCellStatus
import com.moodling.app.data.MoodEntry
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class GoalStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
}

data class GoalProgress(
    val status: GoalStatus,
    val daysRemaining: Long,
    val percent: Int,
)

data class GoalListItem(
    val goal: GoalEntity,
    val startDate: LocalDate,
    val targetDate: LocalDate,
    val progress: GoalProgress,
)

fun calculateGoalProgress(
    startDate: LocalDate,
    targetDate: LocalDate,
    today: LocalDate,
): GoalProgress {
    val spanDays = ChronoUnit.DAYS.between(startDate, targetDate).coerceAtLeast(1L)
    val daysRemaining = ChronoUnit.DAYS.between(today, targetDate).coerceAtLeast(0L)
    val elapsedDays = ChronoUnit.DAYS.between(startDate, today)
    val percent = ((elapsedDays * 100L) / spanDays).toInt().coerceIn(0, 100)

    val status = when {
        today.isBefore(startDate) -> GoalStatus.NOT_STARTED
        today.isAfter(targetDate) -> GoalStatus.COMPLETED
        else -> GoalStatus.IN_PROGRESS
    }

    return GoalProgress(
        status = status,
        daysRemaining = daysRemaining,
        percent = percent,
    )
}

fun sortGoalItems(goals: List<GoalEntity>, today: LocalDate): List<GoalListItem> {
    val items = goals.map { goal ->
        val start = LocalDate.parse(goal.startDate)
        val target = LocalDate.parse(goal.targetDate)
        GoalListItem(
            goal = goal,
            startDate = start,
            targetDate = target,
            progress = calculateGoalProgress(start, target, today),
        )
    }

    return items.sortedWith(
        compareBy<GoalListItem>(
            { item ->
                when (item.progress.status) {
                    GoalStatus.IN_PROGRESS -> 0
                    GoalStatus.NOT_STARTED -> 1
                    GoalStatus.COMPLETED -> 2
                }
            },
            { item ->
                when (item.progress.status) {
                    GoalStatus.IN_PROGRESS -> item.progress.daysRemaining
                    GoalStatus.NOT_STARTED -> item.startDate.toEpochDay()
                    GoalStatus.COMPLETED -> -item.targetDate.toEpochDay()
                }
            },
            { item -> item.goal.name.lowercase() },
        ),
    )
}

fun buildGoalDayCells(
    startDate: LocalDate,
    targetDate: LocalDate,
    today: LocalDate,
    entries: List<MoodEntry>,
): List<DayCell> {
    val entriesByDate = entries.associateBy { it.date }
    val totalDays = (ChronoUnit.DAYS.between(startDate, targetDate) + 1L).toInt().coerceAtLeast(0)

    return List(totalDays) { offset ->
        val date = startDate.plusDays(offset.toLong())
        if (date.isAfter(today)) {
            DayCell(
                date = date,
                status = DayCellStatus.FUTURE,
                mood = null,
                hasDescription = false,
                isToday = false,
            )
        } else {
            val entry = entriesByDate[date.toString()]
            if (entry != null) {
                DayCell(
                    date = date,
                    status = DayCellStatus.FILLED,
                    mood = entry.mood,
                    hasDescription = entry.description.isNotBlank(),
                    isToday = date == today,
                )
            } else {
                DayCell(
                    date = date,
                    status = DayCellStatus.EMPTY,
                    mood = null,
                    hasDescription = false,
                    isToday = date == today,
                )
            }
        }
    }
}

fun goalScrollTargetIndex(
    startDate: LocalDate,
    targetDate: LocalDate,
    today: LocalDate,
): Int {
    val totalDays = (ChronoUnit.DAYS.between(startDate, targetDate) + 1L).toInt().coerceAtLeast(1)
    if (today.isBefore(startDate)) return 0
    if (today.isAfter(targetDate)) return totalDays - 1
    return ChronoUnit.DAYS.between(startDate, today).toInt().coerceIn(0, totalDays - 1)
}
