package com.moodling.app.calendar

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodling.app.R
import com.moodling.app.ui.theme.MoodlingTheme
import com.moodling.app.ui.theme.contrastTextColor
import com.moodling.app.ui.theme.moodColor
import com.moodling.app.ui.theme.moodOutlineColor
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayEditorSheet(
    state: DayEditorUiState,
    onSelectMood: (Int) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onSave: () -> Unit,
    onRequestClose: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDeleteConfirm: () -> Unit,
    onConfirmDelete: () -> Unit,
    onSaveAndProceed: () -> Unit,
    onDiscardAndProceed: () -> Unit,
    onDismissUnsavedDialog: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val latestState by rememberUpdatedState(state)
    val latestOnRequestClose by rememberUpdatedState(onRequestClose)

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden) {
                if (latestState.isDirty || latestState.isSaving) {
                    latestOnRequestClose()
                    false
                } else {
                    latestOnRequestClose()
                    true
                }
            } else {
                true
            }
        },
    )

    LaunchedEffect(sheetState) {
        snapshotFlow { sheetState.currentValue }.collect { value ->
            val shouldStayOpen = latestState.isDirty ||
                latestState.isSaving ||
                latestState.pendingAction != null
            if (value == SheetValue.Hidden && shouldStayOpen) {
                sheetState.show()
            }
        }
    }

    val dayOfWeekNames = stringArrayResource(R.array.day_of_week_names)
    val monthNames = stringArrayResource(R.array.month_names)
    val moodLabels = arrayOf(
        stringResource(R.string.mood_1_label),
        stringResource(R.string.mood_2_label),
        stringResource(R.string.mood_3_label),
        stringResource(R.string.mood_4_label),
        stringResource(R.string.mood_5_label),
        stringResource(R.string.mood_6_label),
    )

    val formattedDate = formatIndonesianDate(
        date = state.date,
        dayOfWeekNames = dayOfWeekNames,
        monthNames = monthNames,
    )

    ModalBottomSheet(
        onDismissRequest = onRequestClose,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        containerColor = palette.background,
        contentColor = palette.textPrimary,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.45f),
    ) {
        BackHandler(enabled = true) {
            latestOnRequestClose()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                DayHeaderRow(
                    dateText = formattedDate,
                    canGoNextDay = state.canGoNextDay && !state.isSaving,
                    canGoPreviousDay = !state.isSaving,
                    onPreviousDay = onPreviousDay,
                    onNextDay = onNextDay,
                )

                Spacer(modifier = Modifier.height(16.dp))

                MoodSelectorRow(
                    selectedMood = state.draftMood,
                    moodLabels = moodLabels,
                    enabled = !state.isSaving,
                    onSelectMood = onSelectMood,
                )

                Spacer(modifier = Modifier.height(8.dp))

                val statusText = state.draftMood?.let { mood ->
                    "$mood · ${moodLabels[mood - 1]}"
                } ?: stringResource(R.string.editor_pick_mood_hint)

                Text(
                    text = statusText,
                    style = TextStyle(
                        color = if (state.draftMood != null) palette.textPrimary else palette.textSecondary,
                        fontSize = 14.sp,
                        fontWeight = if (state.draftMood != null) FontWeight.Medium else FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                    ),
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = state.draftDescription,
                    onValueChange = onDescriptionChange,
                    enabled = !state.isSaving && !state.isLoading,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.editor_description_placeholder),
                            color = palette.textSecondary,
                            fontSize = 14.sp,
                        )
                    },
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.textPrimary,
                        unfocusedBorderColor = palette.emptyDot,
                        cursorColor = palette.textPrimary,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )
            }

            if (state.error != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val errorRes = when (state.error) {
                    EditorError.SAVE_FAILED -> R.string.editor_save_error
                    EditorError.DELETE_FAILED -> R.string.editor_delete_error
                }
                Text(
                    text = stringResource(errorRes),
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (state.hasExistingEntry) {
                    TextButton(
                        onClick = onRequestDelete,
                        enabled = !state.isSaving && !state.isLoading,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = palette.textSecondary,
                            disabledContentColor = palette.textSecondary.copy(alpha = 0.35f),
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_delete),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(1.dp))
                }

                Button(
                    onClick = onSave,
                    enabled = state.canSave,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.textPrimary,
                        contentColor = palette.background,
                        disabledContainerColor = palette.emptyDot,
                        disabledContentColor = palette.textSecondary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.editor_save),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }

    if (state.showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = onDismissDeleteConfirm,
            containerColor = palette.background,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(R.string.editor_delete_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.editor_delete_message),
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textPrimary),
                ) {
                    Text(
                        text = stringResource(R.string.editor_delete),
                        fontWeight = FontWeight.Medium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDeleteConfirm,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                ) {
                    Text(text = stringResource(R.string.editor_cancel))
                }
            },
        )
    }

    if (state.pendingAction != null) {
        AlertDialog(
            onDismissRequest = onDismissUnsavedDialog,
            containerColor = palette.background,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(R.string.editor_unsaved_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.editor_unsaved_message),
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Button(
                        onClick = onSaveAndProceed,
                        enabled = state.canSave,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.textPrimary,
                            contentColor = palette.background,
                            disabledContainerColor = palette.emptyDot,
                            disabledContentColor = palette.textSecondary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_save),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = onDiscardAndProceed,
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                        ) {
                            Text(text = stringResource(R.string.editor_unsaved_discard))
                        }
                        TextButton(
                            onClick = onDismissUnsavedDialog,
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.textPrimary),
                        ) {
                            Text(
                                text = stringResource(R.string.editor_unsaved_keep_writing),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun DayHeaderRow(
    dateText: String,
    canGoPreviousDay: Boolean,
    canGoNextDay: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val prevDesc = stringResource(R.string.editor_previous_day)
    val nextDesc = stringResource(R.string.editor_next_day)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = dateText,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
        )

        Row(
            modifier = Modifier.offset(x = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onPreviousDay,
                enabled = canGoPreviousDay,
                modifier = Modifier.size(48.dp),
            ) {
                EditorChevron(
                    isLeft = true,
                    color = if (canGoPreviousDay) {
                        palette.textPrimary
                    } else {
                        palette.textSecondary.copy(alpha = 0.35f)
                    },
                    contentDescription = prevDesc,
                )
            }
            IconButton(
                onClick = onNextDay,
                enabled = canGoNextDay,
                modifier = Modifier.size(48.dp),
            ) {
                EditorChevron(
                    isLeft = false,
                    color = if (canGoNextDay) {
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
private fun EditorChevron(
    isLeft: Boolean,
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
            if (isLeft) {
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
private fun MoodSelectorRow(
    selectedMood: Int?,
    moodLabels: Array<String>,
    enabled: Boolean,
    onSelectMood: (Int) -> Unit,
) {
    val palette = MoodlingTheme.palette

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (mood in 1..6) {
            val isSelected = selectedMood == mood
            val bgColor = moodColor(mood)
            val fgColor = contrastTextColor(bgColor)
            val optionDesc = stringResource(
                R.string.editor_mood_option_description,
                mood,
                moodLabels[mood - 1],
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .selectable(
                        selected = isSelected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelectMood(mood) },
                    )
                    .semantics { contentDescription = optionDesc },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(48.dp)) {
                    val center = center
                    val dotRadius = 19.dp.toPx()
                    drawCircle(
                        color = bgColor,
                        radius = dotRadius,
                        center = center,
                    )
                    if (!isSelected) {
                        moodOutlineColor(mood, palette.isDark)?.let { outline ->
                            drawCircle(
                                color = outline,
                                radius = dotRadius,
                                center = center,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                    }
                    if (isSelected) {
                        drawCircle(
                            color = palette.textPrimary,
                            radius = 22.5.dp.toPx(),
                            center = center,
                            style = Stroke(width = 1.75.dp.toPx()),
                        )
                    }
                }
                Text(
                    text = mood.toString(),
                    style = TextStyle(
                        color = fgColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                )
            }
        }
    }
}

private fun formatIndonesianDate(
    date: LocalDate,
    dayOfWeekNames: Array<String>,
    monthNames: Array<String>,
): String {
    val dayName = dayOfWeekNames[date.dayOfWeek.value - 1]
    val monthName = monthNames[date.monthValue - 1]
    return "$dayName, ${date.dayOfMonth} $monthName ${date.year}"
}
