package com.moodling.app.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moodling.app.data.MoodEntry
import com.moodling.app.data.MoodlingDatabase
import com.moodling.app.goal.GoalEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupCodecAndRepositoryTest {

    private lateinit var database: MoodlingDatabase
    private lateinit var repository: BackupRepository
    private val today = LocalDate.of(2026, 6, 15)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MoodlingDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BackupRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun ekspor_lalu_impor_menghasilkan_data_identik() = runBlocking {
        val longDesc = "Baris 1\n\"kutip\" 😊🎉\n" + "panjang ".repeat(500)
        val entry = MoodEntry("2026-06-10", 5, longDesc.trim(), 123456L)
        val goal = GoalEntity(name = "Marathon \"Jakarta\"", startDate = "2026-01-01", targetDate = "2026-10-01")
        database.moodEntryDao().upsert(entry)
        database.goalDao().insert(goal)

        val snapshot = repository.readSnapshot()
        val json = BackupCodec.encode(snapshot.entries, snapshot.goals, exportedAt = 999999L)

        // Hapus isi lalu impor kembali.
        database.moodEntryDao().deleteByDate("2026-06-10")
        database.goalDao().deleteById(snapshot.goals.first().id)

        val payload = BackupCodec.decodeAndValidate(json, today)
        val result = repository.applyImport(payload)

        assertEquals(1, result.newEntriesCount)
        assertEquals(0, result.overwriteEntriesCount)
        assertEquals(1, result.newGoalsCount)

        val loadedEntry = database.moodEntryDao().getByDate("2026-06-10")
        assertEquals(entry, loadedEntry)

        val loadedGoals = database.goalDao().observeAll().first()
        assertEquals(1, loadedGoals.size)
        assertEquals(goal.name, loadedGoals.first().name)
        assertEquals(goal.startDate, loadedGoals.first().startDate)
        assertEquals(goal.targetDate, loadedGoals.first().targetDate)
    }

    @Test
    fun semua_kasus_penolakan_gagal_jelas() {
        val invalidCases = listOf(
            "json rusak" to "{broken",
            "app salah" to """{"app":"other","version":1,"entries":[],"goals":[]}""",
            "version salah" to """{"app":"moodling","version":2,"entries":[],"goals":[]}""",
            "mood pecahan 3.5" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-01","mood":3.5,"description":"","updatedAt":1}],"goals":[]}""",
            "mood string '3'" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-01","mood":"3","description":"","updatedAt":1}],"goals":[]}""",
            "tanggal ganda" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-01","mood":3,"description":"","updatedAt":1},{"date":"2026-06-01","mood":4,"description":"","updatedAt":2}],"goals":[]}""",
            "tanggal depan" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-16","mood":3,"description":"","updatedAt":1}],"goals":[]}""",
            "goal tidak valid" to """{"app":"moodling","version":1,"entries":[],"goals":[{"name":"","startDate":"2026-01-01","targetDate":"2026-02-01"}]}""",
        )

        invalidCases.forEach { (label, json) ->
            val err = runCatching { BackupCodec.decodeAndValidate(json, today) }.exceptionOrNull()
            assertTrue("Harus menolak kasus: $label", err is BackupFormatException)
        }
    }

    @Test
    fun batas_20_mb_ditolak() {
        val oversized = ByteArray(1024)
        val err = runCatching {
            repository.readUtf8WithLimit(ByteArrayInputStream(oversized), maxBytes = 512)
        }.exceptionOrNull()
        assertTrue(err is BackupFormatException)
    }

    @Test
    fun hitungan_konfirmasi_entri_di_luar_berkas_tetap_ada_dan_goal_kembar_dilewati() = runBlocking {
        // Data awal di HP
        database.moodEntryDao().upsert(MoodEntry("2026-06-01", 3, "Di luar berkas", 1L))
        database.moodEntryDao().upsert(MoodEntry("2026-06-02", 4, "Sama persis", 2L))
        database.moodEntryDao().upsert(MoodEntry("2026-06-03", 2, "Akan ditimpa", 3L))
        database.goalDao().insert(GoalEntity(name = "Lari", startDate = "2026-01-01", targetDate = "2026-02-01"))

        val incomingJson = """
            {
              "app": "moodling",
              "version": 1,
              "exportedAt": 1000,
              "entries": [
                {"date": "2026-06-02", "mood": 4, "description": "Sama persis", "updatedAt": 999},
                {"date": "2026-06-03", "mood": 6, "description": "Baru ditimpa", "updatedAt": 4},
                {"date": "2026-06-04", "mood": 5, "description": "Entri baru", "updatedAt": 5}
              ],
              "goals": [
                {"name": "Lari", "startDate": "2026-01-01", "targetDate": "2026-02-01"},
                {"name": "Baca", "startDate": "2026-03-01", "targetDate": "2026-04-01"}
              ]
            }
        """.trimIndent()

        val payload = BackupCodec.decodeAndValidate(incomingJson, today)
        val preview = repository.analyzeImport(payload)

        assertEquals(1, preview.newEntriesCount)
        assertEquals(1, preview.overwriteEntriesCount)
        assertEquals(1, preview.identicalEntriesCount)
        assertEquals(1, preview.newGoalsCount)
        assertEquals(1, preview.skippedDuplicateGoalsCount)

        repository.applyImport(payload)

        assertNotNull(database.moodEntryDao().getByDate("2026-06-01"))
        assertEquals("Di luar berkas", database.moodEntryDao().getByDate("2026-06-01")?.description)
        assertEquals(6, database.moodEntryDao().getByDate("2026-06-03")?.mood)
        assertEquals(5, database.moodEntryDao().getByDate("2026-06-04")?.mood)
        assertEquals(2, database.goalDao().observeAll().first().size)
    }

    @Test
    fun kegagalan_di_tengah_impor_membatalkan_semua_perubahan() = runBlocking {
        val payload = BackupPayload(
            exportedAt = 1L,
            entries = listOf(MoodEntry("2026-06-05", 5, "Harus batal", 1L)),
            goals = listOf(BackupGoalItem("Goal Batal", "2026-01-01", "2026-02-01")),
        )

        val err = runCatching {
            repository.applyImport(payload, beforeWriteHook = { throw IOException("Gagal tengah jalan") })
        }.exceptionOrNull()

        assertTrue(err is IOException)
        assertEquals(null, database.moodEntryDao().getByDate("2026-06-05"))
        assertTrue(database.goalDao().observeAll().first().isEmpty())
    }

    @Test
    fun kegagalan_tulis_ekspor_melempar_error() {
        val failingStream = object : OutputStream() {
            override fun write(b: Int) {
                throw IOException("Penyimpanan penuh")
            }
        }
        val err = runCatching { repository.writeUtf8(failingStream, "{}") }.exceptionOrNull()
        assertTrue(err is IOException)
    }

    @Test
    fun deskripsi_terlalu_panjang_ditolak_dengan_tanggalnya() {
        val tooLong = "a".repeat(BackupCodec.MAX_DESCRIPTION_LENGTH + 1)
        val json = """
            {
              "app": "moodling",
              "version": 1,
              "exportedAt": 1000,
              "entries": [
                {"date": "2026-06-10", "mood": 5, "description": "$tooLong", "updatedAt": 1}
              ],
              "goals": []
            }
        """.trimIndent()

        val err = runCatching { BackupCodec.decodeAndValidate(json, today) }
            .exceptionOrNull() as? BackupFormatException
        assertNotNull(err)
        assertEquals(BackupError.ENTRY_DESCRIPTION_TOO_LONG, err?.error)
        assertTrue(err?.formatArgs?.contains("2026-06-10") == true)
    }

    @Test
    fun utf8_rusak_ditolak() {
        val invalidUtf8Bytes = byteArrayOf(0x7B, 0x22, 0xFF.toByte(), 0xFE.toByte(), 0x22, 0x7D)
        val err = runCatching {
            repository.readUtf8WithLimit(ByteArrayInputStream(invalidUtf8Bytes))
        }.exceptionOrNull() as? BackupFormatException
        assertNotNull(err)
        assertEquals(BackupError.MALFORMED_UTF8, err?.error)
    }
}
