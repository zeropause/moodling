package com.moodling.app.backup

import com.moodling.app.data.MoodEntry
import com.moodling.app.data.MoodEntryValidator
import com.moodling.app.goal.GoalValidationError
import com.moodling.app.goal.GoalValidationException
import com.moodling.app.goal.GoalValidator
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDate

enum class BackupError {
    INVALID_JSON,
    MALFORMED_UTF8,
    FILE_TOO_LARGE,
    READ_FAILED,
    IMPORT_FAILED,
    UNKNOWN_APP,
    UNSUPPORTED_VERSION,
    INVALID_EXPORTED_AT,
    MISSING_ENTRIES,
    MISSING_GOALS,
    ENTRY_NOT_OBJECT,
    ENTRY_DATE_TYPE,
    ENTRY_MOOD_TYPE,
    ENTRY_DESCRIPTION_TYPE,
    ENTRY_DESCRIPTION_TOO_LONG,
    ENTRY_UPDATED_AT_INVALID,
    ENTRY_DUPLICATE_DATE,
    ENTRY_INVALID,
    GOAL_NOT_OBJECT,
    GOAL_FIELD_TYPE,
    GOAL_INVALID,
}

data class BackupGoalItem(
    val name: String,
    val startDate: String,
    val targetDate: String,
)

data class BackupPayload(
    val exportedAt: Long,
    val entries: List<MoodEntry>,
    val goals: List<BackupGoalItem>,
)

class BackupFormatException(
    val error: BackupError,
    val formatArgs: List<String> = emptyList(),
    val goalError: GoalValidationError? = null,
) : IllegalArgumentException(error.name)

object BackupCodec {
    const val APP_ID = "moodling"
    const val FORMAT_VERSION = 1
    const val MAX_BACKUP_BYTES = 20L * 1024L * 1024L
    const val MAX_DESCRIPTION_LENGTH = 500_000

    fun encode(
        entries: List<MoodEntry>,
        goals: List<com.moodling.app.goal.GoalEntity>,
        exportedAt: Long = System.currentTimeMillis(),
    ): String {
        val root = JSONObject()
        root.put("app", APP_ID)
        root.put("version", FORMAT_VERSION)
        root.put("exportedAt", exportedAt)

        val entriesArray = JSONArray()
        entries.sortedBy { it.date }.forEach { entry ->
            entriesArray.put(
                JSONObject().apply {
                    put("date", entry.date)
                    put("mood", entry.mood)
                    put("description", entry.description)
                    put("updatedAt", entry.updatedAt)
                },
            )
        }
        root.put("entries", entriesArray)

        val goalsArray = JSONArray()
        goals.forEach { goal ->
            goalsArray.put(
                JSONObject().apply {
                    put("name", goal.name)
                    put("startDate", goal.startDate)
                    put("targetDate", goal.targetDate)
                },
            )
        }
        root.put("goals", goalsArray)

        return root.toString(2)
    }

    fun decodeAndValidate(jsonText: String, today: LocalDate): BackupPayload {
        val root = try {
            JSONObject(jsonText)
        } catch (_: JSONException) {
            throw BackupFormatException(BackupError.INVALID_JSON)
        }

        val app = root.opt("app")
        if (app !is String || app != APP_ID) {
            throw BackupFormatException(BackupError.UNKNOWN_APP)
        }

        val version = root.opt("version")
        if (!isStrictInteger(version) || (version as Number).toLong() != FORMAT_VERSION.toLong()) {
            throw BackupFormatException(
                BackupError.UNSUPPORTED_VERSION,
                formatArgs = listOf(version?.toString() ?: "null"),
            )
        }

        val exportedAtRaw = root.opt("exportedAt")
        val exportedAt = if (exportedAtRaw == null || exportedAtRaw === JSONObject.NULL) {
            0L
        } else if (isStrictInteger(exportedAtRaw) && (exportedAtRaw as Number).toLong() >= 0L) {
            exportedAtRaw.toLong()
        } else {
            throw BackupFormatException(BackupError.INVALID_EXPORTED_AT)
        }

        val entriesRaw = root.opt("entries")
        if (entriesRaw !is JSONArray) {
            throw BackupFormatException(BackupError.MISSING_ENTRIES)
        }

        val goalsRaw = root.opt("goals")
        if (goalsRaw !is JSONArray) {
            throw BackupFormatException(BackupError.MISSING_GOALS)
        }

        val parsedEntries = mutableListOf<MoodEntry>()
        val seenDates = mutableSetOf<String>()
        for (i in 0 until entriesRaw.length()) {
            val rowNumber = (i + 1).toString()
            val item = entriesRaw.opt(i)
            if (item !is JSONObject) {
                throw BackupFormatException(BackupError.ENTRY_NOT_OBJECT, listOf(rowNumber))
            }

            val dateRaw = item.opt("date")
            if (dateRaw !is String) {
                throw BackupFormatException(BackupError.ENTRY_DATE_TYPE, listOf(rowNumber))
            }

            val moodRaw = item.opt("mood")
            if (!isStrictInteger(moodRaw)) {
                throw BackupFormatException(BackupError.ENTRY_MOOD_TYPE, listOf(dateRaw, rowNumber))
            }
            val moodLong = (moodRaw as Number).toLong()
            if (moodLong < Int.MIN_VALUE || moodLong > Int.MAX_VALUE) {
                throw BackupFormatException(BackupError.ENTRY_MOOD_TYPE, listOf(dateRaw, rowNumber))
            }
            val mood = moodLong.toInt()

            val descriptionRaw = item.opt("description")
            if (descriptionRaw !is String) {
                throw BackupFormatException(BackupError.ENTRY_DESCRIPTION_TYPE, listOf(dateRaw, rowNumber))
            }
            if (descriptionRaw.length > MAX_DESCRIPTION_LENGTH) {
                throw BackupFormatException(BackupError.ENTRY_DESCRIPTION_TOO_LONG, listOf(dateRaw, rowNumber))
            }

            val updatedAtRaw = item.opt("updatedAt")
            if (!isStrictInteger(updatedAtRaw) || (updatedAtRaw as Number).toLong() < 0L) {
                throw BackupFormatException(BackupError.ENTRY_UPDATED_AT_INVALID, listOf(dateRaw, rowNumber))
            }
            val updatedAt = updatedAtRaw.toLong()

            if (!seenDates.add(dateRaw)) {
                throw BackupFormatException(BackupError.ENTRY_DUPLICATE_DATE, listOf(dateRaw, rowNumber))
            }

            try {
                MoodEntryValidator.validate(date = dateRaw, mood = mood, today = today)
            } catch (_: IllegalArgumentException) {
                throw BackupFormatException(BackupError.ENTRY_INVALID, listOf(dateRaw, rowNumber))
            }

            parsedEntries.add(
                MoodEntry(
                    date = dateRaw,
                    mood = mood,
                    description = descriptionRaw.trim(),
                    updatedAt = updatedAt,
                ),
            )
        }

        val parsedGoals = mutableListOf<BackupGoalItem>()
        for (i in 0 until goalsRaw.length()) {
            val rowNumber = (i + 1).toString()
            val item = goalsRaw.opt(i)
            if (item !is JSONObject) {
                throw BackupFormatException(BackupError.GOAL_NOT_OBJECT, listOf(rowNumber))
            }

            val nameRaw = item.opt("name")
            val startRaw = item.opt("startDate")
            val targetRaw = item.opt("targetDate")
            if (nameRaw !is String || startRaw !is String || targetRaw !is String) {
                throw BackupFormatException(BackupError.GOAL_FIELD_TYPE, listOf(rowNumber))
            }

            val validated = try {
                GoalValidator.validate(name = nameRaw, startDate = startRaw, targetDate = targetRaw)
            } catch (e: GoalValidationException) {
                throw BackupFormatException(
                    error = BackupError.GOAL_INVALID,
                    formatArgs = listOf(rowNumber),
                    goalError = e.error,
                )
            }

            parsedGoals.add(
                BackupGoalItem(
                    name = validated.name,
                    startDate = validated.startDate.toString(),
                    targetDate = validated.targetDate.toString(),
                ),
            )
        }

        return BackupPayload(
            exportedAt = exportedAt,
            entries = parsedEntries,
            goals = parsedGoals,
        )
    }

    private fun isStrictInteger(value: Any?): Boolean = value is Int || value is Long
}
