package com.moodling.app.calendar

import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.moodling.app.ui.theme.MoodlingTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DayEditorSheetTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pressing_back_with_dirty_draft_then_keep_writing_keeps_sheet_visible() {
        var editorState by mutableStateOf<DayEditorUiState?>(
            DayEditorUiState(
                date = LocalDate.of(2025, 6, 10),
                hasExistingEntry = false,
                originalMood = null,
                originalDescription = "",
                draftMood = 4,
                draftDescription = "Unsaved draft",
                canGoNextDay = true,
            )
        )

        composeRule.setContent {
            MoodlingTheme {
                val current = editorState
                if (current != null) {
                    DayEditorSheet(
                        state = current,
                        onSelectMood = { mood ->
                            editorState = editorState?.copy(draftMood = mood)
                        },
                        onDescriptionChange = { text ->
                            editorState = editorState?.copy(draftDescription = text)
                        },
                        onPreviousDay = {},
                        onNextDay = {},
                        onSave = {},
                        onRequestClose = {
                            val state = editorState ?: return@DayEditorSheet
                            if (state.isDirty) {
                                editorState = state.copy(pendingAction = PendingEditorAction.Close)
                            } else {
                                editorState = null
                            }
                        },
                        onRequestDelete = {},
                        onDismissDeleteConfirm = {},
                        onConfirmDelete = {},
                        onSaveAndProceed = {},
                        onDiscardAndProceed = { editorState = null },
                        onDismissUnsavedDialog = {
                            editorState = editorState?.copy(pendingAction = null)
                        },
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Unsaved draft").assertIsDisplayed()

        composeRule.runOnUiThread {
            val latestDialog = ShadowDialog.getLatestDialog()
            if (latestDialog is ComponentDialog) {
                latestDialog.onBackPressedDispatcher.onBackPressed()
            } else {
                composeRule.activity.onBackPressedDispatcher.onBackPressed()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Unsaved changes").assertIsDisplayed()
        composeRule.onNodeWithText("Keep writing").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Unsaved changes").assertDoesNotExist()
        composeRule.onNodeWithText("Unsaved draft").assertIsDisplayed()
        composeRule.onNodeWithText("Save").assertIsDisplayed()
    }
}
