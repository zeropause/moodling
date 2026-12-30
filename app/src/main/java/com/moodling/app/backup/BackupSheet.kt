package com.moodling.app.backup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodling.app.R
import com.moodling.app.goal.GoalValidationError
import com.moodling.app.ui.theme.MoodlingTheme

@Composable
private fun formatBackupError(message: BackupMessage.ImportError): String {
    val args = message.formatArgs
    return when (message.error) {
        BackupError.INVALID_JSON -> stringResource(R.string.backup_error_invalid_json)
        BackupError.MALFORMED_UTF8 -> stringResource(R.string.backup_error_malformed_utf8)
        BackupError.FILE_TOO_LARGE -> stringResource(R.string.backup_error_file_too_large)
        BackupError.READ_FAILED -> stringResource(R.string.backup_error_read_failed)
        BackupError.IMPORT_FAILED -> stringResource(R.string.backup_error_import_failed)
        BackupError.UNKNOWN_APP -> stringResource(R.string.backup_error_unknown_app)
        BackupError.UNSUPPORTED_VERSION -> stringResource(
            R.string.backup_error_unsupported_version,
            args.getOrElse(0) { "" },
        )
        BackupError.INVALID_EXPORTED_AT -> stringResource(R.string.backup_error_invalid_exported_at)
        BackupError.MISSING_ENTRIES -> stringResource(R.string.backup_error_missing_entries)
        BackupError.MISSING_GOALS -> stringResource(R.string.backup_error_missing_goals)
        BackupError.ENTRY_NOT_OBJECT -> stringResource(
            R.string.backup_error_entry_not_object,
            args.getOrElse(0) { "" },
        )
        BackupError.ENTRY_DATE_TYPE -> stringResource(
            R.string.backup_error_entry_date_type,
            args.getOrElse(0) { "" },
        )
        BackupError.ENTRY_MOOD_TYPE -> stringResource(
            R.string.backup_error_entry_mood_type,
            args.getOrElse(0) { "" },
            args.getOrElse(1) { "" },
        )
        BackupError.ENTRY_DESCRIPTION_TYPE -> stringResource(
            R.string.backup_error_entry_description_type,
            args.getOrElse(0) { "" },
            args.getOrElse(1) { "" },
        )
        BackupError.ENTRY_DESCRIPTION_TOO_LONG -> stringResource(
            R.string.backup_error_entry_description_too_long,
            args.getOrElse(0) { "" },
            args.getOrElse(1) { "" },
        )
        BackupError.ENTRY_UPDATED_AT_INVALID -> stringResource(
            R.string.backup_error_entry_updated_at_invalid,
            args.getOrElse(0) { "" },
            args.getOrElse(1) { "" },
        )
        BackupError.ENTRY_DUPLICATE_DATE -> stringResource(
            R.string.backup_error_entry_duplicate_date,
            args.getOrElse(0) { "" },
            args.getOrElse(1) { "" },
        )
        BackupError.ENTRY_INVALID -> stringResource(
            R.string.backup_error_entry_invalid,
            args.getOrElse(0) { "" },
            args.getOrElse(1) { "" },
        )
        BackupError.GOAL_NOT_OBJECT -> stringResource(
            R.string.backup_error_goal_not_object,
            args.getOrElse(0) { "" },
        )
        BackupError.GOAL_FIELD_TYPE -> stringResource(
            R.string.backup_error_goal_field_type,
            args.getOrElse(0) { "" },
        )
        BackupError.GOAL_INVALID -> {
            val detail = when (message.goalError) {
                GoalValidationError.NAME_EMPTY -> stringResource(R.string.goal_error_name_empty)
                GoalValidationError.NAME_TOO_LONG -> stringResource(R.string.goal_error_name_too_long)
                GoalValidationError.START_DATE_INVALID -> stringResource(R.string.goal_error_start_invalid)
                GoalValidationError.TARGET_DATE_INVALID -> stringResource(R.string.goal_error_target_invalid)
                GoalValidationError.TARGET_NOT_AFTER_START -> stringResource(R.string.goal_error_target_not_after_start)
                GoalValidationError.RANGE_TOO_LONG -> stringResource(R.string.goal_error_range_too_long)
                null -> ""
            }
            stringResource(
                R.string.backup_error_goal_invalid,
                args.getOrElse(0) { "" },
                detail,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupSheet(
    state: BackupUiState,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismissImportConfirm: () -> Unit,
) {
    val palette = MoodlingTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        containerColor = palette.background,
        contentColor = palette.textPrimary,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.45f),
    ) {
        BackHandler(enabled = true) { onDismiss() }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.backup_title),
                modifier = Modifier.semantics { heading() },
                style = TextStyle(
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onExportClick,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.textPrimary,
                        contentColor = palette.background,
                        disabledContainerColor = palette.emptyDot,
                        disabledContentColor = palette.textSecondary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.backup_export_button),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = stringResource(R.string.backup_export_description),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onImportClick,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary,
                        disabledContentColor = palette.textSecondary,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.backup_import_button),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = stringResource(R.string.backup_import_description),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                    ),
                )
            }

            if (state.isBusy) {
                Text(
                    text = stringResource(R.string.backup_working),
                    style = TextStyle(
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                    ),
                )
            }

            state.message?.let { message ->
                val text = when (message) {
                    BackupMessage.ExportSuccess -> stringResource(R.string.backup_export_success)
                    BackupMessage.ExportError -> stringResource(R.string.backup_export_error)
                    is BackupMessage.ImportSuccess -> stringResource(
                        R.string.backup_import_success,
                        message.preview.newEntriesCount,
                        message.preview.overwriteEntriesCount,
                        message.preview.newGoalsCount,
                    )
                    is BackupMessage.ImportError -> formatBackupError(message)
                }
                Text(
                    text = text,
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }

    val pending = state.pendingImport
    if (pending != null) {
        AlertDialog(
            onDismissRequest = onDismissImportConfirm,
            containerColor = palette.background,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = stringResource(R.string.backup_import_confirm_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.backup_import_confirm_message,
                        pending.preview.newEntriesCount,
                        pending.preview.overwriteEntriesCount,
                        pending.preview.newGoalsCount,
                    ),
                    fontSize = 14.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmImport,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textPrimary),
                ) {
                    Text(
                        text = stringResource(R.string.backup_import_confirm_action),
                        fontWeight = FontWeight.Medium,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissImportConfirm,
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                ) {
                    Text(text = stringResource(R.string.editor_cancel))
                }
            },
        )
    }
}
