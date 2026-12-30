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
    fun rentang_tahun_tetap_cocok_di_locale_ar_EG() = runBlocking {
        Locale.setDefault(Locale("ar", "EG"))
        repository.save(date = "2025-06-10", mood = 5, description = "Tenang", today = today)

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
    fun buka_entri_lama_memuat_isinya() = runBlocking {
        repository.save(date = "2025-06-10", mood = 4, description = "Cukup tenang", today = today)
        val viewModel = createViewModel()

        viewModel.openDay(LocalDate.of(2025, 6, 10))
        val editor = waitForEditor(viewModel) { it?.date == LocalDate.of(2025, 6, 10) }

        assertNotNull(editor)
        assertTrue(editor!!.hasExistingEntry)
        assertEquals(4, editor.draftMood)
        assertEquals("Cukup tenang", editor.draftDescription)
        assertFalse(editor.isDirty)
        assertTrue(editor.canGoNextDay)
    }

    @Test
    fun simpan_baru_menutup_panel_dan_mengisi_kalender() = runBlocking {
        val viewModel = createViewModel()
        val targetDate = LocalDate.of(2025, 6, 12)

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }

        viewModel.selectMood(5)
        viewModel.updateDescription("Hari baru")
        viewModel.saveEditor()

        val closed = waitForEditor(viewModel) { it == null }
        assertNull(closed)

        val saved = repository.getByDate(targetDate.toString())
        assertNotNull(saved)
        assertEquals(5, saved!!.mood)
        assertEquals("Hari baru", saved.description)
    }

    @Test
    fun edit_entri_memperbarui_isi_dan_menutup_panel() = runBlocking {
        val targetDate = LocalDate.of(2025, 6, 10)
        repository.save(date = targetDate.toString(), mood = 2, description = "Lelah", today = today)
        val viewModel = createViewModel()

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }

        viewModel.selectMood(6)
        viewModel.updateDescription("Sudah membaik")
        viewModel.saveEditor()

        waitForEditor(viewModel) { it == null }

        val updated = repository.getByDate(targetDate.toString())
        assertEquals(6, updated?.mood)
        assertEquals("Sudah membaik", updated?.description)
    }

    @Test
    fun hapus_entri_menghapus_data_dan_menutup_panel() = runBlocking {
        val targetDate = LocalDate.of(2025, 6, 10)
        repository.save(date = targetDate.toString(), mood = 3, description = "Biasa", today = today)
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
    fun pindah_hari_dengan_perubahan_dan_buang() = runBlocking {
        val viewModel = createViewModel()
        val day1 = LocalDate.of(2025, 6, 10)
        val day2 = LocalDate.of(2025, 6, 9)

        viewModel.openDay(day1)
        waitForEditor(viewModel) { it?.date == day1 }

        viewModel.selectMood(4)
        viewModel.updateDescription("Belum disimpan")
        viewModel.requestPreviousDay()

        val withDialog = viewModel.editorState.value!!
        assertEquals(PendingEditorAction.OpenDate(day2), withDialog.pendingAction)

        viewModel.discardAndProceed()
        val switched = waitForEditor(viewModel) { it?.date == day2 }
        assertNotNull(switched)
        assertNull(repository.getByDate(day1.toString()))
    }

    @Test
    fun pindah_hari_dengan_perubahan_dan_simpan() = runBlocking {
        val viewModel = createViewModel()
        val day1 = LocalDate.of(2025, 6, 10)
        val day2 = LocalDate.of(2025, 6, 9)

        viewModel.openDay(day1)
        waitForEditor(viewModel) { it?.date == day1 }

        viewModel.selectMood(5)
        viewModel.updateDescription("Simpan sebelum pindah")
        viewModel.requestPreviousDay()
        assertEquals(PendingEditorAction.OpenDate(day2), viewModel.editorState.value?.pendingAction)

        viewModel.saveEditor(followPendingAction = true)
        val switched = waitForEditor(viewModel) { it?.date == day2 }

        assertNotNull(switched)
        val saved = repository.getByDate(day1.toString())
        assertEquals(5, saved?.mood)
        assertEquals("Simpan sebelum pindah", saved?.description)
    }

    @Test
    fun pindah_hari_dengan_perubahan_dan_lanjut_menulis() = runBlocking {
        val viewModel = createViewModel()
        val day1 = LocalDate.of(2025, 6, 10)

        viewModel.openDay(day1)
        waitForEditor(viewModel) { it?.date == day1 }

        viewModel.selectMood(3)
        viewModel.updateDescription("Masih menulis")
        viewModel.requestPreviousDay()
        assertNotNull(viewModel.editorState.value?.pendingAction)

        viewModel.dismissUnsavedDialog()
        val editor = viewModel.editorState.value!!
        assertNull(editor.pendingAction)
        assertEquals(day1, editor.date)
        assertEquals(3, editor.draftMood)
        assertEquals("Masih menulis", editor.draftDescription)
    }

    @Test
    fun tidak_bisa_maju_melewati_hari_ini() = runBlocking {
        val viewModel = createViewModel()

        viewModel.openDay(today)
        val editor = waitForEditor(viewModel) { it?.date == today }!!
        assertFalse(editor.canGoNextDay)

        viewModel.requestNextDay()
        assertEquals(today, viewModel.editorState.value?.date)
    }

    @Test
    fun pindah_1_januari_ke_31_desember_mengganti_tahun() = runBlocking {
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
    fun draf_pulih_dari_saved_state_handle() = runBlocking {
        val savedStateHandle = SavedStateHandle()
        val firstViewModel = createViewModel(savedStateHandle = savedStateHandle)
        val targetDate = LocalDate.of(2025, 6, 10)

        firstViewModel.openDay(targetDate)
        waitForEditor(firstViewModel) { it?.date == targetDate }
        firstViewModel.selectMood(4)
        firstViewModel.updateDescription("Draf penting")

        val restoredViewModel = createViewModel(savedStateHandle = savedStateHandle)
        val restored = restoredViewModel.editorState.value

        assertNotNull(restored)
        assertEquals(targetDate, restored!!.date)
        assertEquals(4, restored.draftMood)
        assertEquals("Draf penting", restored.draftDescription)
        assertTrue(restored.isDirty)
    }

    @Test
    fun kegagalan_simpan_mempertahankan_draf_dan_panel_terbuka() = runBlocking {
        val failingDao = object : MoodEntryDao {
            override suspend fun upsert(entry: MoodEntry) {
                throw IOException("Disk penuh")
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
        viewModel.updateDescription("Jangan hilang")
        viewModel.saveEditor()

        val afterFail = waitForEditor(viewModel) { it?.error == EditorError.SAVE_FAILED }
        assertNotNull(afterFail)
        assertFalse(afterFail!!.isSaving)
        assertEquals(2, afterFail.draftMood)
        assertEquals("Jangan hilang", afterFail.draftDescription)
    }

    @Test
    fun emisi_database_tidak_menimpa_draf() = runBlocking {
        val viewModel = createViewModel()
        val targetDate = LocalDate.of(2025, 6, 10)

        viewModel.openDay(targetDate)
        waitForEditor(viewModel) { it?.date == targetDate }
        viewModel.selectMood(5)
        viewModel.updateDescription("Sedang mengetik")

        repository.save(date = targetDate.toString(), mood = 1, description = "Dari luar", today = today)
        viewModel.refreshToday(today)

        val current = viewModel.editorState.value!!
        assertEquals(5, current.draftMood)
        assertEquals("Sedang mengetik", current.draftDescription)
    }

    @Test
    fun deskripsi_panjang_tidak_hilang_saat_pulih_dari_saved_state_handle() = runBlocking {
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
    fun navigasi_bulan_desember_ke_januari_dan_sebaliknya() = runBlocking {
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
    fun bulan_depan_terkunci() = runBlocking {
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
    fun tampilan_dan_bulan_terpilih_pulih_dari_saved_state_handle() = runBlocking {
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
    fun urutan_tombol_kembali_panel_lalu_bulan_lalu_tahun() = runBlocking {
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
    fun bulan_mengikuti_panah_panel_hari() = runBlocking {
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
