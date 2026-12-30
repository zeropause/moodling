package com.moodling.app.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodling.app.R
import com.moodling.app.ui.theme.MoodlingTheme
import com.moodling.app.ui.theme.moodColor
import java.time.LocalDate

private val VisibleDayLabels = setOf(1, 5, 10, 15, 20, 25, 30)
private val DayLabelColumnWidth = 24.dp
private val MinRowHeight = 20.dp
private val MoodOutlineColorLight = Color(0x80EDEDEB)

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MoodlingTheme.palette
    val monthInitials = stringArrayResource(R.array.month_initials)
    val monthNames = stringArrayResource(R.array.month_names)
    val moodLabels = arrayOf(
        stringResource(R.string.mood_1_label),
        stringResource(R.string.mood_2_label),
        stringResource(R.string.mood_3_label),
        stringResource(R.string.mood_4_label),
        stringResource(R.string.mood_5_label),
        stringResource(R.string.mood_6_label),
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        YearHeader(
            year = state.selectedYear,
            canGoNextYear = state.canGoNextYear,
            onPreviousYear = onPreviousYear,
            onNextYear = onNextYear,
        )

        Spacer(modifier = Modifier.height(8.dp))

        MonthHeaderRow(monthInitials = monthInitials)

        Spacer(modifier = Modifier.height(4.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val density = LocalDensity.current
            val cellWidth = (maxWidth - DayLabelColumnWidth) / CALENDAR_MONTHS
            val minRowHeightPx = with(density) { MinRowHeight.roundToPx() }
            val availableHeightPx = with(density) { maxHeight.toPx().toInt() }
            val fittedRowHeightPx = availableHeightPx / CALENDAR_MAX_DAYS
            val rowHeightPx = maxOf(minRowHeightPx, fittedRowHeightPx)
            val rowHeight = with(density) { rowHeightPx.toDp() }
            val needsScroll = fittedRowHeightPx < minRowHeightPx
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (needsScroll) Modifier.verticalScroll(scrollState) else Modifier),
            ) {
                state.grid.rows.forEachIndexed { dayIndex, row ->
                    val dayOfMonth = dayIndex + 1
                    CalendarDayRow(
                        year = state.selectedYear,
                        dayOfMonth = dayOfMonth,
                        cells = row,
                        rowHeight = rowHeight,
                        cellWidth = cellWidth,
                        monthNames = monthNames,
                        moodLabels = moodLabels,
                        onDayClick = onDayClick,
                    )
                }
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
private fun YearHeader(
    year: Int,
    canGoNextYear: Boolean,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val prevDesc = stringResource(R.string.previous_year)
    val nextDesc = stringResource(R.string.next_year)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = year.toString(),
            style = TextStyle(
                color = palette.textPrimary,
                fontFamily = FontFamily.Serif,
                fontSize = 32.sp,
                fontWeight = FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
        )

        Row(
            modifier = Modifier.offset(x = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPreviousYear,
                modifier = Modifier.size(48.dp),
            ) {
                ChevronIcon(
                    direction = ChevronDirection.LEFT,
                    color = palette.textPrimary,
                    contentDescription = prevDesc,
                )
            }
            IconButton(
                onClick = onNextYear,
                enabled = canGoNextYear,
                modifier = Modifier.size(48.dp),
            ) {
                ChevronIcon(
                    direction = ChevronDirection.RIGHT,
                    color = if (canGoNextYear) {
                        palette.textPrimary
                    } else {
                        palette.textSecondary.copy(alpha = 0.35f)
                    },
                    contentDescription = nextDesc,
                )
            }
        }
    }
}

private enum class ChevronDirection { LEFT, RIGHT }

@Composable
private fun ChevronIcon(
    direction: ChevronDirection,
    color: Color,
    contentDescription: String,
) {
    Canvas(
        modifier = Modifier
            .size(20.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        val strokeWidth = 1.75.dp.toPx()
        val midY = size.height / 2f
        val leftX = size.width * 0.34f
        val rightX = size.width * 0.66f
        val topY = size.height * 0.22f
        val bottomY = size.height * 0.78f

        val path = Path().apply {
            if (direction == ChevronDirection.LEFT) {
                moveTo(rightX, topY)
                lineTo(leftX, midY)
                lineTo(rightX, bottomY)
            } else {
                moveTo(leftX, topY)
                lineTo(rightX, midY)
                lineTo(leftX, bottomY)
            }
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

@Composable
private fun MonthHeaderRow(monthInitials: Array<String>) {
    val palette = MoodlingTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(DayLabelColumnWidth))
        monthInitials.forEach { initial ->
            Text(
                text = initial,
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

@Composable
private fun CalendarDayRow(
    year: Int,
    dayOfMonth: Int,
    cells: List<DayCell>,
    rowHeight: Dp,
    cellWidth: Dp,
    monthNames: Array<String>,
    moodLabels: Array<String>,
    onDayClick: (LocalDate) -> Unit,
) {
    val palette = MoodlingTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(DayLabelColumnWidth)
                .padding(end = 4.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            if (dayOfMonth in VisibleDayLabels) {
                Text(
                    text = dayOfMonth.toString(),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                        textAlign = TextAlign.End,
                    ),
                )
            }
        }

        cells.forEach { cell ->
            DayDotCell(
                year = year,
                cell = cell,
                width = cellWidth,
                height = rowHeight,
                monthName = monthNames[cell.month - 1],
                moodLabels = moodLabels,
                onDayClick = onDayClick,
            )
        }
    }
}

@Composable
private fun DayDotCell(
    year: Int,
    cell: DayCell,
    width: Dp,
    height: Dp,
    monthName: String,
    moodLabels: Array<String>,
    onDayClick: (LocalDate) -> Unit,
) {
    val palette = MoodlingTheme.palette

    if (cell.status == DayCellStatus.NON_EXISTENT) {
        Spacer(modifier = Modifier.size(width = width, height = height))
        return
    }

    val emptyText = stringResource(R.string.day_status_empty)
    val futureText = stringResource(R.string.day_status_future)
    val todayText = stringResource(R.string.day_status_today)
    val hasDescriptionText = stringResource(R.string.day_status_has_description)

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
            DayCellStatus.NON_EXISTENT -> Unit
        }
    }.joinToString(separator = ", ")

    val description = stringResource(
        R.string.day_content_description,
        cell.dayOfMonth,
        monthName,
        year,
        statusParts,
    )
    val openLabel = stringResource(R.string.day_action_open)
    val cellDate = cell.date
    val isClickable = cellDate != null && cell.status != DayCellStatus.FUTURE

    val targetFillColor = when (cell.status) {
        DayCellStatus.FILLED -> moodColor(cell.mood ?: 1)
        DayCellStatus.EMPTY -> palette.emptyDot
        DayCellStatus.FUTURE, DayCellStatus.NON_EXISTENT -> Color.Transparent
    }
    val animatedFillColor by animateColorAsState(
        targetValue = targetFillColor,
        animationSpec = tween(durationMillis = 180),
        label = "dotColor",
    )

    Canvas(
        modifier = Modifier
            .size(width = width, height = height)
            .then(
                if (isClickable) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = openLabel,
                        onClick = { onDayClick(cellDate) },
                    )
                } else {
                    Modifier
                }
            )
            .semantics { contentDescription = description },
    ) {
        val minDimension = size.minDimension
        val dotRadius = minOf(minDimension * 0.30f, 8.dp.toPx())
        val center = Offset(size.width / 2f, size.height / 2f)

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
                if (palette.isDark && cell.mood == 1) {
                    drawCircle(
                        color = MoodOutlineColorLight,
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
            DayCellStatus.NON_EXISTENT -> Unit
        }

        if (cell.isToday) {
            val ringGap = maxOf(2.dp.toPx(), minDimension * 0.08f)
            val ringStroke = 1.5.dp.toPx()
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

@Composable
private fun MoodLegend(
    lowLabel: String,
    highLabel: String,
) {
    val palette = MoodlingTheme.palette

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (mood in 1..6) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Canvas(modifier = Modifier.size(12.dp)) {
                        val radius = size.minDimension / 2f
                        drawCircle(color = moodColor(mood), radius = radius)
                        if (palette.isDark && mood == 1) {
                            drawCircle(
                                color = MoodOutlineColorLight,
                                radius = radius - 0.5.dp.toPx(),
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                    }
                    Text(
                        text = mood.toString(),
                        style = TextStyle(
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = lowLabel,
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
            Text(
                text = highLabel,
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
        }
    }
}
