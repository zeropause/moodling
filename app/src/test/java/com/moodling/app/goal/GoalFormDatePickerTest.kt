package com.moodling.app.goal

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.moodling.app.ui.theme.MoodlingTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "in-rID-w412dp-h915dp")
class GoalFormDatePickerTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun date_picker_is_always_in_english_even_on_an_indonesian_phone() {
        val state = GoalFormUiState(
            editingGoalId = null,
            originalName = "",
            originalStartDate = "2027-01-15",
            originalTargetDate = "2027-02-15",
            name = "Test",
            startDate = "2027-01-15",
            targetDate = "2027-02-15",
        )

        composeRule.setContent {
            MoodlingTheme {
                GoalFormSheet(
                    state = state,
                    onNameChange = {},
                    onStartDateChange = {},
                    onTargetDateChange = {},
                    onSave = {},
                    onRequestClose = {},
                    onDiscard = {},
                    onDismissUnsavedDialog = {},
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("15 January 2027").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        val allTexts = composeRule
            .onAllNodes(androidx.compose.ui.test.hasText("", substring = true))
            .fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty() }
            .map { it.text }
        org.junit.Assert.assertTrue("Texts found: $allTexts", allTexts.contains("Select date"))
        org.junit.Assert.assertTrue("Texts found: $allTexts", allTexts.contains("January 2027"))
        org.junit.Assert.assertFalse("Texts found: $allTexts", allTexts.contains("Pilih tanggal"))
        org.junit.Assert.assertFalse("Texts found: $allTexts", allTexts.contains("Januari 2027"))
    }
}
