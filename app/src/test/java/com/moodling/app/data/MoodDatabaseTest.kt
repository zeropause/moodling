package com.moodling.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MoodDatabaseTest {

    private lateinit var database: MoodlingDatabase
    private lateinit var repository: MoodRepository
    private val today: LocalDate = LocalDate.of(2025, 6, 15)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoodlingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MoodRepository(database.moodEntryDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun save_and_load_succeeds() = runTest {
        val saved = repository.save(
            date = "2025-06-10",
            mood = 5,
            description = "A quiet morning walk",
            today = today,
            updatedAt = 1_000L,
        )

        val loaded = repository.getByDate("2025-06-10")
        assertEquals(saved, loaded)
    }

    @Test
    fun editing_the_same_date_keeps_one_row() = runTest {
        repository.save(
            date = "2025-06-10",
            mood = 3,
            description = "Start",
            today = today,
            updatedAt = 1_000L,
        )
        repository.save(
            date = "2025-06-10",
            mood = 6,
            description = "Turned very good",
            today = today,
            updatedAt = 2_000L,
        )

        val entries = repository.observeRange("2025-01-01", "2025-12-31").first()
        assertEquals(1, entries.size)
        assertEquals(6, entries.first().mood)
        assertEquals("Turned very good", entries.first().description)
        assertEquals(2_000L, entries.first().updatedAt)
    }

    @Test
    fun delete_by_date() = runTest {
        repository.save(date = "2025-06-10", mood = 4, description = "Okay", today = today)
        assertEquals(4, repository.getByDate("2025-06-10")?.mood)

        repository.deleteByDate("2025-06-10")

        assertNull(repository.getByDate("2025-06-10"))
    }

    @Test
    fun mood_0_is_rejected_and_not_written() = runTest {
        val error = runCatching {
            repository.save(date = "2025-06-10", mood = 0, description = "Wrong", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate("2025-06-10"))
    }

    @Test
    fun mood_7_is_rejected_and_not_written() = runTest {
        val error = runCatching {
            repository.save(date = "2025-06-10", mood = 7, description = "Wrong", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate("2025-06-10"))
    }

    @Test
    fun tomorrow_is_rejected_and_not_written() = runTest {
        val tomorrow = today.plusDays(1).toString()
        val error = runCatching {
            repository.save(date = tomorrow, mood = 4, description = "Future", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate(tomorrow))
    }

    @Test
    fun today_is_accepted() = runTest {
        val todayStr = today.toString()
        repository.save(date = todayStr, mood = 5, description = "Today", today = today)

        val loaded = repository.getByDate(todayStr)
        assertEquals(todayStr, loaded?.date)
        assertEquals(5, loaded?.mood)
    }

    @Test
    fun date_2025_02_29_is_rejected_and_not_written() = runTest {
        val error = runCatching {
            repository.save(date = "2025-02-29", mood = 4, description = "Not a leap year", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate("2025-02-29"))
    }

    @Test
    fun date_2024_02_29_is_accepted() = runTest {
        repository.save(date = "2024-02-29", mood = 6, description = "Leap year", today = today)

        val loaded = repository.getByDate("2024-02-29")
        assertEquals("2024-02-29", loaded?.date)
        assertEquals(6, loaded?.mood)
    }

    @Test
    fun empty_description_is_accepted_and_excluded_from_stories() = runTest {
        repository.save(date = "2025-06-10", mood = 4, description = "", today = today)
        repository.save(date = "2025-06-11", mood = 3, description = "   ", today = today)

        assertEquals("", repository.getByDate("2025-06-10")?.description)
        assertEquals("", repository.getByDate("2025-06-11")?.description)
        assertTrue(repository.observeStories().first().isEmpty())
    }

    @Test
    fun newline_only_description_is_trimmed_and_excluded_from_stories() = runTest {
        repository.save(date = "2025-06-12", mood = 5, description = "\n  \n\t\n", today = today)
        repository.save(date = "2025-06-13", mood = 6, description = "\n  Sunny day  \n", today = today)

        assertEquals("", repository.getByDate("2025-06-12")?.description)
        assertEquals("Sunny day", repository.getByDate("2025-06-13")?.description)
        val stories = repository.observeStories().first()
        assertEquals(listOf("2025-06-13"), stories.map { it.date })
    }

    @Test
    fun date_range_and_stories_ordered_newest_first() = runTest {
        repository.save(date = "2024-12-31", mood = 2, description = "End of 2024", today = today)
        repository.save(date = "2025-01-05", mood = 5, description = "Start of year", today = today)
        repository.save(date = "2025-03-10", mood = 4, description = "", today = today)
        repository.save(date = "2025-06-01", mood = 6, description = "Month of June", today = today)

        val inRange2025 = repository.observeRange("2025-01-01", "2025-12-31").first()
        assertEquals(
            listOf("2025-01-05", "2025-03-10", "2025-06-01"),
            inRange2025.map { it.date },
        )

        val stories = repository.observeStories().first()
        assertEquals(
            listOf("2025-06-01", "2025-01-05", "2024-12-31"),
            stories.map { it.date },
        )
    }
}
