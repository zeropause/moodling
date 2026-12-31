package com.moodling.app.calendar

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moodling.app.data.MoodEntry
import com.moodling.app.data.MoodEntryDao
import com.moodling.app.data.MoodRepository
import com.moodling.app.data.MoodlingDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MoodlingDatabase
    private lateinit var dao: MoodEntryDao
    private lateinit var repository: MoodRepository
    private lateinit var originalLocale: Locale

    private val today: LocalDate = LocalDate.of(2025, 6, 15)

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoodlingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.moodEntryDao()
        repository = MoodRepository(dao)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
        database.close()
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        repo: MoodRepository = repository,
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        initialToday: LocalDate = today,
    ): CalendarViewModel = CalendarViewModel(
        repository = repo,
        savedStateHandle = savedStateHandle,
        initialToday = initialToday,
    )

    private suspend fun waitForEditor(
        viewModel: CalendarViewModel,
        predicate: (DayEditorUiState?) -> Boolean,
    ): DayEditorUiState? = withTimeoutOrNull(2_000) {
        viewModel.editorState.first(predicate)
    }

    @Test
    fun year_range_still_matches_in_locale_ar_EG() = runBlocking {
        Locale.setDefault(Locale("ar", "EG"))
        repository.save(date = "2025-06-10", mood = 5, description = "Calm", today = today)

        val viewModel = createViewModel()
        val loadedState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { state ->
                state.monthBlocks[5].cellForDay(10)?.status == DayCellStatus.FILLED
            }
        }

        val cell = (loadedState ?: viewModel.uiState.value).monthBlocks[5].cellForDay(10)
        assertNotNull(cell)
        assertEquals(DayCellStatus.FILLED, cell!!.status)
        assertEquals(5, cell.mood)
    }

    @Test
    fun opening_an_existing_entry_loads_its_content() = runBlocking {
        repository.save(date = "2025-06-10", mood = 4, description = "Fairly calm", today = today)
        val viewModel = createViewModel()

        viewModel.openDay(LocalDate.of(2025, 6, 10))
        val editor = waitForEditor(viewModel) { it?.date == LocalDate.of(2025, 6, 10) }

        assertNotNull(editor)
        assertTrue(editor!!.hasExistingEntry)
        assertEquals(4, editor.draftMood)
        assertEquals("Fairly calm", editor.draftDescription)
        assertFalse(editor.isDirty)
        assertTrue(editor.canGoNextDay)
    }

    @Test
    fun saving_a_new_entry_closes_the_sheet_and_fills_the_calendar() = runBlocking {
        val viewModel = createViewModel()
        val targetDate = LocalDate.of(2025, 6, 12)

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }

        viewModel.selectMood(5)
        viewModel.updateDescription("New day")
        viewModel.saveEditor()

        val closed = waitForEditor(viewModel) { it == null }
        assertNull(closed)

        val saved = repository.getByDate(targetDate.toString())
        assertNotNull(saved)
        assertEquals(5, saved!!.mood)
        assertEquals("New day", saved.description)
    }

    @Test
    fun editing_an_entry_updates_content_and_closes_the_sheet() = runBlocking {
        val targetDate = LocalDate.of(2025, 6, 10)
        repository.save(date = targetDate.toString(), mood = 2, description = "Tired", today = today)
        val viewModel = createViewModel()

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }

        viewModel.selectMood(6)
        viewModel.updateDescription("Feeling better")
        viewModel.saveEditor()

        waitForEditor(viewModel) { it == null }

        val updated = repository.getByDate(targetDate.toString())
        assertEquals(6, updated?.mood)
        assertEquals("Feeling better", updated?.description)
    }

    @Test
    fun deleting_an_entry_removes_data_and_closes_the_sheet() = runBlocking {
        val targetDate = LocalDate.of(2025, 6, 10)
        repository.save(date = targetDate.toString(), mood = 3, description = "Ordinary", today = today)
        val viewModel = createViewModel()

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }

        viewModel.requestDelete()
        assertTrue(viewModel.editorState.value!!.showDeleteConfirm)

        viewModel.confirmDelete()
        waitForEditor(viewModel) { it == null }

        assertNull(repository.getByDate(targetDate.toString()))
    }

    @Test
    fun changing_day_with_changes_and_discarding() = runBlocking {
        val viewModel = createViewModel()
        val day1 = LocalDate.of(2025, 6, 10)
        val day2 = LocalDate.of(2025, 6, 9)

        viewModel.openDay(day1)
        waitForEditor(viewModel) { it?.date == day1 }

        viewModel.selectMood(4)
        viewModel.updateDescription("Not saved yet")
        viewModel.requestPreviousDay()

        val withDialog = viewModel.editorState.value!!
        assertEquals(PendingEditorAction.OpenDate(day2), withDialog.pendingAction)

        viewModel.discardAndProceed()
        val switched = waitForEditor(viewModel) { it?.date == day2 }
        assertNotNull(switched)
        assertNull(repository.getByDate(day1.toString()))
    }

    @Test
    fun changing_day_with_changes_and_saving() = runBlocking {
        val viewModel = createViewModel()
        val day1 = LocalDate.of(2025, 6, 10)
        val day2 = LocalDate.of(2025, 6, 9)

        viewModel.openDay(day1)
        waitForEditor(viewModel) { it?.date == day1 }

        viewModel.selectMood(5)
        viewModel.updateDescription("Save before moving")
        viewModel.requestPreviousDay()
        assertEquals(PendingEditorAction.OpenDate(day2), viewModel.editorState.value?.pendingAction)

        viewModel.saveEditor(followPendingAction = true)
        val switched = waitForEditor(viewModel) { it?.date == day2 }

        assertNotNull(switched)
        val saved = repository.getByDate(day1.toString())
        assertEquals(5, saved?.mood)
        assertEquals("Save before moving", saved?.description)
    }

    @Test
    fun changing_day_with_changes_and_keep_writing() = runBlocking {
        val viewModel = createViewModel()
        val day1 = LocalDate.of(2025, 6, 10)

        viewModel.openDay(day1)
        waitForEditor(viewModel) { it?.date == day1 }

        viewModel.selectMood(3)
        viewModel.updateDescription("Still writing")
        viewModel.requestPreviousDay()
        assertNotNull(viewModel.editorState.value?.pendingAction)

        viewModel.dismissUnsavedDialog()
        val editor = viewModel.editorState.value!!
        assertNull(editor.pendingAction)
        assertEquals(day1, editor.date)
        assertEquals(3, editor.draftMood)
        assertEquals("Still writing", editor.draftDescription)
    }

    @Test
    fun cannot_move_past_today() = runBlocking {
        val viewModel = createViewModel()

        viewModel.openDay(today)
        val editor = waitForEditor(viewModel) { it?.date == today }!!
        assertFalse(editor.canGoNextDay)

        viewModel.requestNextDay()
        assertEquals(today, viewModel.editorState.value?.date)
    }

    @Test
    fun moving_from_january_1_to_december_31_changes_the_year() = runBlocking {
        val viewModel = createViewModel()
        val jan1 = LocalDate.of(2025, 1, 1)
        val dec31 = LocalDate.of(2024, 12, 31)

        viewModel.openDay(jan1)
        waitForEditor(viewModel) { it?.date == jan1 }
        assertEquals(2025, viewModel.uiState.value.selectedYear)

        viewModel.requestPreviousDay()
        waitForEditor(viewModel) { it?.date == dec31 }

        val yearState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { it.selectedYear == 2024 }
        }
        assertEquals(2024, yearState?.selectedYear)
    }

    @Test
    fun draft_is_restored_from_saved_state_handle() = runBlocking {
        val savedStateHandle = SavedStateHandle()
        val firstViewModel = createViewModel(savedStateHandle = savedStateHandle)
        val targetDate = LocalDate.of(2025, 6, 10)

        firstViewModel.openDay(targetDate)
        waitForEditor(firstViewModel) { it?.date == targetDate }
        firstViewModel.selectMood(4)
        firstViewModel.updateDescription("Important draft")

        val restoredViewModel = createViewModel(savedStateHandle = savedStateHandle)
        val restored = restoredViewModel.editorState.value

        assertNotNull(restored)
        assertEquals(targetDate, restored!!.date)
        assertEquals(4, restored.draftMood)
        assertEquals("Important draft", restored.draftDescription)
        assertTrue(restored.isDirty)
    }

    @Test
    fun save_failure_keeps_the_draft_and_the_sheet_open() = runBlocking {
        val failingDao = object : MoodEntryDao {
            override suspend fun upsert(entry: MoodEntry) {
                throw IOException("Disk full")
            }
            override suspend fun deleteByDate(date: String) = dao.deleteByDate(date)
            override suspend fun getByDate(date: String): MoodEntry? = dao.getByDate(date)
            override fun observeRange(startDate: String, endDate: String): Flow<List<MoodEntry>> =
                dao.observeRange(startDate, endDate)
            override fun observeStories(): Flow<List<MoodEntry>> = dao.observeStories()
        }
        val viewModel = createViewModel(repo = MoodRepository(failingDao))
        val targetDate = LocalDate.of(2025, 6, 10)

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }
        viewModel.selectMood(2)
        viewModel.updateDescription("Do not lose this")
        viewModel.saveEditor()

        val afterFail = waitForEditor(viewModel) { it?.error == EditorError.SAVE_FAILED }
        assertNotNull(afterFail)
        assertFalse(afterFail!!.isSaving)
        assertEquals(2, afterFail.draftMood)
        assertEquals("Do not lose this", afterFail.draftDescription)
    }

    @Test
    fun database_emission_does_not_overwrite_the_draft() = runBlocking {
        val viewModel = createViewModel()
        val targetDate = LocalDate.of(2025, 6, 10)

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }
        viewModel.selectMood(5)
        viewModel.updateDescription("Typing")

        repository.save(date = targetDate.toString(), mood = 1, description = "From outside", today = today)
        viewModel.refreshToday(today)

        val current = viewModel.editorState.value!!
        assertEquals(5, current.draftMood)
        assertEquals("Typing", current.draftDescription)
    }

    @Test
    fun long_description_is_not_lost_when_restored_from_saved_state_handle() = runBlocking {
        val savedStateHandle = SavedStateHandle()
        val targetDate = LocalDate.of(2025, 6, 10)
        val longText = "a".repeat(60_000)
        repository.save(date = targetDate.toString(), mood = 3, description = longText, today = today)

        val firstViewModel = createViewModel(savedStateHandle = savedStateHandle)
        firstViewModel.openDay(targetDate)
        waitForEditor(firstViewModel) { it?.date == targetDate }
        firstViewModel.selectMood(5)

        val restoredViewModel = createViewModel(savedStateHandle = savedStateHandle)
        val restored = waitForEditor(restoredViewModel) {
            it != null && it.draftDescription.length == 60_000
        }

        assertNotNull(restored)
        assertEquals(5, restored!!.draftMood)
        assertEquals(60_000, restored.draftDescription.length)

        restoredViewModel.saveEditor()
        waitForEditor(restoredViewModel) { it == null }

        val saved = repository.getByDate(targetDate.toString())
        assertEquals(5, saved?.mood)
        assertEquals(60_000, saved?.description?.length)
    }

    @Test
    fun month_navigation_from_december_to_january_and_back() = runBlocking {
        val viewModel = createViewModel()
        viewModel.openDay(LocalDate.of(2024, 12, 15))
        waitForEditor(viewModel) { it?.date == LocalDate.of(2024, 12, 15) }
        viewModel.requestCloseEditor()
        waitForEditor(viewModel) { it == null }

        viewModel.openMonth(12)
        val decState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first {
                it.viewMode == CalendarViewMode.MONTH &&
                    it.selectedYear == 2024 &&
                    it.selectedMonth == 12
            }
        }
        assertNotNull(decState)

        viewModel.nextMonth()
        val janState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { it.selectedYear == 2025 && it.selectedMonth == 1 }
        }
        assertNotNull(janState)

        viewModel.previousMonth()
        val backToDec = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { it.selectedYear == 2024 && it.selectedMonth == 12 }
        }
        assertNotNull(backToDec)
    }

    @Test
    fun next_month_is_locked() = runBlocking {
        val viewModel = createViewModel()

        viewModel.openMonth(7)
        assertEquals(CalendarViewMode.YEAR, viewModel.uiState.value.viewMode)

        viewModel.openMonth(6)
        val juneState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first {
                it.viewMode == CalendarViewMode.MONTH && it.selectedMonth == 6
            }
        }
        assertNotNull(juneState)
        assertFalse(juneState!!.canGoNextMonth)

        viewModel.nextMonth()
        assertEquals(6, viewModel.uiState.value.selectedMonth)
        assertEquals(2025, viewModel.uiState.value.selectedYear)
    }

    @Test
    fun view_and_selected_month_are_restored_from_saved_state_handle() = runBlocking {
        val savedStateHandle = SavedStateHandle()
        val firstViewModel = createViewModel(savedStateHandle = savedStateHandle)

        firstViewModel.openMonth(3)
        waitForEditor(firstViewModel) { it == null }

        val restoredViewModel = createViewModel(savedStateHandle = savedStateHandle)
        val restoredState = restoredViewModel.uiState.value
        assertEquals(CalendarViewMode.MONTH, restoredState.viewMode)
        assertEquals(2025, restoredState.selectedYear)
        assertEquals(3, restoredState.selectedMonth)
    }

    @Test
    fun back_button_order_is_sheet_then_month_then_year() = runBlocking {
        val viewModel = createViewModel()
        viewModel.openMonth(5)
        withTimeoutOrNull(2_000) {
            viewModel.uiState.first { it.viewMode == CalendarViewMode.MONTH }
        }
        viewModel.openDay(LocalDate.of(2025, 5, 10))
        waitForEditor(viewModel) { it?.date == LocalDate.of(2025, 5, 10) }

        assertTrue(viewModel.handleBack())
        waitForEditor(viewModel) { it == null }
        assertEquals(CalendarViewMode.MONTH, viewModel.uiState.value.viewMode)

        assertTrue(viewModel.handleBack())
        val yearState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { it.viewMode == CalendarViewMode.YEAR }
        }
        assertNotNull(yearState)

        assertFalse(viewModel.handleBack())
    }

    @Test
    fun month_follows_the_day_sheet_arrows() = runBlocking {
        val viewModel = createViewModel()
        viewModel.openMonth(6)
        viewModel.openDay(LocalDate.of(2025, 6, 1))
        waitForEditor(viewModel) { it?.date == LocalDate.of(2025, 6, 1) }

        viewModel.requestPreviousDay()
        waitForEditor(viewModel) { it?.date == LocalDate.of(2025, 5, 31) }

        val mayState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { it.selectedYear == 2025 && it.selectedMonth == 5 }
        }
        assertNotNull(mayState)
    }
}
