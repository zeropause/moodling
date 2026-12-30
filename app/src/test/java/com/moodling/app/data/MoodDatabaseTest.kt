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
    fun simpan_dan_ambil_berhasil() = runTest {
        val saved = repository.save(
            date = "2025-06-10",
            mood = 5,
            description = "Jalan pagi yang tenang",
            today = today,
            updatedAt = 1_000L,
        )

        val loaded = repository.getByDate("2025-06-10")
        assertEquals(saved, loaded)
    }

    @Test
    fun edit_di_tanggal_sama_tetap_satu_baris() = runTest {
        repository.save(
            date = "2025-06-10",
            mood = 3,
            description = "Awal",
            today = today,
            updatedAt = 1_000L,
        )
        repository.save(
            date = "2025-06-10",
            mood = 6,
            description = "Berubah jadi sangat baik",
            today = today,
            updatedAt = 2_000L,
        )

        val entries = repository.observeRange("2025-01-01", "2025-12-31").first()
        assertEquals(1, entries.size)
        assertEquals(6, entries.first().mood)
        assertEquals("Berubah jadi sangat baik", entries.first().description)
        assertEquals(2_000L, entries.first().updatedAt)
    }

    @Test
    fun hapus_per_tanggal() = runTest {
        repository.save(date = "2025-06-10", mood = 4, description = "Oke", today = today)
        assertEquals(4, repository.getByDate("2025-06-10")?.mood)

        repository.deleteByDate("2025-06-10")

        assertNull(repository.getByDate("2025-06-10"))
    }

    @Test
    fun mood_0_ditolak_dan_tidak_menulis() = runTest {
        val error = runCatching {
            repository.save(date = "2025-06-10", mood = 0, description = "Salah", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate("2025-06-10"))
    }

    @Test
    fun mood_7_ditolak_dan_tidak_menulis() = runTest {
        val error = runCatching {
            repository.save(date = "2025-06-10", mood = 7, description = "Salah", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate("2025-06-10"))
    }

    @Test
    fun tanggal_besok_ditolak_dan_tidak_menulis() = runTest {
        val tomorrow = today.plusDays(1).toString()
        val error = runCatching {
            repository.save(date = tomorrow, mood = 4, description = "Masa depan", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate(tomorrow))
    }

    @Test
    fun tanggal_hari_ini_diterima() = runTest {
        val todayStr = today.toString()
        repository.save(date = todayStr, mood = 5, description = "Hari ini", today = today)

        val loaded = repository.getByDate(todayStr)
        assertEquals(todayStr, loaded?.date)
        assertEquals(5, loaded?.mood)
    }

    @Test
    fun tanggal_2025_02_29_ditolak_dan_tidak_menulis() = runTest {
        val error = runCatching {
            repository.save(date = "2025-02-29", mood = 4, description = "Bukan kabisat", today = today)
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertNull(repository.getByDate("2025-02-29"))
    }

    @Test
    fun tanggal_2024_02_29_diterima() = runTest {
        repository.save(date = "2024-02-29", mood = 6, description = "Tahun kabisat", today = today)

        val loaded = repository.getByDate("2024-02-29")
        assertEquals("2024-02-29", loaded?.date)
        assertEquals(6, loaded?.mood)
    }

    @Test
    fun deskripsi_kosong_diterima_dan_tidak_masuk_cerita() = runTest {
        repository.save(date = "2025-06-10", mood = 4, description = "", today = today)
        repository.save(date = "2025-06-11", mood = 3, description = "   ", today = today)

        assertEquals("", repository.getByDate("2025-06-10")?.description)
        assertEquals("", repository.getByDate("2025-06-11")?.description)
        assertTrue(repository.observeStories().first().isEmpty())
    }

    @Test
    fun deskripsi_newline_saja_dirapikan_dan_tidak_masuk_cerita() = runTest {
        repository.save(date = "2025-06-12", mood = 5, description = "\n  \n\t\n", today = today)
        repository.save(date = "2025-06-13", mood = 6, description = "\n  Hari cerah  \n", today = today)

        assertEquals("", repository.getByDate("2025-06-12")?.description)
        assertEquals("Hari cerah", repository.getByDate("2025-06-13")?.description)
        val stories = repository.observeStories().first()
        assertEquals(listOf("2025-06-13"), stories.map { it.date })
    }

    @Test
    fun rentang_tanggal_dan_urutan_cerita_terbaru_dulu() = runTest {
        repository.save(date = "2024-12-31", mood = 2, description = "Akhir 2024", today = today)
        repository.save(date = "2025-01-05", mood = 5, description = "Awal tahun", today = today)
        repository.save(date = "2025-03-10", mood = 4, description = "", today = today)
        repository.save(date = "2025-06-01", mood = 6, description = "Bulan Juni", today = today)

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
