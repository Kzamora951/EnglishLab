package com.kzamora.englishlab.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WidgetScheduleTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun timeOf(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(utc).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun formats12HourTimesCorrectly() {
        assertEquals("12:00 AM", WidgetSchedule.format12Hour(0, 0))
        assertEquals("8:05 AM", WidgetSchedule.format12Hour(8, 5))
        assertEquals("12:30 PM", WidgetSchedule.format12Hour(12, 30))
        assertEquals("6:00 PM", WidgetSchedule.format12Hour(18, 0))
    }

    @Test
    fun rollsOverAtConfiguredDailyTime() {
        val beforeSixPm = timeOf(2027, Calendar.JANUARY, 2, 17, 59)
        val atSixPm = timeOf(2027, Calendar.JANUARY, 2, 18, 0)
        val prevEvening = timeOf(2027, Calendar.JANUARY, 1, 18, 0)

        assertEquals(
            WidgetSchedule.effectiveDayKey(prevEvening, 18, 0, utc),
            WidgetSchedule.effectiveDayKey(beforeSixPm, 18, 0, utc)
        )
        assertNotEquals(
            WidgetSchedule.effectiveDayKey(beforeSixPm, 18, 0, utc),
            WidgetSchedule.effectiveDayKey(atSixPm, 18, 0, utc)
        )
    }

    @Test
    fun computesNextTriggerStrictlyInFuture() {
        val now = timeOf(2027, Calendar.JANUARY, 2, 18, 0)
        val next = WidgetSchedule.nextTriggerTimeMillis(now, 18, 0, utc)
        val expected = timeOf(2027, Calendar.JANUARY, 3, 18, 0)

        assertTrue(next > now)
        assertEquals(expected, next)
    }
}
