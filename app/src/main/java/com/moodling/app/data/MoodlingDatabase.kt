package com.moodling.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.moodling.app.goal.GoalDao
import com.moodling.app.goal.GoalEntity

@Database(
    entities = [MoodEntry::class, GoalEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class MoodlingDatabase : RoomDatabase() {
    abstract fun moodEntryDao(): MoodEntryDao
    abstract fun goalDao(): GoalDao

    companion object {
        const val DATABASE_NAME = "moodling.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `targetDate` TEXT NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var instance: MoodlingDatabase? = null

        fun getInstance(context: Context): MoodlingDatabase =
            instance ?: synchronized(this) {
                instance ?: build(context).also { instance = it }
            }

        private fun build(context: Context): MoodlingDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MoodlingDatabase::class.java,
                DATABASE_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
