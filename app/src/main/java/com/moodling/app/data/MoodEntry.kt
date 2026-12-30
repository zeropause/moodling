package com.moodling.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "entries")
data class MoodEntry(
    @PrimaryKey val date: String,
    val mood: Int,
    val description: String = "",
    val updatedAt: Long,
)
