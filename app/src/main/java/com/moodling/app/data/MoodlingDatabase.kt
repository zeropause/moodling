package com.moodling.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MoodEntry::class],
    version = 1,
    exportSchema = true,
)
abstract class MoodlingDatabase : RoomDatabase() {
    abstract fun moodEntryDao(): MoodEntryDao

    companion object {
        const val DATABASE_NAME = "moodling.db"

        fun build(context: Context): MoodlingDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MoodlingDatabase::class.java,
                DATABASE_NAME,
            ).build()
    }
}
