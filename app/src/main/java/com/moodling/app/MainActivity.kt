package com.moodling.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.moodling.app.calendar.CalendarScreen
import com.moodling.app.calendar.CalendarViewModel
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
                CalendarScreen(
                    state = state,
                    onPreviousYear = calendarViewModel::previousYear,
                    onNextYear = calendarViewModel::nextYear,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        calendarViewModel.refreshToday()
    }
}
