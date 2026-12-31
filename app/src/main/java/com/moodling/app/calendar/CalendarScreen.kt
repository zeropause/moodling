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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.heading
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
import com.moodling.app.ui.theme.contrastTextColor
import com.moodling.app.ui.theme.moodColor
import com.moodling.app.ui.theme.moodOutlineColor
import java.time.LocalDate

private const val YEAR_GRID_COLUMNS = 3
private const val YEAR_GRID_ROWS = 4
private val YearColumnGap = 12.dp
private val YearMinRowGap = 12.dp
private val YearBlockLabelHeight = 20.dp
private val MonthMinRowHeight = 56.dp
private val MonthMaxRowHeight = 80.dp

@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onMonthClick: (Int) -> Unit,
    onBackToYear: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MoodlingTheme.palette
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        when (state.viewMode) {
            CalendarViewMode.YEAR -> YearCalendarContent(
                state = state,
                onPreviousYear = onPreviousYear,
                onNextYear = onNextYear,
                onMonthClick = onMonthClick,
                modifier = Modifier.weight(1f),
            )
            CalendarViewMode.MONTH -> MonthCalendarContent(
                state = state,
                moodLabels = moodLabels,
                onBackToYear = onBackToYear,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onDayClick = onDayClick,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        MoodLegend(
            lowLabel = moodLabels.first(),
            highLabel = moodLabels.last(),
        )
    }
}

@Composable
private fun YearCalendarContent(
    state: CalendarUiState,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onMonthClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val monthShortNames = stringArrayResource(R.array.month_short_names)
    val monthNames = stringArrayResource(R.array.month_names)

    Column(modifier = modifier.fillMaxWidth()) {
        YearHeader(
            year = state.selectedYear,
            canGoNextYear = state.canGoNextYear,
            onPreviousYear = onPreviousYear,
            onNextYear = onNextYear,
        )

        Spacer(modifier = Modifier.height(12.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val density = LocalDensity.current
            val scaledLabelHeightDp = with(density) { (13.sp * 1.45f).toDp() }
            val yearBlockLabelHeightDp = maxOf(YearBlockLabelHeight, scaledLabelHeightDp)
            val availableWidthPx = with(density) { (maxWidth - YearColumnGap * (YEAR_GRID_COLUMNS - 1)).toPx().toInt() }
            val blockWidthPx = maxOf(0, availableWidthPx / YEAR_GRID_COLUMNS)
            val dotCellPx = maxOf(1, blockWidthPx / DAYS_IN_WEEK)
            val dotCellDp = with(density) { dotCellPx.toDp() }
            val blockWidthDp = with(density) { blockWidthPx.toDp() }
            val gridHeightDp = with(density) { (dotCellPx * MAX_WEEKS_IN_MONTH).toDp() }

            val availableHeightPx = with(density) { maxHeight.toPx().toInt() }
            val blockHeightPx = with(density) { (yearBlockLabelHeightDp + 4.dp + gridHeightDp).roundToPx() }
            val minRowGapPx = with(density) { YearMinRowGap.roundToPx() }
            val remainingHeightPx = availableHeightPx - (YEAR_GRID_ROWS * blockHeightPx)
            val rowGapPx = if (YEAR_GRID_ROWS > 1) {
                maxOf(minRowGapPx, remainingHeightPx / (YEAR_GRID_ROWS - 1))
            } else {
                0
            }
            val rowGapDp = with(density) { rowGapPx.toDp() }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(rowGapDp),
            ) {
                for (rowIndex in 0 until YEAR_GRID_ROWS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        for (colIndex in 0 until YEAR_GRID_COLUMNS) {
                            val blockIndex = rowIndex * YEAR_GRID_COLUMNS + colIndex
                            val block = state.monthBlocks[blockIndex]
                            MonthMiniBlock(
                                block = block,
                                shortName = monthShortNames[blockIndex],
                                fullName = monthNames[blockIndex],
                                blockWidth = blockWidthDp,
                                gridHeight = gridHeightDp,
                                labelHeight = yearBlockLabelHeightDp,
                                cellSize = dotCellDp,
                                onClick = { onMonthClick(block.month) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthMiniBlock(
    block: MonthBlockGrid,
    shortName: String,
    fullName: String,
    blockWidth: Dp,
    gridHeight: Dp,
    labelHeight: Dp,
    cellSize: Dp,
    onClick: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val description = when {
        block.isFutureMonth -> stringResource(R.string.month_block_description_future, fullName, block.year)
        block.filledCount > 0 -> stringResource(
            R.string.month_block_description_filled,
            fullName,
            block.year,
            block.filledCount,
        )
        else -> stringResource(R.string.month_block_description_empty, fullName, block.year)
    }
    val openLabel = stringResource(R.string.month_block_open)

    val labelColor = when {
        block.isCurrentMonth -> palette.textPrimary
        block.isFutureMonth -> palette.textSecondary.copy(alpha = 0.45f)
        else -> palette.textSecondary
    }

    Column(
        modifier = Modifier
            .then(
                if (!block.isFutureMonth) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = openLabel,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
            },
    ) {
        Text(
            text = shortName,
            modifier = Modifier.height(labelHeight),
            style = TextStyle(
                color = labelColor,
                fontSize = 13.sp,
                fontWeight = if (block.isCurrentMonth) FontWeight.Medium else FontWeight.Normal,
                fontFeatureSettings = "tnum",
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .size(width = blockWidth, height = gridHeight),
        ) {
            val cellPx = cellSize.toPx()
            val dotRadius = kotlin.math.floor(cellPx * 0.34f).coerceAtLeast(1f)
            val outlineStroke = 0.9.dp.toPx()
            val ringStroke = 1.25.dp.toPx()
            val ringGap = maxOf(1.2.dp.toPx(), cellPx * 0.08f)
            // The left edge of first-column dots aligns with 0f (month name) and the right edge of the last column with size.width.
            val firstCenterX = dotRadius
            val lastCenterX = size.width - dotRadius
            val stepX = (lastCenterX - firstCenterX) / (DAYS_IN_WEEK - 1)
            val firstCenterY = dotRadius
            val lastCenterY = size.height - dotRadius
            val stepY = (lastCenterY - firstCenterY) / (MAX_WEEKS_IN_MONTH - 1)

            block.weeks.forEachIndexed { weekIndex, week ->
                week.forEachIndexed { dayIndex, cell ->
                    if (cell != null) {
                        val cx = firstCenterX + dayIndex * stepX
                        val cy = firstCenterY + weekIndex * stepY
                        val center = Offset(cx, cy)

                        when (cell.status) {
                            DayCellStatus.FUTURE -> {
                                drawCircle(
                                    color = palette.textSecondary.copy(alpha = 0.35f),
                                    radius = dotRadius,
                                    center = center,
                                    style = Stroke(width = outlineStroke),
                                )
                            }
                            DayCellStatus.EMPTY -> {
                                drawCircle(
                                    color = palette.emptyDot,
                                    radius = dotRadius,
                                    center = center,
                                )
                            }
                            DayCellStatus.FILLED -> {
                                drawCircle(
                                    color = moodColor(cell.mood ?: 1),
                                    radius = dotRadius,
                                    center = center,
                                )
                                moodOutlineColor(cell.mood ?: 1, palette.isDark)?.let { outline ->
                                    drawCircle(
                                        color = outline,
                                        radius = dotRadius,
                                        center = center,
                                        style = Stroke(width = outlineStroke),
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
                            val maxRingRadius = (cellPx / 2f) - (ringStroke / 2f)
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
        }
    }
}

@Composable
private fun MonthCalendarContent(
    state: CalendarUiState,
    moodLabels: Array<String>,
    onBackToYear: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MoodlingTheme.palette
    val monthNames = stringArrayResource(R.array.month_names)
    val weekdayShortNames = stringArrayResource(R.array.weekday_short_names)
    val block = state.selectedMonthBlock
    val monthName = monthNames[block.month - 1]

    Column(modifier = modifier.fillMaxWidth()) {
        MonthHeader(
            year = block.year,
            monthName = monthName,
            canGoNextMonth = state.canGoNextMonth,
            onBackToYear = onBackToYear,
            onPreviousMonth = onPreviousMonth,
            onNextMonth = onNextMonth,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            weekdayShortNames.forEach { dayLabel ->
                Text(
                    text = dayLabel,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val density = LocalDensity.current
            val availableHeightPx = with(density) { maxHeight.toPx().toInt() }
            val minRowHeightPx = with(density) { MonthMinRowHeight.roundToPx() }
            val maxRowHeightPx = with(density) { MonthMaxRowHeight.roundToPx() }
            val rowHeightPx = (availableHeightPx / MAX_WEEKS_IN_MONTH).coerceIn(minRowHeightPx, maxRowHeightPx)
            val rowHeightDp = with(density) { rowHeightPx.toDp() }
            val cellWidthDp = maxWidth / DAYS_IN_WEEK
            val dotRadiusDp = minOf(cellWidthDp * 0.40f, rowHeightDp * 0.34f, 21.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                block.weeks.forEach { week ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeightDp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        week.forEach { cell ->
                            MonthDayCell(
                                cell = cell,
                                monthName = monthName,
                                moodLabels = moodLabels,
                                rowHeight = rowHeightDp,
                                dotRadius = dotRadiusDp,
                                onDayClick = onDayClick,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    cell: DayCell?,
    monthName: String,
    moodLabels: Array<String>,
    rowHeight: Dp,
    dotRadius: Dp,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MoodlingTheme.palette

    if (cell == null) {
        Spacer(modifier = modifier.height(rowHeight))
        return
    }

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
        label = "monthDotColor",
    )

    val numberColor = when (cell.status) {
        DayCellStatus.FILLED -> contrastTextColor(moodColor(cell.mood ?: 1))
        DayCellStatus.EMPTY -> palette.textPrimary
        DayCellStatus.FUTURE -> palette.textSecondary.copy(alpha = 0.55f)
    }

    val ringBoxSize = dotRadius * 2 + 8.dp

    Column(
        modifier = modifier
            .height(rowHeight)
            .then(
                if (isClickable) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = openLabel,
                        onClick = { onDayClick(cell.date) },
                    )
                } else {
                    Modifier
                }
            )
            .semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(ringBoxSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(ringBoxSize)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val dotRadiusPx = dotRadius.toPx()

                when (cell.status) {
                    DayCellStatus.FUTURE -> {
                        drawCircle(
                            color = palette.textSecondary.copy(alpha = 0.35f),
                            radius = dotRadiusPx,
                            center = center,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                    DayCellStatus.EMPTY -> {
                        drawCircle(
                            color = animatedFillColor,
                            radius = dotRadiusPx,
                            center = center,
                        )
                    }
                    DayCellStatus.FILLED -> {
                        drawCircle(
                            color = animatedFillColor,
                            radius = dotRadiusPx,
                            center = center,
                        )
                        moodOutlineColor(cell.mood ?: 1, palette.isDark)?.let { outline ->
                            drawCircle(
                                color = outline,
                                radius = dotRadiusPx,
                                center = center,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                    }
                }

                if (cell.isToday) {
                    val ringStroke = 1.5.dp.toPx()
                    val ringRadius = (size.minDimension / 2f) - (ringStroke / 2f)
                    drawCircle(
                        color = palette.textPrimary,
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = ringStroke),
                    )
                }
            }

            Text(
                text = cell.date.dayOfMonth.toString(),
                style = TextStyle(
                    color = numberColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        // Story marker in the month view: a small hollow bead directly below the dot.
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier.size(7.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (cell.status == DayCellStatus.FILLED && cell.hasDescription) {
                Canvas(modifier = Modifier.size(6.dp)) {
                    val radius = size.minDimension / 2f
                    val beadColor = moodColor(cell.mood ?: 1)
                    drawCircle(color = beadColor, radius = radius)
                    moodOutlineColor(cell.mood ?: 1, palette.isDark)?.let { outline ->
                        drawCircle(
                            color = outline,
                            radius = radius,
                            style = Stroke(width = 0.75.dp.toPx()),
                        )
                    }
                    drawCircle(
                        color = palette.background,
                        radius = radius * 0.40f,
                    )
                }
            }
        }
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
            modifier = Modifier.semantics { heading() },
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

@Composable
private fun MonthHeader(
    year: Int,
    monthName: String,
    canGoNextMonth: Boolean,
    onBackToYear: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val backDesc = stringResource(R.string.back_to_year)
    val prevDesc = stringResource(R.string.previous_month)
    val nextDesc = stringResource(R.string.next_month)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = backDesc,
                    onClick = onBackToYear,
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = backDesc
                }
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChevronIcon(
                direction = ChevronDirection.LEFT,
                color = palette.textSecondary,
                contentDescription = backDesc,
                sizeDp = 14.dp,
            )
            Text(
                text = year.toString(),
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = monthName,
                modifier = Modifier.semantics { heading() },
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
                    onClick = onPreviousMonth,
                    modifier = Modifier.size(48.dp),
                ) {
                    ChevronIcon(
                        direction = ChevronDirection.LEFT,
                        color = palette.textPrimary,
                        contentDescription = prevDesc,
                    )
                }
                IconButton(
                    onClick = onNextMonth,
                    enabled = canGoNextMonth,
                    modifier = Modifier.size(48.dp),
                ) {
                    ChevronIcon(
                        direction = ChevronDirection.RIGHT,
                        color = if (canGoNextMonth) {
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
}

private enum class ChevronDirection { LEFT, RIGHT }

@Composable
private fun ChevronIcon(
    direction: ChevronDirection,
    color: Color,
    contentDescription: String,
    sizeDp: Dp = 20.dp,
) {
    Canvas(
        modifier = Modifier
            .size(sizeDp)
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
internal fun MoodLegend(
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
                        moodOutlineColor(mood, palette.isDark)?.let { outline ->
                            drawCircle(
                                color = outline,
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
