package com.moodling.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.moodling.app.calendar.CalendarScreen
import com.moodling.app.calendar.CalendarViewMode
import com.moodling.app.calendar.CalendarViewModel
import com.moodling.app.calendar.DayEditorSheet
import com.moodling.app.data.MoodRepository
import com.moodling.app.data.MoodlingDatabase
import com.moodling.app.ui.theme.MoodlingTheme

class MainActivity : ComponentActivity() {

    private val calendarViewModel: CalendarViewModel by viewModels {
        val database = MoodlingDatabase.getInstance(applicationContext)
        CalendarViewModel.factory(MoodRepository(database.moodEntryDao()))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MoodlingTheme {
                val state by calendarViewModel.uiState.collectAsState()
                val editorState by calendarViewModel.editorState.collectAsState()

                BackHandler(
                    enabled = editorState == null && state.viewMode == CalendarViewMode.MONTH,
                ) {
                    calendarViewModel.handleBack()
                }

                CalendarScreen(
                    state = state,
                    onPreviousYear = calendarViewModel::previousYear,
                    onNextYear = calendarViewModel::nextYear,
                    onMonthClick = calendarViewModel::openMonth,
                    onBackToYear = calendarViewModel::backToYear,
                    onPreviousMonth = calendarViewModel::previousMonth,
                    onNextMonth = calendarViewModel::nextMonth,
                    onDayClick = calendarViewModel::openDay,
                )

                val currentEditor = editorState
                if (currentEditor != null) {
                    DayEditorSheet(
                        state = currentEditor,
                        onSelectMood = calendarViewModel::selectMood,
                        onDescriptionChange = calendarViewModel::updateDescription,
                        onPreviousDay = calendarViewModel::requestPreviousDay,
                        onNextDay = calendarViewModel::requestNextDay,
                        onSave = { calendarViewModel.saveEditor(followPendingAction = false) },
                        onRequestClose = calendarViewModel::requestCloseEditor,
                        onRequestDelete = calendarViewModel::requestDelete,
                        onDismissDeleteConfirm = calendarViewModel::dismissDeleteConfirm,
                        onConfirmDelete = calendarViewModel::confirmDelete,
                        onSaveAndProceed = { calendarViewModel.saveEditor(followPendingAction = true) },
                        onDiscardAndProceed = calendarViewModel::discardAndProceed,
                        onDismissUnsavedDialog = calendarViewModel::dismissUnsavedDialog,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        calendarViewModel.refreshToday()
    }
}
