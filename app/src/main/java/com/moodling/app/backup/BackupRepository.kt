package com.moodling.app.backup

import androidx.room.withTransaction
import com.moodling.app.data.MoodEntry
import com.moodling.app.data.MoodlingDatabase
import com.moodling.app.goal.GoalEntity
import kotlinx.coroutines.flow.first
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

data class BackupSnapshot(
    val entries: List<MoodEntry>,
    val goals: List<GoalEntity>,
)

data class ImportPreview(
    val newEntriesCount: Int,
    val overwriteEntriesCount: Int,
    val identicalEntriesCount: Int,
    val newGoalsCount: Int,
    val skippedDuplicateGoalsCount: Int,
)

class BackupRepository(
    private val database: MoodlingDatabase,
) {
    private val moodDao = database.moodEntryDao()
    private val goalDao = database.goalDao()

    suspend fun readSnapshot(): BackupSnapshot = database.withTransaction {
        val entries = moodDao.observeRange("0000-01-01", "9999-12-31").first()
        val goals = goalDao.observeAll().first()
        BackupSnapshot(entries = entries, goals = goals)
    }

    suspend fun analyzeImport(payload: BackupPayload): ImportPreview = database.withTransaction {
        val existingEntries = moodDao.observeRange("0000-01-01", "9999-12-31")
            .first()
            .associateBy { it.date }
        val existingGoals = goalDao.observeAll()
            .first()
            .map { Triple(it.name, it.startDate, it.targetDate) }
            .toMutableSet()

        var newEntries = 0
        var overwriteEntries = 0
        var identicalEntries = 0

        for (incoming in payload.entries) {
            val current = existingEntries[incoming.date]
            when {
                current == null -> newEntries++
                current.mood == incoming.mood && current.description.trim() == incoming.description.trim() -> {
                    identicalEntries++
                }
                else -> overwriteEntries++
            }
        }

        var newGoals = 0
        var duplicateGoals = 0
        for (incoming in payload.goals) {
            val key = Triple(incoming.name, incoming.startDate, incoming.targetDate)
            if (existingGoals.add(key)) {
                newGoals++
            } else {
                duplicateGoals++
            }
        }

        ImportPreview(
            newEntriesCount = newEntries,
            overwriteEntriesCount = overwriteEntries,
            identicalEntriesCount = identicalEntries,
            newGoalsCount = newGoals,
            skippedDuplicateGoalsCount = duplicateGoals,
        )
    }

    suspend fun applyImport(
        payload: BackupPayload,
        beforeWriteHook: (() -> Unit)? = null,
    ): ImportPreview = database.withTransaction {
        val existingEntries = moodDao.observeRange("0000-01-01", "9999-12-31")
            .first()
            .associateBy { it.date }
        val existingGoals = goalDao.observeAll()
            .first()
            .map { Triple(it.name, it.startDate, it.targetDate) }
            .toMutableSet()

        var newEntries = 0
        var overwriteEntries = 0
        var identicalEntries = 0

        for (incoming in payload.entries) {
            val current = existingEntries[incoming.date]
            when {
                current == null -> {
                    moodDao.upsert(incoming)
                    newEntries++
                }
                current.mood == incoming.mood && current.description.trim() == incoming.description.trim() -> {
                    identicalEntries++
                }
                else -> {
                    moodDao.upsert(incoming)
                    overwriteEntries++
                }
            }
        }

        beforeWriteHook?.invoke()

        var newGoals = 0
        var duplicateGoals = 0
        for (incoming in payload.goals) {
            val key = Triple(incoming.name, incoming.startDate, incoming.targetDate)
            if (existingGoals.add(key)) {
                goalDao.insert(
                    GoalEntity(
                        name = incoming.name,
                        startDate = incoming.startDate,
                        targetDate = incoming.targetDate,
                    ),
                )
                newGoals++
            } else {
                duplicateGoals++
            }
        }

        ImportPreview(
            newEntriesCount = newEntries,
            overwriteEntriesCount = overwriteEntries,
            identicalEntriesCount = identicalEntries,
            newGoalsCount = newGoals,
            skippedDuplicateGoalsCount = duplicateGoals,
        )
    }

    fun writeUtf8(outputStream: OutputStream, content: String) {
        outputStream.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
            writer.write(content)
            writer.flush()
        }
    }

    fun readUtf8WithLimit(
        inputStream: InputStream,
        maxBytes: Long = BackupCodec.MAX_BACKUP_BYTES,
    ): String {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw BackupFormatException(BackupError.FILE_TOO_LARGE)
            }
            out.write(buffer, 0, read)
        }
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(out.toByteArray())).toString()
        } catch (_: CharacterCodingException) {
            throw BackupFormatException(BackupError.MALFORMED_UTF8)
        }
    }
}
