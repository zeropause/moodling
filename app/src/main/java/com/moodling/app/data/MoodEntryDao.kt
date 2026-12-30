package com.moodling.app.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodEntryDao {
    @Upsert
    suspend fun upsert(entry: MoodEntry)

    @Query("DELETE FROM entries WHERE date = :date")
    suspend fun deleteByDate(date: String)

    @Query("SELECT * FROM entries WHERE date = :date")
    suspend fun getByDate(date: String): MoodEntry?

    @Query("SELECT * FROM entries WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeRange(startDate: String, endDate: String): Flow<List<MoodEntry>>

    @Query("SELECT * FROM entries WHERE TRIM(description) != '' ORDER BY date DESC")
    fun observeStories(): Flow<List<MoodEntry>>
}
