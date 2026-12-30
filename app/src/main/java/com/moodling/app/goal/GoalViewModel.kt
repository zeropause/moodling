package com.moodling.app.goal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.moodling.app.calendar.DayCell
import com.moodling.app.data.MoodRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class AppTab {
    CALENDAR,
    GOAL,
    STORY,
}

data class GoalDetailUiState(
    val goal: GoalEntity,
    val startDate: LocalDate,
    val targetDate: LocalDate,
    val today: LocalDate,
    val progress: GoalProgress,
    val cells: List<DayCell>,
    val initialScrollIndex: Int,
)

enum class GoalError {
    SAVE_FAILED,
    DELETE_FAILED,
}

data class GoalFormUiState(
    val editingGoalId: Long?,
    val originalName: String,
    val originalStartDate: String,
    val originalTargetDate: String,
    val name: String,
    val startDate: String,
    val targetDate: String,
    val nameError: GoalValidationError? = null,
    val startDateError: GoalValidationError? = null,
    val targetDateError: GoalValidationError? = null,
    val generalError: GoalError? = null,
    val isSaving: Boolean = false,
    val showUnsavedConfirm: Boolean = false,
) {
    val isEditing: Boolean get() = editingGoalId != null

    val isDirty: Boolean
        get() = name.trim() != originalName.trim() ||
            startDate != originalStartDate ||
            targetDate != originalTargetDate
}

@OptIn(ExperimentalCoroutinesApi::class)
class GoalViewModel(
    private val goalRepository: GoalRepository,
    private val moodRepository: MoodRepository,
    private val savedStateHandle: SavedStateHandle,
    initialToday: LocalDate = LocalDate.now(),
) : ViewModel() {

    private val todayFlow = MutableStateFlow(initialToday)

    private val selectedGoalIdFlow: StateFlow<Long?> =
        savedStateHandle.getStateFlow(KEY_SELECTED_GOAL_ID, NO_ID)
            .map { id -> id.takeIf { it != NO_ID } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = savedStateHandle.get<Long>(KEY_SELECTED_GOAL_ID)?.takeIf { it != NO_ID },
            )

    private val _formState = MutableStateFlow(restoreFormState())
    val formState: StateFlow<GoalFormUiState?> = _formState.asStateFlow()

    private val _deleteConfirmGoal = MutableStateFlow<GoalEntity?>(null)
    val deleteConfirmGoal: StateFlow<GoalEntity?> = _deleteConfirmGoal.asStateFlow()

    private val _deleteError = MutableStateFlow<GoalError?>(null)
    val deleteError: StateFlow<GoalError?> = _deleteError.asStateFlow()

    val goals: StateFlow<List<GoalListItem>> = combine(
        goalRepository.observeAll(),
        todayFlow,
    ) { list, today ->
        sortGoalItems(list, today)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val selectedGoalDetail: StateFlow<GoalDetailUiState?> = combine(
        selectedGoalIdFlow,
        goalRepository.observeAll(),
        todayFlow,
    ) { selectedId, allGoals, today ->
        val goal = selectedId?.let { id -> allGoals.firstOrNull { it.id == id } }
        goal?.let { it to today }
    }.flatMapLatest { pair ->
        if (pair == null) {
            flowOf(null)
        } else {
            val (goal, today) = pair
            val start = LocalDate.parse(goal.startDate)
            val target = LocalDate.parse(goal.targetDate)
            moodRepository.observeRange(goal.startDate, goal.targetDate).map { entries ->
                GoalDetailUiState(
                    goal = goal,
                    startDate = start,
                    targetDate = target,
                    today = today,
                    progress = calculateGoalProgress(start, target, today),
                    cells = buildGoalDayCells(start, target, today, entries),
                    initialScrollIndex = goalScrollTargetIndex(start, target, today),
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun refreshToday(newToday: LocalDate = LocalDate.now()) {
        todayFlow.value = newToday
    }

    fun openGoal(goalId: Long) {
        _deleteError.value = null
        savedStateHandle[KEY_SELECTED_GOAL_ID] = goalId
    }

    fun closeGoalDetail() {
        _deleteError.value = null
        savedStateHandle[KEY_SELECTED_GOAL_ID] = NO_ID
    }

    fun openCreateForm() {
        val defaultStart = todayFlow.value
        val defaultTarget = defaultStart.plusDays(30)
        val state = GoalFormUiState(
            editingGoalId = null,
            originalName = "",
            originalStartDate = defaultStart.toString(),
            originalTargetDate = defaultTarget.toString(),
            name = "",
            startDate = defaultStart.toString(),
            targetDate = defaultTarget.toString(),
        )
        updateFormState(state)
    }

    fun openEditForm(goal: GoalEntity) {
        val state = GoalFormUiState(
            editingGoalId = goal.id,
            originalName = goal.name,
            originalStartDate = goal.startDate,
            originalTargetDate = goal.targetDate,
            name = goal.name,
            startDate = goal.startDate,
            targetDate = goal.targetDate,
        )
        updateFormState(state)
    }

    fun updateName(name: String) {
        val current = _formState.value ?: return
        if (current.isSaving) return
        updateFormState(current.copy(name = name, nameError = null, generalError = null))
    }

    fun updateStartDate(date: LocalDate) {
        val current = _formState.value ?: return
        if (current.isSaving) return
        updateFormState(
            current.copy(
                startDate = date.toString(),
                startDateError = null,
                targetDateError = null,
                generalError = null,
            ),
        )
    }

    fun updateTargetDate(date: LocalDate) {
        val current = _formState.value ?: return
        if (current.isSaving) return
        updateFormState(
            current.copy(
                targetDate = date.toString(),
                targetDateError = null,
                generalError = null,
            ),
        )
    }

    fun requestCloseForm() {
        val current = _formState.value ?: return
        if (current.isSaving) return
        if (current.isDirty) {
            _formState.value = current.copy(showUnsavedConfirm = true)
        } else {
            updateFormState(null)
        }
    }

    fun dismissUnsavedDialog() {
        val current = _formState.value ?: return
        _formState.value = current.copy(showUnsavedConfirm = false)
    }

    fun discardForm() {
        updateFormState(null)
    }

    fun saveForm() {
        val current = _formState.value ?: return
        if (current.isSaving) return

        val validated = try {
            GoalValidator.validate(current.name, current.startDate, current.targetDate)
        } catch (e: GoalValidationException) {
            val updated = when (e.field) {
                GoalValidationField.NAME -> current.copy(nameError = e.error, showUnsavedConfirm = false)
                GoalValidationField.START_DATE -> current.copy(startDateError = e.error, showUnsavedConfirm = false)
                GoalValidationField.TARGET_DATE -> current.copy(targetDateError = e.error, showUnsavedConfirm = false)
            }
            _formState.value = updated
            return
        }

        _formState.value = current.copy(
            isSaving = true,
            nameError = null,
            startDateError = null,
            targetDateError = null,
            generalError = null,
            showUnsavedConfirm = false,
        )

        viewModelScope.launch {
            try {
                if (current.editingGoalId == null) {
                    goalRepository.create(
                        name = validated.name,
                        startDate = validated.startDate.toString(),
                        targetDate = validated.targetDate.toString(),
                    )
                } else {
                    goalRepository.update(
                        id = current.editingGoalId,
                        name = validated.name,
                        startDate = validated.startDate.toString(),
                        targetDate = validated.targetDate.toString(),
                    )
                }
                updateFormState(null)
            } catch (_: Exception) {
                val latest = _formState.value ?: return@launch
                _formState.value = latest.copy(
                    isSaving = false,
                    generalError = GoalError.SAVE_FAILED,
                )
            }
        }
    }

    fun requestDeleteGoal(goal: GoalEntity) {
        _deleteConfirmGoal.value = goal
    }

    fun dismissDeleteGoal() {
        _deleteConfirmGoal.value = null
    }

    fun confirmDeleteGoal() {
        val goal = _deleteConfirmGoal.value ?: return
        _deleteConfirmGoal.value = null
        _deleteError.value = null
        viewModelScope.launch {
            try {
                goalRepository.deleteById(goal.id)
                if (selectedGoalIdFlow.value == goal.id) {
                    savedStateHandle[KEY_SELECTED_GOAL_ID] = NO_ID
                }
            } catch (_: Exception) {
                _deleteError.value = GoalError.DELETE_FAILED
            }
        }
    }

    private fun updateFormState(state: GoalFormUiState?) {
        _formState.value = state
        if (state == null) {
            savedStateHandle.remove<Boolean>(KEY_FORM_OPEN)
            savedStateHandle.remove<Long>(KEY_FORM_EDITING_ID)
            savedStateHandle.remove<String>(KEY_FORM_ORIG_NAME)
            savedStateHandle.remove<String>(KEY_FORM_ORIG_START)
            savedStateHandle.remove<String>(KEY_FORM_ORIG_TARGET)
            savedStateHandle.remove<String>(KEY_FORM_NAME)
            savedStateHandle.remove<String>(KEY_FORM_START)
            savedStateHandle.remove<String>(KEY_FORM_TARGET)
            return
        }
        savedStateHandle[KEY_FORM_OPEN] = true
        savedStateHandle[KEY_FORM_EDITING_ID] = state.editingGoalId ?: NO_ID
        savedStateHandle[KEY_FORM_ORIG_NAME] = state.originalName
        savedStateHandle[KEY_FORM_ORIG_START] = state.originalStartDate
        savedStateHandle[KEY_FORM_ORIG_TARGET] = state.originalTargetDate
        savedStateHandle[KEY_FORM_NAME] = state.name
        savedStateHandle[KEY_FORM_START] = state.startDate
        savedStateHandle[KEY_FORM_TARGET] = state.targetDate
    }

    private fun restoreFormState(): GoalFormUiState? {
        if (savedStateHandle.get<Boolean>(KEY_FORM_OPEN) != true) return null
        val editingId = savedStateHandle.get<Long>(KEY_FORM_EDITING_ID)?.takeIf { it != NO_ID }
        return GoalFormUiState(
            editingGoalId = editingId,
            originalName = savedStateHandle.get<String>(KEY_FORM_ORIG_NAME).orEmpty(),
            originalStartDate = savedStateHandle.get<String>(KEY_FORM_ORIG_START).orEmpty(),
            originalTargetDate = savedStateHandle.get<String>(KEY_FORM_ORIG_TARGET).orEmpty(),
            name = savedStateHandle.get<String>(KEY_FORM_NAME).orEmpty(),
            startDate = savedStateHandle.get<String>(KEY_FORM_START).orEmpty(),
            targetDate = savedStateHandle.get<String>(KEY_FORM_TARGET).orEmpty(),
        )
    }

    companion object {
        private const val NO_ID = -1L
        private const val KEY_SELECTED_GOAL_ID = "goal_selected_id"
        private const val KEY_FORM_OPEN = "goal_form_open"
        private const val KEY_FORM_EDITING_ID = "goal_form_editing_id"
        private const val KEY_FORM_ORIG_NAME = "goal_form_orig_name"
        private const val KEY_FORM_ORIG_START = "goal_form_orig_start"
        private const val KEY_FORM_ORIG_TARGET = "goal_form_orig_target"
        private const val KEY_FORM_NAME = "goal_form_name"
        private const val KEY_FORM_START = "goal_form_start"
        private const val KEY_FORM_TARGET = "goal_form_target"

        fun factory(
            goalRepository: GoalRepository,
            moodRepository: MoodRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                GoalViewModel(
                    goalRepository = goalRepository,
                    moodRepository = moodRepository,
                    savedStateHandle = createSavedStateHandle(),
                )
            }
        }
    }
}
