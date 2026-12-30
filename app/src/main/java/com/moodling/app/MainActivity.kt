package com.moodling.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moodling.app.calendar.CalendarScreen
import com.moodling.app.calendar.CalendarViewMode
import com.moodling.app.calendar.CalendarViewModel
import com.moodling.app.calendar.DayEditorSheet
import com.moodling.app.data.MoodRepository
import com.moodling.app.data.MoodlingDatabase
import com.moodling.app.goal.AppTab
import com.moodling.app.goal.GoalDeleteConfirmDialog
import com.moodling.app.goal.GoalDetailScreen
import com.moodling.app.goal.GoalFormSheet
import com.moodling.app.goal.GoalListScreen
import com.moodling.app.goal.GoalRepository
import com.moodling.app.goal.GoalViewModel
import com.moodling.app.ui.theme.MoodlingTheme

class MainActivity : ComponentActivity() {

    private val calendarViewModel: CalendarViewModel by viewModels {
        val database = MoodlingDatabase.getInstance(applicationContext)
        CalendarViewModel.factory(MoodRepository(database.moodEntryDao()))
    }

    private val goalViewModel: GoalViewModel by viewModels {
        val database = MoodlingDatabase.getInstance(applicationContext)
        GoalViewModel.factory(
            goalRepository = GoalRepository(database.goalDao()),
            moodRepository = MoodRepository(database.moodEntryDao()),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MoodlingTheme {
                val palette = MoodlingTheme.palette
                val calendarState by calendarViewModel.uiState.collectAsState()
                val editorState by calendarViewModel.editorState.collectAsState()
                val goals by goalViewModel.goals.collectAsState()
                val selectedGoalDetail by goalViewModel.selectedGoalDetail.collectAsState()
                val goalFormState by goalViewModel.formState.collectAsState()
                val deleteConfirmGoal by goalViewModel.deleteConfirmGoal.collectAsState()
                val deleteError by goalViewModel.deleteError.collectAsState()
                var activeTab by rememberSaveable { mutableStateOf(AppTab.CALENDAR) }

                val isOverlayOpen = editorState != null || goalFormState != null
                val showTabs = (activeTab == AppTab.CALENDAR && calendarState.viewMode == CalendarViewMode.YEAR) ||
                    (activeTab == AppTab.GOAL && selectedGoalDetail == null)

                BackHandler(
                    enabled = !isOverlayOpen && (
                        activeTab == AppTab.GOAL || calendarState.viewMode == CalendarViewMode.MONTH
                        ),
                ) {
                    when {
                        activeTab == AppTab.GOAL && selectedGoalDetail != null -> {
                            goalViewModel.closeGoalDetail()
                        }
                        activeTab == AppTab.GOAL -> {
                            activeTab = AppTab.CALENDAR
                        }
                        calendarState.viewMode == CalendarViewMode.MONTH -> {
                            calendarViewModel.handleBack()
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background)
                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        when (activeTab) {
                            AppTab.CALENDAR -> CalendarScreen(
                                state = calendarState,
                                onPreviousYear = calendarViewModel::previousYear,
                                onNextYear = calendarViewModel::nextYear,
                                onMonthClick = calendarViewModel::openMonth,
                                onBackToYear = calendarViewModel::backToYear,
                                onPreviousMonth = calendarViewModel::previousMonth,
                                onNextMonth = calendarViewModel::nextMonth,
                                onDayClick = { date ->
                                    calendarViewModel.openDay(date, syncCalendarSelection = true)
                                },
                            )
                            AppTab.GOAL -> {
                                val detail = selectedGoalDetail
                                if (detail != null) {
                                    GoalDetailScreen(
                                        detail = detail,
                                        deleteError = deleteError,
                                        onBack = goalViewModel::closeGoalDetail,
                                        onEdit = { goalViewModel.openEditForm(detail.goal) },
                                        onDelete = { goalViewModel.requestDeleteGoal(detail.goal) },
                                        onDayClick = { date ->
                                            calendarViewModel.openDay(date, syncCalendarSelection = false)
                                        },
                                    )
                                } else {
                                    GoalListScreen(
                                        goals = goals,
                                        onCreateGoal = goalViewModel::openCreateForm,
                                        onGoalClick = goalViewModel::openGoal,
                                    )
                                }
                            }
                        }
                    }

                    if (showTabs) {
                        AppTabBar(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it },
                        )
                    }
                }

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

                val currentForm = goalFormState
                if (currentForm != null) {
                    GoalFormSheet(
                        state = currentForm,
                        onNameChange = goalViewModel::updateName,
                        onStartDateChange = goalViewModel::updateStartDate,
                        onTargetDateChange = goalViewModel::updateTargetDate,
                        onSave = goalViewModel::saveForm,
                        onRequestClose = goalViewModel::requestCloseForm,
                        onDiscard = goalViewModel::discardForm,
                        onDismissUnsavedDialog = goalViewModel::dismissUnsavedDialog,
                    )
                }

                if (deleteConfirmGoal != null) {
                    GoalDeleteConfirmDialog(
                        onConfirm = goalViewModel::confirmDeleteGoal,
                        onDismiss = goalViewModel::dismissDeleteGoal,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        calendarViewModel.refreshToday()
        goalViewModel.refreshToday()
    }
}

@Composable
private fun AppTabBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    val palette = MoodlingTheme.palette

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background),
    ) {
        HorizontalDivider(color = palette.emptyDot, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTabItem(
                label = stringResource(R.string.tab_calendar),
                selected = activeTab == AppTab.CALENDAR,
                onClick = { onSelectTab(AppTab.CALENDAR) },
                modifier = Modifier.weight(1f),
            )
            AppTabItem(
                label = stringResource(R.string.tab_goal),
                selected = activeTab == AppTab.GOAL,
                onClick = { onSelectTab(AppTab.GOAL) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AppTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = MoodlingTheme.palette

    Box(
        modifier = modifier
            .height(48.dp)
            .selectable(
                selected = selected,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (selected) palette.textPrimary else palette.textSecondary,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
        )
    }
}
