package com.moodling.app.goal

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.moodling.app.data.MoodlingDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GoalMigrationTest {

    private val testDbName = "migration-test.db"

    @Test
    fun migrasi_1_ke_2_menjaga_entries_dan_menambah_goals() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath(testDbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val schema1File = File("schemas/com.moodling.app.data.MoodlingDatabase/1.json")
        val schema2File = File("schemas/com.moodling.app.data.MoodlingDatabase/2.json")
        assertTrue("1.json harus ada", schema1File.exists())
        assertTrue("2.json harus ada", schema2File.exists())
        assertTrue("2.json harus memuat tabel goals", schema2File.readText().contains("\"tableName\": \"goals\""))

        val longDesc = "Cerita panjang 😊🎉 ".repeat(200)

        // Buat berkas SQLite versi 1 sesuai skema 1.json (hanya tabel entries).
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(testDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `entries` (
                            `date` TEXT NOT NULL,
                            `mood` INTEGER NOT NULL,
                            `description` TEXT NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`date`)
                        )
                        """.trimIndent(),
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v1Helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        v1Helper.writableDatabase.use { v1Db ->
            v1Db.execSQL(
                "INSERT INTO entries (date, mood, description, updatedAt) VALUES (?, ?, ?, ?)",
                arrayOf("2025-12-29", 5, "Tenang dan hangat 🌤️", 1000L),
            )
            v1Db.execSQL(
                "INSERT INTO entries (date, mood, description, updatedAt) VALUES (?, ?, ?, ?)",
                arrayOf("2025-12-30", 6, longDesc, 2000L),
            )
        }
        v1Helper.close()

        // Buka dengan Room versi 2 dan jalankan MIGRATION_1_2 (Room memvalidasi skema otomatis saat dibuka).
        val db = Room.databaseBuilder(context, MoodlingDatabase::class.java, testDbName)
            .addMigrations(MoodlingDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val entry1 = db.moodEntryDao().getByDate("2025-12-29")
            assertEquals(5, entry1?.mood)
            assertEquals("Tenang dan hangat 🌤️", entry1?.description)
            assertEquals(1000L, entry1?.updatedAt)

            val entry2 = db.moodEntryDao().getByDate("2025-12-30")
            assertEquals(6, entry2?.mood)
            assertEquals(longDesc, entry2?.description)
            assertEquals(2000L, entry2?.updatedAt)

            val goalId = db.goalDao().insert(
                GoalEntity(
                    name = "Lari pagi",
                    startDate = "2026-01-01",
                    targetDate = "2026-02-01",
                ),
            )
            val goals = db.goalDao().observeAll().first()
            assertEquals(1, goals.size)
            assertEquals(goalId, goals.first().id)
            assertEquals("Lari pagi", goals.first().name)
        } finally {
            db.close()
        }
    }
}
