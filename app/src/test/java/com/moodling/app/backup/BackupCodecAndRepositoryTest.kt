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
    fun export_then_import_produces_identical_data() = runBlocking {
        val longDesc = "Line 1\n\"quote\" 😊🎉\n" + "long ".repeat(500)
        val entry = MoodEntry("2026-06-10", 5, longDesc.trim(), 123456L)
        val goal = GoalEntity(name = "\"Jakarta\" Marathon", startDate = "2026-01-01", targetDate = "2026-10-01")
        database.moodEntryDao().upsert(entry)
        database.goalDao().insert(goal)

        val snapshot = repository.readSnapshot()
        val json = BackupCodec.encode(snapshot.entries, snapshot.goals, exportedAt = 999999L)

        // Delete the contents, then import them again.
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
    fun all_rejection_cases_fail_clearly() {
        val invalidCases = listOf(
            "broken json" to "{broken",
            "wrong app" to """{"app":"other","version":1,"entries":[],"goals":[]}""",
            "wrong version" to """{"app":"moodling","version":2,"entries":[],"goals":[]}""",
            "fractional mood 3.5" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-01","mood":3.5,"description":"","updatedAt":1}],"goals":[]}""",
            "mood string '3'" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-01","mood":"3","description":"","updatedAt":1}],"goals":[]}""",
            "duplicate date" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-01","mood":3,"description":"","updatedAt":1},{"date":"2026-06-01","mood":4,"description":"","updatedAt":2}],"goals":[]}""",
            "future date" to """{"app":"moodling","version":1,"entries":[{"date":"2026-06-16","mood":3,"description":"","updatedAt":1}],"goals":[]}""",
            "invalid goal" to """{"app":"moodling","version":1,"entries":[],"goals":[{"name":"","startDate":"2026-01-01","targetDate":"2026-02-01"}]}""",
        )

        invalidCases.forEach { (label, json) ->
            val err = runCatching { BackupCodec.decodeAndValidate(json, today) }.exceptionOrNull()
            assertTrue("Must reject case: $label", err is BackupFormatException)
        }
    }

    @Test
    fun files_over_20_mb_are_rejected() {
        val oversized = ByteArray(1024)
        val err = runCatching {
            repository.readUtf8WithLimit(ByteArrayInputStream(oversized), maxBytes = 512)
        }.exceptionOrNull()
        assertTrue(err is BackupFormatException)
    }

    @Test
    fun confirmation_counts_entries_outside_file_are_kept_and_duplicate_goals_skipped() = runBlocking {
        // Initial data on the phone
        database.moodEntryDao().upsert(MoodEntry("2026-06-01", 3, "Outside the file", 1L))
        database.moodEntryDao().upsert(MoodEntry("2026-06-02", 4, "Exactly the same", 2L))
        database.moodEntryDao().upsert(MoodEntry("2026-06-03", 2, "Will be overwritten", 3L))
        database.goalDao().insert(GoalEntity(name = "Run", startDate = "2026-01-01", targetDate = "2026-02-01"))

        val incomingJson = """
            {
              "app": "moodling",
              "version": 1,
              "exportedAt": 1000,
              "entries": [
                {"date": "2026-06-02", "mood": 4, "description": "Exactly the same", "updatedAt": 999},
                {"date": "2026-06-03", "mood": 6, "description": "Just overwritten", "updatedAt": 4},
                {"date": "2026-06-04", "mood": 5, "description": "New entry", "updatedAt": 5}
              ],
              "goals": [
                {"name": "Run", "startDate": "2026-01-01", "targetDate": "2026-02-01"},
                {"name": "Read", "startDate": "2026-03-01", "targetDate": "2026-04-01"}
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
        assertEquals("Outside the file", database.moodEntryDao().getByDate("2026-06-01")?.description)
        assertEquals(6, database.moodEntryDao().getByDate("2026-06-03")?.mood)
        assertEquals(5, database.moodEntryDao().getByDate("2026-06-04")?.mood)
        assertEquals(2, database.goalDao().observeAll().first().size)
    }

    @Test
    fun failure_during_import_rolls_back_all_changes() = runBlocking {
        val payload = BackupPayload(
            exportedAt = 1L,
            entries = listOf(MoodEntry("2026-06-05", 5, "Must be rolled back", 1L)),
            goals = listOf(BackupGoalItem("Cancelled Goal", "2026-01-01", "2026-02-01")),
        )

        val err = runCatching {
            repository.applyImport(payload, beforeWriteHook = { throw IOException("Failed midway") })
        }.exceptionOrNull()

        assertTrue(err is IOException)
        assertEquals(null, database.moodEntryDao().getByDate("2026-06-05"))
        assertTrue(database.goalDao().observeAll().first().isEmpty())
    }

    @Test
    fun export_write_failure_throws_error() {
        val failingStream = object : OutputStream() {
            override fun write(b: Int) {
                throw IOException("Storage full")
            }
        }
        val err = runCatching { repository.writeUtf8(failingStream, "{}") }.exceptionOrNull()
        assertTrue(err is IOException)
    }

    @Test
    fun too_long_description_is_rejected_with_its_date() {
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
    fun malformed_utf8_is_rejected() {
        val invalidUtf8Bytes = byteArrayOf(0x7B, 0x22, 0xFF.toByte(), 0xFE.toByte(), 0x22, 0x7D)
        val err = runCatching {
            repository.readUtf8WithLimit(ByteArrayInputStream(invalidUtf8Bytes))
        }.exceptionOrNull() as? BackupFormatException
        assertNotNull(err)
        assertEquals(BackupError.MALFORMED_UTF8, err?.error)
    }
}
