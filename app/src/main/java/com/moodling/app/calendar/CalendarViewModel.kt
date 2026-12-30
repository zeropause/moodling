package com.moodling.app.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.moodling.app.data.MoodRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class CalendarUiState(
    val selectedYear: Int,
    val today: LocalDate,
    val canGoNextYear: Boolean,
    val grid: CalendarYearGrid,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val repository: MoodRepository,
    private val savedStateHandle: SavedStateHandle,
    initialToday: LocalDate = LocalDate.now(),
) : ViewModel() {

    private val todayFlow = MutableStateFlow(initialToday)
    private val selectedYearFlow: StateFlow<Int> =
        savedStateHandle.getStateFlow(KEY_SELECTED_YEAR, initialToday.year)

    val uiState: StateFlow<CalendarUiState> = combine(
        selectedYearFlow,
        todayFlow,
    ) { year, today ->
        year to today
    }.flatMapLatest { (year, today) ->
        val startDate = LocalDate.of(year, 1, 1).toString()
        val endDate = LocalDate.of(year, 12, 31).toString()
        repository.observeRange(startDate, endDate).map { entries ->
            CalendarUiState(
                selectedYear = year,
                today = today,
                canGoNextYear = year < today.year,
                grid = buildCalendarYearGrid(year = year, today = today, entries = entries),
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(
            selectedYear = selectedYearFlow.value,
            today = todayFlow.value,
            canGoNextYear = selectedYearFlow.value < todayFlow.value.year,
            grid = buildCalendarYearGrid(
                year = selectedYearFlow.value,
                today = todayFlow.value,
                entries = emptyList(),
            ),
        ),
    )

    fun previousYear() {
        savedStateHandle[KEY_SELECTED_YEAR] = selectedYearFlow.value - 1
    }

    fun nextYear() {
        if (selectedYearFlow.value < todayFlow.value.year) {
            savedStateHandle[KEY_SELECTED_YEAR] = selectedYearFlow.value + 1
        }
    }

    fun refreshToday(newToday: LocalDate = LocalDate.now()) {
        todayFlow.value = newToday
        if (selectedYearFlow.value > newToday.year) {
            savedStateHandle[KEY_SELECTED_YEAR] = newToday.year
        }
    }

    companion object {
        private const val KEY_SELECTED_YEAR = "selected_year"

        fun factory(repository: MoodRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CalendarViewModel(
                    repository = repository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
