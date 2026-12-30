package com.moodling.app.story

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodling.app.R
import com.moodling.app.data.MoodEntry
import com.moodling.app.ui.theme.MoodlingTheme
import com.moodling.app.ui.theme.moodColor
import com.moodling.app.ui.theme.moodOutlineColor
import java.time.LocalDate

@Composable
fun StoryScreen(
    groups: List<StoryMonthGroup>,
    onEntryClick: (LocalDate) -> Unit,
    onOpenBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MoodlingTheme.palette
    val monthNames = stringArrayResource(R.array.month_names)
    val dayOfWeekNames = stringArrayResource(R.array.day_of_week_names)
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.story_title),
                modifier = Modifier.semantics { heading() },
                style = TextStyle(
                    color = palette.textPrimary,
                    fontFamily = FontFamily.Serif,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
            TextButton(
                onClick = onOpenBackup,
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
            ) {
                Text(
                    text = stringResource(R.string.story_backup_button),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (groups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.story_empty_message),
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                groups.forEach { group ->
                    item(key = "header-${group.yearMonth}") {
                        val headerText = "${monthNames[group.yearMonth.monthValue - 1]} ${group.yearMonth.year}"
                        Text(
                            text = headerText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 8.dp)
                                .semantics { heading() },
                            style = TextStyle(
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                    items(
                        items = group.entries,
                        key = { it.date },
                    ) { entry ->
                        StoryRow(
                            entry = entry,
                            dayOfWeekNames = dayOfWeekNames,
                            monthNames = monthNames,
                            moodLabels = moodLabels,
                            onClick = { onEntryClick(LocalDate.parse(entry.date)) },
                        )
                        HorizontalDivider(color = palette.emptyDot, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryRow(
    entry: MoodEntry,
    dayOfWeekNames: Array<String>,
    monthNames: Array<String>,
    moodLabels: Array<String>,
    onClick: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val date = LocalDate.parse(entry.date)
    val dayName = dayOfWeekNames[date.dayOfWeek.value - 1]
    val monthName = monthNames[date.monthValue - 1]
    val dateText = "$dayName, ${date.dayOfMonth} $monthName ${date.year}"
    val moodIndex = (entry.mood - 1).coerceIn(0, moodLabels.lastIndex)
    val moodText = "${entry.mood} · ${moodLabels[moodIndex]}"
    val openLabel = stringResource(R.string.day_action_open)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = openLabel,
                onClick = onClick,
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Canvas(
            modifier = Modifier
                .padding(top = 4.dp)
                .size(14.dp),
        ) {
            val radius = size.minDimension / 2f
            val fill = moodColor(entry.mood)
            drawCircle(color = fill, radius = radius)
            moodOutlineColor(entry.mood, palette.isDark)?.let { outline ->
                drawCircle(
                    color = outline,
                    radius = radius - 0.5.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
            drawCircle(color = palette.background, radius = radius * 0.36f)
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dateText,
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = moodText,
                style = TextStyle(
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.description,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                ),
            )
        }
    }
}
