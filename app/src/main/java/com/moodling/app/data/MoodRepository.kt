package com.moodling.app.data

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class MoodRepository(
    private val dao: MoodEntryDao,
) {
    suspend fun save(
        date: String,
        mood: Int,
        description: String = "",
        today: LocalDate = LocalDate.now(),
        updatedAt: Long = System.currentTimeMillis(),
    ): MoodEntry {
        MoodEntryValidator.validate(date = date, mood = mood, today = today)
        val entry = MoodEntry(
            date = date,
            mood = mood,
            description = description.trim(),
            updatedAt = updatedAt,
        )
        dao.upsert(entry)
        return entry
    }

    suspend fun deleteByDate(date: String) {
        dao.deleteByDate(date)
    }

    suspend fun getByDate(date: String): MoodEntry? = dao.getByDate(date)

    fun observeRange(startDate: String, endDate: String): Flow<List<MoodEntry>> =
        dao.observeRange(startDate, endDate)

    fun observeStories(): Flow<List<MoodEntry>> = dao.observeStories()
}
