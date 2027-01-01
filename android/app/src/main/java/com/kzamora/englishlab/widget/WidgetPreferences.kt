package com.kzamora.englishlab.widget

import android.content.Context
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object WidgetSchedule {
    const val DEFAULT_HOUR = 8
    const val DEFAULT_MINUTE = 0

    fun sanitizeHour(hour: Int): Int = hour.coerceIn(0, 23)

    fun sanitizeMinute(minute: Int): Int = minute.coerceIn(0, 59)

    fun format12Hour(hourOfDay: Int, minute: Int): String {
        val safeHour = sanitizeHour(hourOfDay)
        val safeMinute = sanitizeMinute(minute)
        val period = if (safeHour < 12) "AM" else "PM"
        val displayHour = when {
            safeHour == 0 -> 12
            safeHour > 12 -> safeHour - 12
            else -> safeHour
        }
        return String.format(Locale.US, "%d:%02d %s", displayHour, safeMinute, period)
    }

    fun effectiveDayNumber(
        nowMs: Long,
        refreshHour: Int,
        refreshMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val safeHour = sanitizeHour(refreshHour)
        val safeMinute = sanitizeMinute(refreshMinute)
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val currentMinute = cal.get(Calendar.MINUTE)
        if (currentHour < safeHour || (currentHour == safeHour && currentMinute < safeMinute)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        val year = cal.get(Calendar.YEAR).toLong()
        val month = (cal.get(Calendar.MONTH) + 1).toLong()
        val day = cal.get(Calendar.DAY_OF_MONTH).toLong()
        return year * 10_000L + month * 100L + day
    }

    fun effectiveDayKey(
        nowMs: Long,
        refreshHour: Int,
        refreshMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String = "d_${effectiveDayNumber(nowMs, refreshHour, refreshMinute, timeZone)}"

    fun seedForDay(dayNumber: Long): ULong = (dayNumber * 2654435761L).toULong()

    fun nextTriggerTimeMillis(
        nowMs: Long,
        refreshHour: Int,
        refreshMinute: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val safeHour = sanitizeHour(refreshHour)
        val safeMinute = sanitizeMinute(refreshMinute)
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMs) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}

object WidgetPreferences {
    private const val PREFS_NAME = "dakota_widget_prefs"
    private const val KEY_REFRESH_HOUR = "refresh_hour"
    private const val KEY_REFRESH_MINUTE = "refresh_minute"

    fun getRefreshHour(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSchedule.sanitizeHour(
            prefs.getInt(KEY_REFRESH_HOUR, WidgetSchedule.DEFAULT_HOUR)
        )
    }

    fun getRefreshMinute(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSchedule.sanitizeMinute(
            prefs.getInt(KEY_REFRESH_MINUTE, WidgetSchedule.DEFAULT_MINUTE)
        )
    }

    fun setRefreshTime(context: Context, hourOfDay: Int, minute: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_REFRESH_HOUR, WidgetSchedule.sanitizeHour(hourOfDay))
            .putInt(KEY_REFRESH_MINUTE, WidgetSchedule.sanitizeMinute(minute))
            .apply()
    }
}
