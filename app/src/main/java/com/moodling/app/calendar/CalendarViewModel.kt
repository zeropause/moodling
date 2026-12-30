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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class EditorError {
    SAVE_FAILED,
    DELETE_FAILED,
}

sealed interface PendingEditorAction {
    data object Close : PendingEditorAction
    data class OpenDate(val date: LocalDate) : PendingEditorAction
}

data class DayEditorUiState(
    val date: LocalDate,
    val hasExistingEntry: Boolean,
    val originalMood: Int?,
    val originalDescription: String,
    val draftMood: Int?,
    val draftDescription: String,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val showDeleteConfirm: Boolean = false,
    val pendingAction: PendingEditorAction? = null,
    val error: EditorError? = null,
    val canGoNextDay: Boolean = false,
) {
    val isDirty: Boolean
        get() = !isLoading && (
            draftMood != originalMood ||
                draftDescription.trim() != originalDescription.trim()
            )

    val canSave: Boolean
        get() = draftMood != null && !isSaving && !isLoading
}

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

    private val _editorState = MutableStateFlow(restoreEditorState(initialToday))
    val editorState: StateFlow<DayEditorUiState?> = _editorState.asStateFlow()

    private var openDayJob: Job? = null

    init {
        val restored = _editorState.value
        if (restored != null && restored.isLoading) {
            reloadOmittedDescriptionsFromDb(restored.date)
        }
    }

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
        val currentEditor = _editorState.value
        if (currentEditor != null) {
            _editorState.value = currentEditor.copy(
                canGoNextDay = currentEditor.date.isBefore(newToday),
            )
        }
    }

    fun openDay(date: LocalDate) {
        val today = todayFlow.value
        if (date.isAfter(today)) return

        savedStateHandle[KEY_SELECTED_YEAR] = date.year
        openDayJob?.cancel()
        openDayJob = viewModelScope.launch {
            val entry = repository.getByDate(date.toString())
            val state = DayEditorUiState(
                date = date,
                hasExistingEntry = entry != null,
                originalMood = entry?.mood,
                originalDescription = entry?.description.orEmpty(),
                draftMood = entry?.mood,
                draftDescription = entry?.description.orEmpty(),
                canGoNextDay = date.isBefore(todayFlow.value),
            )
            updateEditorState(state)
        }
    }

    fun selectMood(mood: Int) {
        val current = _editorState.value ?: return
        if (current.isSaving || mood !in 1..6) return
        updateEditorState(current.copy(draftMood = mood, error = null))
    }

    fun updateDescription(text: String) {
        val current = _editorState.value ?: return
        if (current.isSaving || current.isLoading) return
        updateEditorState(current.copy(draftDescription = text, error = null))
    }

    fun requestPreviousDay() {
        val current = _editorState.value ?: return
        requestSwitchDay(current.date.minusDays(1))
    }

    fun requestNextDay() {
        val current = _editorState.value ?: return
        val nextDate = current.date.plusDays(1)
        if (nextDate.isAfter(todayFlow.value)) return
        requestSwitchDay(nextDate)
    }

    private fun requestSwitchDay(target: LocalDate) {
        val current = _editorState.value ?: return
        if (current.isSaving || target.isAfter(todayFlow.value)) return
        if (current.isDirty) {
            _editorState.value = current.copy(pendingAction = PendingEditorAction.OpenDate(target))
        } else {
            openDay(target)
        }
    }

    fun requestCloseEditor() {
        val current = _editorState.value ?: return
        if (current.isSaving) return
        if (current.isDirty) {
            _editorState.value = current.copy(pendingAction = PendingEditorAction.Close)
        } else {
            closeEditorImmediately()
        }
    }

    fun dismissUnsavedDialog() {
        val current = _editorState.value ?: return
        _editorState.value = current.copy(pendingAction = null)
    }

    fun discardAndProceed() {
        val current = _editorState.value ?: return
        val action = current.pendingAction ?: return
        when (action) {
            PendingEditorAction.Close -> closeEditorImmediately()
            is PendingEditorAction.OpenDate -> openDay(action.date)
        }
    }

    fun saveEditor(followPendingAction: Boolean = false) {
        val current = _editorState.value ?: return
        if (current.isSaving || current.isLoading) return
        val mood = current.draftMood ?: return
        val pending = if (followPendingAction) current.pendingAction else null

        _editorState.value = current.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                repository.save(
                    date = current.date.toString(),
                    mood = mood,
                    description = current.draftDescription,
                    today = todayFlow.value,
                )
                when (pending) {
                    is PendingEditorAction.OpenDate -> openDay(pending.date)
                    PendingEditorAction.Close, null -> closeEditorImmediately()
                }
            } catch (_: Exception) {
                val latest = _editorState.value ?: return@launch
                _editorState.value = latest.copy(
                    isSaving = false,
                    pendingAction = null,
                    error = EditorError.SAVE_FAILED,
                )
            }
        }
    }

    fun requestDelete() {
        val current = _editorState.value ?: return
        if (current.isSaving || current.isLoading || !current.hasExistingEntry) return
        _editorState.value = current.copy(showDeleteConfirm = true)
    }

    fun dismissDeleteConfirm() {
        val current = _editorState.value ?: return
        _editorState.value = current.copy(showDeleteConfirm = false)
    }

    fun confirmDelete() {
        val current = _editorState.value ?: return
        if (current.isSaving || current.isLoading || !current.hasExistingEntry) return

        _editorState.value = current.copy(
            isSaving = true,
            showDeleteConfirm = false,
            error = null,
        )
        viewModelScope.launch {
            try {
                repository.deleteByDate(current.date.toString())
                closeEditorImmediately()
            } catch (_: Exception) {
                val latest = _editorState.value ?: return@launch
                _editorState.value = latest.copy(
                    isSaving = false,
                    error = EditorError.DELETE_FAILED,
                )
            }
        }
    }

    private fun closeEditorImmediately() {
        openDayJob?.cancel()
        updateEditorState(null)
    }

    private fun updateEditorState(state: DayEditorUiState?) {
        _editorState.value = state
        persistEditorState(state)
    }

    private fun reloadOmittedDescriptionsFromDb(date: LocalDate) {
        val originalOmitted = savedStateHandle.get<Boolean>(KEY_EDITOR_ORIGINAL_DESC_OMITTED) ?: false
        val draftOmitted = savedStateHandle.get<Boolean>(KEY_EDITOR_DRAFT_DESC_OMITTED) ?: false

        openDayJob?.cancel()
        openDayJob = viewModelScope.launch {
            val entry = repository.getByDate(date.toString())
            val latest = _editorState.value ?: return@launch
            if (latest.date != date) return@launch
            val dbDescription = entry?.description.orEmpty()
            val updated = latest.copy(
                hasExistingEntry = entry != null,
                originalMood = entry?.mood,
                originalDescription = if (originalOmitted) dbDescription else latest.originalDescription,
                draftDescription = if (draftOmitted) dbDescription else latest.draftDescription,
                isLoading = false,
            )
            updateEditorState(updated)
        }
    }

    private fun restoreEditorState(today: LocalDate): DayEditorUiState? {
        val dateStr = savedStateHandle.get<String>(KEY_EDITOR_DATE) ?: return null
        val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return null
        val originalMood = savedStateHandle.get<Int>(KEY_EDITOR_ORIGINAL_MOOD)?.takeIf { it != NO_MOOD }
        val draftMood = savedStateHandle.get<Int>(KEY_EDITOR_DRAFT_MOOD)?.takeIf { it != NO_MOOD }
        val originalOmitted = savedStateHandle.get<Boolean>(KEY_EDITOR_ORIGINAL_DESC_OMITTED) ?: false
        val draftOmitted = savedStateHandle.get<Boolean>(KEY_EDITOR_DRAFT_DESC_OMITTED) ?: false
        return DayEditorUiState(
            date = date,
            hasExistingEntry = savedStateHandle.get<Boolean>(KEY_EDITOR_HAS_EXISTING) ?: false,
            originalMood = originalMood,
            originalDescription = if (originalOmitted) {
                ""
            } else {
                savedStateHandle.get<String>(KEY_EDITOR_ORIGINAL_DESCRIPTION).orEmpty()
            },
            draftMood = draftMood,
            draftDescription = if (draftOmitted) {
                ""
            } else {
                savedStateHandle.get<String>(KEY_EDITOR_DRAFT_DESCRIPTION).orEmpty()
            },
            isLoading = originalOmitted || draftOmitted,
            canGoNextDay = date.isBefore(today),
        )
    }

    private fun persistEditorState(state: DayEditorUiState?) {
        if (state == null) {
            savedStateHandle.remove<String>(KEY_EDITOR_DATE)
            savedStateHandle.remove<Boolean>(KEY_EDITOR_HAS_EXISTING)
            savedStateHandle.remove<Int>(KEY_EDITOR_ORIGINAL_MOOD)
            savedStateHandle.remove<String>(KEY_EDITOR_ORIGINAL_DESCRIPTION)
            savedStateHandle.remove<Boolean>(KEY_EDITOR_ORIGINAL_DESC_OMITTED)
            savedStateHandle.remove<Int>(KEY_EDITOR_DRAFT_MOOD)
            savedStateHandle.remove<String>(KEY_EDITOR_DRAFT_DESCRIPTION)
            savedStateHandle.remove<Boolean>(KEY_EDITOR_DRAFT_DESC_OMITTED)
            return
        }
        savedStateHandle[KEY_EDITOR_DATE] = state.date.toString()
        savedStateHandle[KEY_EDITOR_HAS_EXISTING] = state.hasExistingEntry
        savedStateHandle[KEY_EDITOR_ORIGINAL_MOOD] = state.originalMood ?: NO_MOOD
        savedStateHandle[KEY_EDITOR_DRAFT_MOOD] = state.draftMood ?: NO_MOOD
        if (!state.isLoading) {
            // shortcut: lewati penyimpanan teks > 50.000 karakter ke SavedStateHandle agar tidak melebihi batas transaksi Android, lalu muat ulang dari database saat pulih.
            if (state.originalDescription.length <= MAX_SAVED_STATE_TEXT_LENGTH) {
                savedStateHandle[KEY_EDITOR_ORIGINAL_DESCRIPTION] = state.originalDescription
                savedStateHandle[KEY_EDITOR_ORIGINAL_DESC_OMITTED] = false
            } else {
                savedStateHandle.remove<String>(KEY_EDITOR_ORIGINAL_DESCRIPTION)
                savedStateHandle[KEY_EDITOR_ORIGINAL_DESC_OMITTED] = true
            }
            if (state.draftDescription.length <= MAX_SAVED_STATE_TEXT_LENGTH) {
                savedStateHandle[KEY_EDITOR_DRAFT_DESCRIPTION] = state.draftDescription
                savedStateHandle[KEY_EDITOR_DRAFT_DESC_OMITTED] = false
            } else {
                savedStateHandle.remove<String>(KEY_EDITOR_DRAFT_DESCRIPTION)
                savedStateHandle[KEY_EDITOR_DRAFT_DESC_OMITTED] = true
            }
        }
    }

    companion object {
        private const val KEY_SELECTED_YEAR = "selected_year"
        private const val KEY_EDITOR_DATE = "editor_date"
        private const val KEY_EDITOR_HAS_EXISTING = "editor_has_existing"
        private const val KEY_EDITOR_ORIGINAL_MOOD = "editor_original_mood"
        private const val KEY_EDITOR_ORIGINAL_DESCRIPTION = "editor_original_description"
        private const val KEY_EDITOR_ORIGINAL_DESC_OMITTED = "editor_original_desc_omitted"
        private const val KEY_EDITOR_DRAFT_MOOD = "editor_draft_mood"
        private const val KEY_EDITOR_DRAFT_DESCRIPTION = "editor_draft_description"
        private const val KEY_EDITOR_DRAFT_DESC_OMITTED = "editor_draft_desc_omitted"
        private const val NO_MOOD = -1
        private const val MAX_SAVED_STATE_TEXT_LENGTH = 50_000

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
