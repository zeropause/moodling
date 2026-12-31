package com.moodling.app.goal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodling.app.R
import com.moodling.app.ui.theme.MoodlingTheme
import java.time.LocalDate
import java.util.Locale

private enum class ActiveDatePicker {
    NONE,
    START,
    TARGET,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalFormSheet(
    state: GoalFormUiState,
    onNameChange: (String) -> Unit,
    onStartDateChange: (LocalDate) -> Unit,
    onTargetDateChange: (LocalDate) -> Unit,
    onSave: () -> Unit,
    onRequestClose: () -> Unit,
    onDiscard: () -> Unit,
    onDismissUnsavedDialog: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val latestState by rememberUpdatedState(state)
    val latestOnRequestClose by rememberUpdatedState(onRequestClose)
    var activePicker by remember { mutableStateOf(ActiveDatePicker.NONE) }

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
                latestState.showUnsavedConfirm
            if (value == SheetValue.Hidden && shouldStayOpen) {
                sheetState.show()
            }
        }
    }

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
                Text(
                    text = stringResource(
                        if (state.isEditing) R.string.goal_form_title_edit else R.string.goal_form_title_create,
                    ),
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.goal_form_name_label),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                    ),
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    enabled = !state.isSaving,
                    singleLine = true,
                    isError = state.nameError != null,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.goal_form_name_placeholder),
                            color = palette.textSecondary,
                            fontSize = 14.sp,
                        )
                    },
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.textPrimary,
                        unfocusedBorderColor = palette.emptyDot,
                        errorBorderColor = palette.textPrimary,
                        cursorColor = palette.textPrimary,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )
                if (state.nameError != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = validationErrorText(state.nameError),
                        style = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                DateFieldButton(
                    label = stringResource(R.string.goal_form_start_label),
                    dateText = formatGoalDateLabel(state.startDate),
                    errorText = state.startDateError?.let { validationErrorText(it) },
                    enabled = !state.isSaving,
                    onClick = { activePicker = ActiveDatePicker.START },
                )

                Spacer(modifier = Modifier.height(12.dp))

                DateFieldButton(
                    label = stringResource(R.string.goal_form_target_label),
                    dateText = formatGoalDateLabel(state.targetDate),
                    errorText = state.targetDateError?.let { validationErrorText(it) },
                    enabled = !state.isSaving,
                    onClick = { activePicker = ActiveDatePicker.TARGET },
                )

                if (state.generalError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            when (state.generalError) {
                                GoalError.SAVE_FAILED -> R.string.goal_error_save_failed
                                GoalError.DELETE_FAILED -> R.string.goal_error_delete_failed
                            },
                        ),
                        style = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(
                    onClick = onSave,
                    enabled = !state.isSaving,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.textPrimary,
                        contentColor = palette.background,
                        disabledContainerColor = palette.emptyDot,
                        disabledContentColor = palette.textSecondary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.goal_form_save),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }

    if (activePicker != ActiveDatePicker.NONE) {
        val currentIso = if (activePicker == ActiveDatePicker.START) state.startDate else state.targetDate
        val initialDate = runCatching { LocalDate.parse(currentIso) }.getOrDefault(LocalDate.now())
        val baseContext = LocalContext.current
        val baseConfig = LocalConfiguration.current
        val englishLocale = remember { Locale.US }
        val englishConfig = remember(baseConfig) {
            Configuration(baseConfig).apply {
                setLocale(englishLocale)
                setLayoutDirection(englishLocale)
            }
        }
        val englishContext = remember(baseContext, englishConfig) {
            baseContext.createConfigurationContext(englishConfig)
        }
        val pickerColors = DatePickerDefaults.colors(
            containerColor = palette.background,
            titleContentColor = palette.textSecondary,
            headlineContentColor = palette.textPrimary,
            weekdayContentColor = palette.textSecondary,
            subheadContentColor = palette.textSecondary,
            navigationContentColor = palette.textPrimary,
            yearContentColor = palette.textPrimary,
            currentYearContentColor = palette.textPrimary,
            selectedYearContentColor = palette.background,
            selectedYearContainerColor = palette.textPrimary,
            dayContentColor = palette.textPrimary,
            selectedDayContentColor = palette.background,
            selectedDayContainerColor = palette.textPrimary,
            todayContentColor = palette.textPrimary,
            todayDateBorderColor = palette.textPrimary,
        )

        var selectedDateMillisHolder by remember(activePicker, initialDate) {
            mutableStateOf<Long?>(GoalDateConverter.localDateToUtcMillis(initialDate))
        }

        // Provide the English configuration for rememberDatePickerState, and the English context+configuration
        // only inside the DatePickerDialog content so the Dialog keeps using the Activity context for its window token.
        DatePickerDialog(
            onDismissRequest = { activePicker = ActiveDatePicker.NONE },
            colors = pickerColors,
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = selectedDateMillisHolder
                        if (millis != null) {
                            val selected = GoalDateConverter.utcMillisToLocalDate(millis)
                            if (activePicker == ActiveDatePicker.START) {
                                onStartDateChange(selected)
                            } else {
                                onTargetDateChange(selected)
                            }
                        }
                        activePicker = ActiveDatePicker.NONE
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textPrimary),
                ) {
                    Text(
                        text = stringResource(R.string.goal_form_ok),
                        fontWeight = FontWeight.Medium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { activePicker = ActiveDatePicker.NONE },
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                ) {
                    Text(text = stringResource(R.string.editor_cancel))
                }
            },
        ) {
            CompositionLocalProvider(
                LocalContext provides englishContext,
                LocalConfiguration provides englishConfig,
            ) {
                val pickerState = rememberDatePickerState(
                    initialSelectedDateMillis = GoalDateConverter.localDateToUtcMillis(initialDate),
                )
                LaunchedEffect(pickerState.selectedDateMillis) {
                    selectedDateMillisHolder = pickerState.selectedDateMillis
                }
                val selectedIso = pickerState.selectedDateMillis?.let {
                    GoalDateConverter.utcMillisToLocalDate(it).toString()
                } ?: currentIso

                DatePicker(
                    state = pickerState,
                    colors = pickerColors,
                    showModeToggle = false,
                    title = {
                        Text(
                            text = stringResource(R.string.goal_picker_title),
                            modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                            color = palette.textSecondary,
                            fontSize = 14.sp,
                        )
                    },
                    headline = {
                        Text(
                            text = formatGoalDateLabel(selectedIso),
                            modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
                            color = palette.textPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Normal,
                        )
                    },
                )
            }
        }
    }

    if (state.showUnsavedConfirm) {
        AlertDialog(
            onDismissRequest = onDismissUnsavedDialog,
            containerColor = palette.background,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(R.string.goal_unsaved_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.goal_unsaved_message),
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Button(
                        onClick = onSave,
                        enabled = !state.isSaving,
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
                            text = stringResource(R.string.goal_form_save),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TextButton(
                            onClick = onDiscard,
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
private fun validationErrorText(error: GoalValidationError): String = stringResource(
    when (error) {
        GoalValidationError.NAME_EMPTY -> R.string.goal_error_name_empty
        GoalValidationError.NAME_TOO_LONG -> R.string.goal_error_name_too_long
        GoalValidationError.START_DATE_INVALID -> R.string.goal_error_start_invalid
        GoalValidationError.TARGET_DATE_INVALID -> R.string.goal_error_target_invalid
        GoalValidationError.TARGET_NOT_AFTER_START -> R.string.goal_error_target_not_after_start
        GoalValidationError.RANGE_TOO_LONG -> R.string.goal_error_range_too_long
    },
)

@Composable
private fun DateFieldButton(
    label: String,
    dateText: String,
    errorText: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = MoodlingTheme.palette

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = TextStyle(
                color = palette.textSecondary,
                fontSize = 13.sp,
            ),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .border(
                    width = 1.dp,
                    color = if (errorText != null) palette.textPrimary else palette.emptyDot,
                    shape = RoundedCornerShape(8.dp),
                )
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = dateText,
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
        if (errorText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorText,
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}
