package com.moodling.app.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

object MoodEntryValidator {
    const val MIN_MOOD = 1
    const val MAX_MOOD = 6

    private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val STRICT_ISO_DATE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT)

    fun validate(date: String, mood: Int, today: LocalDate): LocalDate {
        require(mood in MIN_MOOD..MAX_MOOD) {
            "Mood harus berada di rentang $MIN_MOOD..$MAX_MOOD, bukan $mood."
        }
        val parsedDate = parseStrictDate(date)
        require(!parsedDate.isAfter(today)) {
            "Tanggal tidak boleh setelah hari ini ($today): $date."
        }
        return parsedDate
    }

    fun parseStrictDate(date: String): LocalDate {
        require(ISO_DATE_REGEX.matches(date)) {
            "Format tanggal harus yyyy-MM-dd: $date."
        }
        return try {
            LocalDate.parse(date, STRICT_ISO_DATE)
        } catch (e: DateTimeParseException) {
            throw IllegalArgumentException("Tanggal tidak valid: $date.", e)
        }
    }
}
