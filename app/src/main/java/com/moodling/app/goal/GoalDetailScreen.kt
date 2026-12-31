package com.moodling.app.goal

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodling.app.R
import com.moodling.app.calendar.DayCell
import com.moodling.app.calendar.DayCellStatus
import com.moodling.app.calendar.MoodLegend
import com.moodling.app.ui.theme.MoodlingTheme
import com.moodling.app.ui.theme.moodColor
import com.moodling.app.ui.theme.moodOutlineColor
import java.time.LocalDate

private const val GOAL_GRID_COLUMNS = 10

@Composable
fun GoalDetailScreen(
    detail: GoalDetailUiState,
    deleteError: GoalError?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MoodlingTheme.palette
    val monthNames = stringArrayResource(R.array.month_names)
    val moodLabels = arrayOf(
        stringResource(R.string.mood_1_label),
        stringResource(R.string.mood_2_label),
        stringResource(R.string.mood_3_label),
        stringResource(R.string.mood_4_label),
        stringResource(R.string.mood_5_label),
        stringResource(R.string.mood_6_label),
    )

    val gridState = rememberLazyGridState()
    LaunchedEffect(detail.goal.id) {
        gridState.scrollToItem(detail.initialScrollIndex)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        val backDesc = stringResource(R.string.goal_back_to_list)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = backDesc,
                        onClick = onBack,
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = backDesc
                    }
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SmallLeftChevron(color = palette.textSecondary)
                Text(
                    text = stringResource(R.string.goal_title),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                ) {
                    Text(text = stringResource(R.string.goal_edit), fontSize = 14.sp)
                }
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                ) {
                    Text(text = stringResource(R.string.goal_delete), fontSize = 14.sp)
                }
            }
        }

        Text(
            text = detail.goal.name,
            modifier = Modifier.semantics { heading() },
            style = TextStyle(
                color = palette.textPrimary,
                fontFamily = FontFamily.Serif,
                fontSize = 32.sp,
                fontWeight = FontWeight.Normal,
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = formatGoalProgressText(detail.progress),
            style = TextStyle(
                color = palette.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
        )

        if (deleteError == GoalError.DELETE_FAILED) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.goal_error_delete_failed),
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(GOAL_GRID_COLUMNS),
            state = gridState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            itemsIndexed(
                items = detail.cells,
                key = { _, cell -> cell.date.toString() },
            ) { index, cell ->
                GoalDayDot(
                    columnIndex = index % GOAL_GRID_COLUMNS,
                    cell = cell,
                    monthName = monthNames[cell.date.monthValue - 1],
                    moodLabels = moodLabels,
                    onClick = { onDayClick(cell.date) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        MoodLegend(
            lowLabel = moodLabels.first(),
            highLabel = moodLabels.last(),
        )
    }
}

@Composable
private fun GoalDayDot(
    columnIndex: Int,
    cell: DayCell,
    monthName: String,
    moodLabels: Array<String>,
    onClick: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val emptyText = stringResource(R.string.day_status_empty)
    val futureText = stringResource(R.string.day_status_future)
    val todayText = stringResource(R.string.day_status_today)
    val hasDescriptionText = stringResource(R.string.day_status_has_description)
    val openLabel = stringResource(R.string.day_action_open)

    val statusParts = buildList {
        if (cell.isToday) {
            add(todayText)
        }
        when (cell.status) {
            DayCellStatus.FUTURE -> add(futureText)
            DayCellStatus.EMPTY -> add(emptyText)
            DayCellStatus.FILLED -> {
                val moodIndex = (cell.mood ?: 1) - 1
                add(moodLabels[moodIndex.coerceIn(0, moodLabels.lastIndex)])
                if (cell.hasDescription) {
                    add(hasDescriptionText)
                }
            }
        }
    }.joinToString(separator = ", ")

    val description = stringResource(
        R.string.day_content_description,
        cell.date.dayOfMonth,
        monthName,
        cell.date.year,
        statusParts,
    )

    val isClickable = cell.status != DayCellStatus.FUTURE
    val targetFillColor = when (cell.status) {
        DayCellStatus.FILLED -> moodColor(cell.mood ?: 1)
        DayCellStatus.EMPTY -> palette.emptyDot
        DayCellStatus.FUTURE -> Color.Transparent
    }
    val animatedFillColor by animateColorAsState(
        targetValue = targetFillColor,
        animationSpec = tween(durationMillis = 180),
        label = "goalDotColor",
    )

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .then(
                if (isClickable) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = openLabel,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDimension = size.minDimension
            val dotRadius = kotlin.math.floor(minDimension * 0.32f).coerceAtLeast(1f)
            // The first column aligns with the left edge (0f), the last column with the right edge (size.width).
            val maxOffset = (size.width / 2f) - dotRadius
            val factor = (columnIndex / (GOAL_GRID_COLUMNS - 1f)) * 2f - 1f
            val center = Offset(size.width / 2f + factor * maxOffset, size.height / 2f)

            when (cell.status) {
                DayCellStatus.FUTURE -> {
                    drawCircle(
                        color = palette.textSecondary.copy(alpha = 0.35f),
                        radius = dotRadius,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                DayCellStatus.EMPTY -> {
                    drawCircle(
                        color = animatedFillColor,
                        radius = dotRadius,
                        center = center,
                    )
                }
                DayCellStatus.FILLED -> {
                    drawCircle(
                        color = animatedFillColor,
                        radius = dotRadius,
                        center = center,
                    )
                    moodOutlineColor(cell.mood ?: 1, palette.isDark)?.let { outline ->
                        drawCircle(
                            color = outline,
                            radius = dotRadius,
                            center = center,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                    if (cell.hasDescription) {
                        drawCircle(
                            color = palette.background,
                            radius = dotRadius * 0.32f,
                            center = center,
                        )
                    }
                }
            }

            if (cell.isToday) {
                val ringStroke = 1.5.dp.toPx()
                val ringGap = maxOf(2.dp.toPx(), minDimension * 0.08f)
                val maxRingRadius = (minDimension / 2f) - (ringStroke / 2f)
                val ringRadius = minOf(dotRadius + ringGap, maxRingRadius)
                drawCircle(
                    color = palette.textPrimary,
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = ringStroke),
                )
            }
        }
    }
}

@Composable
fun GoalDeleteConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        tonalElevation = 0.dp,
        title = {
            Text(
                text = stringResource(R.string.goal_delete_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.goal_delete_message),
                fontSize = 14.sp,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.textPrimary),
            ) {
                Text(
                    text = stringResource(R.string.goal_delete),
                    fontWeight = FontWeight.Medium,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
            ) {
                Text(text = stringResource(R.string.editor_cancel))
            }
        },
    )
}

@Composable
private fun SmallLeftChevron(color: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val strokeWidth = 1.75.dp.toPx()
        val path = Path().apply {
            moveTo(size.width * 0.66f, size.height * 0.22f)
            lineTo(size.width * 0.34f, size.height / 2f)
            lineTo(size.width * 0.66f, size.height * 0.78f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
