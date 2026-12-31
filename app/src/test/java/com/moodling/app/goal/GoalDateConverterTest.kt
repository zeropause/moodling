package com.moodling.app.goal

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.util.TimeZone

class GoalDateConverterTest {

    private lateinit var originalTimeZone: TimeZone

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun utc_date_conversion_is_correct_in_asia_jakarta() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Jakarta"))
        val date = LocalDate.of(2026, 12, 31)
        val millis = GoalDateConverter.localDateToUtcMillis(date)
        assertEquals(date, GoalDateConverter.utcMillisToLocalDate(millis))
    }

    @Test
    fun utc_date_conversion_is_correct_in_america_los_angeles() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        val date = LocalDate.of(2026, 1, 1)
        val millis = GoalDateConverter.localDateToUtcMillis(date)
        assertEquals(date, GoalDateConverter.utcMillisToLocalDate(millis))
    }
}
