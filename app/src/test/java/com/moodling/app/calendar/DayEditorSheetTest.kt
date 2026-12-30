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
    fun tekan_kembali_dengan_draf_kotor_lalu_lanjut_menulis_sheet_tetap_terlihat() {
        var editorState by mutableStateOf<DayEditorUiState?>(
            DayEditorUiState(
                date = LocalDate.of(2025, 6, 10),
                hasExistingEntry = false,
                originalMood = null,
                originalDescription = "",
                draftMood = 4,
                draftDescription = "Draf belum disimpan",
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
        composeRule.onNodeWithText("Draf belum disimpan").assertIsDisplayed()

        composeRule.runOnUiThread {
            val latestDialog = ShadowDialog.getLatestDialog()
            if (latestDialog is ComponentDialog) {
                latestDialog.onBackPressedDispatcher.onBackPressed()
            } else {
                composeRule.activity.onBackPressedDispatcher.onBackPressed()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Perubahan belum disimpan").assertIsDisplayed()
        composeRule.onNodeWithText("Lanjut menulis").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Perubahan belum disimpan").assertDoesNotExist()
        composeRule.onNodeWithText("Draf belum disimpan").assertIsDisplayed()
        composeRule.onNodeWithText("Simpan").assertIsDisplayed()
    }
}
