package com.moodling.app.goal

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.moodling.app.R
import java.time.LocalDate

@Composable
fun formatGoalProgressText(progress: GoalProgress): String = when (progress.status) {
    GoalStatus.NOT_STARTED -> stringResource(R.string.goal_status_not_started)
    GoalStatus.COMPLETED -> stringResource(R.string.goal_status_completed)
    GoalStatus.IN_PROGRESS -> stringResource(
        R.string.goal_status_in_progress,
        progress.daysRemaining,
        progress.percent,
    )
}

@Composable
fun formatGoalDateLabel(dateIso: String): String {
    val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
    val monthNames = stringArrayResource(R.array.month_names)
    return "${date.dayOfMonth} ${monthNames[date.monthValue - 1]} ${date.year}"
}
