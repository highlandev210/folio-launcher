package dev.personalspace.launcher.ui.screens

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formats {
    private val longDate = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val shortDay = DateTimeFormatter.ofPattern("d EEE", Locale.getDefault())
    private val monthDay = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val weekdayDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    // Times are 24-hour throughout, as in the design ("16:46", "12:00 and 18:00").
    private val hourMinute = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    @Suppress("UNUSED_PARAMETER")
    fun time(context: Context, time: LocalTime): String = time.format(hourMinute)

    /** A time of day, 24-hour as in the design. */
    fun shortTime(time: LocalTime): String = time.format(hourMinute)

    fun clock(millis: Long): String =
        shortTime(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime())

    fun longDate(date: LocalDate): String = date.format(longDate)
    fun dayMonthYear(date: LocalDate): String = date.format(dayMonth)
    fun monthYear(date: LocalDate): String = date.format(monthYear)
    fun dayAndWeekday(date: LocalDate): String = date.format(shortDay)
    fun monthDay(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(monthDay)
    fun weekdayDay(date: LocalDate): String = date.format(weekdayDay)

    /** "1 h 12 m", "24 min" or "0 min". */
    fun duration(millis: Long): String {
        val minutes = millis / 60_000
        return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} m" else "$minutes min"
    }

    fun minutes(millis: Long): String = "${millis / 60_000} min"

    fun minutesLeft(endsAt: Long): String {
        val left = ((endsAt - System.currentTimeMillis()).coerceAtLeast(0) + 59_999) / 60_000
        return "$left m"
    }

    /** "24:12" for a countdown. */
    fun countdown(millis: Long): String {
        val total = (millis.coerceAtLeast(0) + 999) / 1000
        return "%d:%02d".format(total / 60, total % 60)
    }

    fun greeting(hour: Int) = when {
        hour < 5 -> "Good evening"
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }

    fun plural(count: Int, one: String, many: String = one + "s") = "$count ${if (count == 1) one else many}"

    fun relativeDay(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> weekdayDay(date)
    }
}
