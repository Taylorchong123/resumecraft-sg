package com.example.domain

import com.example.data.model.DateFormatPreference
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateFormatter {
    private val monthNames = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private val isoMonthRegex = Regex("""^(\d{4})[-/](\d{1,2})(?:[-/]\d{1,2})?$""")
    private val yearOnlyRegex = Regex("""^(\d{4})$""")
    private val monthNameRegex = Regex("""^([A-Za-z]{3,9})\s+(\d{4})$""")

    fun formatDate(raw: String, preference: DateFormatPreference): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.equals("Present", ignoreCase = true) || trimmed.equals("Current", ignoreCase = true)) {
            return "Present"
        }

        val (year, month) = parseYearMonth(trimmed) ?: return trimmed
        return when (preference) {
            DateFormatPreference.MMM_YYYY -> {
                if (month != null && month in 1..12) "${monthNames[month - 1]} $year" else "$year"
            }
            DateFormatPreference.MM_YYYY -> {
                if (month != null && month in 1..12) "%02d/%d".format(month, year) else "$year"
            }
            DateFormatPreference.YYYY -> "$year"
        }
    }

    fun formatRange(
        startRaw: String,
        endRaw: String,
        isCurrent: Boolean,
        preference: DateFormatPreference
    ): String {
        val start = formatDate(startRaw, preference)
        val end = if (isCurrent) "Present" else formatDate(endRaw, preference)
        return when {
            start.isNotEmpty() && end.isNotEmpty() -> "$start – $end"
            start.isNotEmpty() -> start
            end.isNotEmpty() -> end
            else -> ""
        }
    }

    fun formatRelativeTimestamp(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diffMin = (now - timestamp) / 60_000L
        return when {
            diffMin < 1 -> "Just now"
            diffMin < 60 -> "${diffMin}m ago"
            diffMin < 1440 -> "${diffMin / 60}h ago"
            diffMin < 10_080 -> "${diffMin / 1440}d ago"
            else -> SimpleDateFormat("d MMM yyyy", Locale.UK).format(Date(timestamp))
        }
    }

    private fun parseYearMonth(value: String): Pair<Int, Int?>? {
        isoMonthRegex.matchEntire(value)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return null
            val month = m.groupValues[2].toIntOrNull()
            return year to month
        }
        yearOnlyRegex.matchEntire(value)?.let { m ->
            val year = m.groupValues[1].toIntOrNull() ?: return null
            return year to null
        }
        monthNameRegex.matchEntire(value)?.let { m ->
            val name = m.groupValues[1].take(3).lowercase(Locale.ENGLISH)
            val monthIndex = monthNames.indexOfFirst { it.lowercase(Locale.ENGLISH) == name }
            val year = m.groupValues[2].toIntOrNull() ?: return null
            return if (monthIndex >= 0) year to (monthIndex + 1) else year to null
        }
        return null
    }
}
