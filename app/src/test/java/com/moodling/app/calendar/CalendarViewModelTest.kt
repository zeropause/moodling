package com.moodling.app.calendar

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moodling.app.data.MoodRepository
import com.moodling.app.data.MoodlingDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var database: MoodlingDatabase
    private lateinit var repository: MoodRepository
    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoodlingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MoodRepository(database.moodEntryDao())
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun rentang_tahun_tetap_cocok_di_locale_ar_EG() = runBlocking {
        Locale.setDefault(Locale("ar", "EG"))
        val today = LocalDate.of(2025, 6, 15)
        repository.save(
            date = "2025-06-10",
            mood = 5,
            description = "Tenang",
            today = today,
        )

        val viewModel = CalendarViewModel(
            repository = repository,
            savedStateHandle = SavedStateHandle(),
            initialToday = today,
        )

        val loadedState = withTimeoutOrNull(2_000) {
            viewModel.uiState.first { state ->
                state.grid.cellAt(month = 6, dayOfMonth = 10).status == DayCellStatus.FILLED
            }
        }

        val cell = (loadedState ?: viewModel.uiState.value).grid.cellAt(month = 6, dayOfMonth = 10)
        assertEquals(DayCellStatus.FILLED, cell.status)
        assertEquals(5, cell.mood)
    }
}
