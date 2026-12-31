package com.moodling.app.goal

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moodling.app.calendar.CalendarViewModel
import com.moodling.app.calendar.DayCellStatus
import com.moodling.app.data.MoodRepository
import com.moodling.app.data.MoodlingDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoalViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MoodlingDatabase
    private lateinit var goalRepository: GoalRepository
    private lateinit var moodRepository: MoodRepository
    private val today = LocalDate.of(2026, 5, 10)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoodlingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        goalRepository = GoalRepository(database.goalDao())
        moodRepository = MoodRepository(database.moodEntryDao())
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun deleting_a_goal_does_not_delete_entries() = runBlocking {
        moodRepository.save("2026-05-05", 5, "Still here", today = today)
        val goal = goalRepository.create("May target", "2026-05-01", "2026-05-31")
        val viewModel = GoalViewModel(goalRepository, moodRepository, SavedStateHandle(), today)

        viewModel.openGoal(goal.id)
        viewModel.requestDeleteGoal(goal)
        viewModel.confirmDeleteGoal()

        withTimeoutOrNull(2_000) {
            goalRepository.observeAll().first { it.isEmpty() }
        }
        assertNull(goalRepository.getById(goal.id))
        val entry = moodRepository.getByDate("2026-05-05")
        assertNotNull(entry)
        assertEquals(5, entry?.mood)
        assertEquals("Still here", entry?.description)
    }

    @Test
    fun saving_a_mood_from_the_goal_screen_shows_in_calendar_without_changing_its_month() = runBlocking {
        val goal = goalRepository.create("Study", "2026-03-01", "2026-05-31")
        val calendarViewModel = CalendarViewModel(moodRepository, SavedStateHandle(), today)
        val goalViewModel = GoalViewModel(goalRepository, moodRepository, SavedStateHandle(), today)
        goalViewModel.openGoal(goal.id)

        // Open a date in March from the Goal screen without syncing the calendar month.
        calendarViewModel.openDay(LocalDate.of(2026, 3, 15), syncCalendarSelection = false)
        withTimeoutOrNull(2_000) {
            calendarViewModel.editorState.first { it?.date == LocalDate.of(2026, 3, 15) }
        }
        calendarViewModel.selectMood(6)
        calendarViewModel.updateDescription("Very productive")
        calendarViewModel.saveEditor()
        withTimeoutOrNull(2_000) {
            calendarViewModel.editorState.first { it == null }
        }

        // The calendar is still on May (it does not jump to March).
        assertEquals(5, calendarViewModel.uiState.value.selectedMonth)

        // The data appears in the goal detail AND in the calendar's March block.
        val detail = withTimeoutOrNull(2_000) {
            goalViewModel.selectedGoalDetail.first { state ->
                state?.cells?.firstOrNull { it.date == LocalDate.of(2026, 3, 15) }?.status == DayCellStatus.FILLED
            }
        }
        assertNotNull(detail)

        val calState = withTimeoutOrNull(2_000) {
            calendarViewModel.uiState.first { state ->
                state.monthBlocks[2].cellForDay(15)?.status == DayCellStatus.FILLED
            }
        }
        assertNotNull(calState)
    }

    @Test
    fun form_and_selected_goal_are_restored_from_saved_state_handle() = runBlocking {
        val handle = SavedStateHandle()
        val first = GoalViewModel(goalRepository, moodRepository, handle, today)
        first.openGoal(42L)
        first.openCreateForm()
        first.updateName("Run 10K")

        val restored = GoalViewModel(goalRepository, moodRepository, handle, today)
        assertEquals("Run 10K", restored.formState.value?.name)
        assertEquals(42L, handle.get<Long>("goal_selected_id"))
    }

    @Test
    fun failed_goal_deletion_does_not_crash_and_keeps_the_goal() = runBlocking {
        val goal = goalRepository.create("Important target", "2026-05-01", "2026-05-31")
        val failingDao = object : GoalDao {
            override suspend fun insert(goal: GoalEntity): Long = database.goalDao().insert(goal)
            override suspend fun update(goal: GoalEntity) = database.goalDao().update(goal)
            override suspend fun deleteById(id: Long) {
                throw java.io.IOException("Database locked")
            }
            override suspend fun getById(id: Long): GoalEntity? = database.goalDao().getById(id)
            override fun observeAll() = database.goalDao().observeAll()
        }
        val viewModel = GoalViewModel(GoalRepository(failingDao), moodRepository, SavedStateHandle(), today)
        viewModel.openGoal(goal.id)
        viewModel.requestDeleteGoal(goal)
        viewModel.confirmDeleteGoal()

        val error = withTimeoutOrNull(2_000) {
            viewModel.deleteError.first { it != null }
        }
        assertEquals(GoalError.DELETE_FAILED, error)
        assertNotNull(goalRepository.getById(goal.id))
    }
}
