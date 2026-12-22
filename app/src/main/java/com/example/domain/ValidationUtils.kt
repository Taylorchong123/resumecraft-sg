package com.example.domain

object ValidationUtils {
    private val emailRegex = Regex("""^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")
    private val phoneRegex = Regex("""^[+]?[0-9\s\-()]{7,20}$""")
    private val urlRegex = Regex("""^(https?://)?[A-Za-z0-9.-]+\.[A-Za-z]{2,}(/.*)?$""")

    fun isValidEmail(email: String): Boolean =
        email.isBlank() || emailRegex.matches(email.trim())

    fun isValidPhone(phone: String): Boolean =
        phone.isBlank() || phoneRegex.matches(phone.trim())

    fun isValidUrl(url: String): Boolean =
        url.isBlank() || urlRegex.matches(url.trim())

    fun validateResumeTitle(title: String): String? = when {
        title.trim().isEmpty() -> "Please enter a resume title."
        title.trim().length < 2 -> "Title should be at least 2 characters."
        else -> null
    }

    fun isValidResumeDate(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true
        val iso = Regex("""^(\d{4})[-/](\d{1,2})(?:[-/](\d{1,2}))?$""").matchEntire(trimmed)
        if (iso != null) {
            val year = iso.groupValues[1].toIntOrNull() ?: return false
            val month = iso.groupValues[2].toIntOrNull() ?: return false
            return year in 1950..2100 && month in 1..12
        }
        val yearOnly = Regex("""^(\d{4})$""").matchEntire(trimmed)
        if (yearOnly != null) {
            val year = yearOnly.groupValues[1].toIntOrNull() ?: return false
            return year in 1950..2100
        }
        val monthName = Regex("""^([A-Za-z]{3,9})\s+(\d{4})$""").matchEntire(trimmed)
        if (monthName != null) {
            val year = monthName.groupValues[2].toIntOrNull() ?: return false
            val months = setOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
            return year in 1950..2100 && monthName.groupValues[1].take(3).lowercase() in months
        }
        return trimmed.equals("present", ignoreCase = true) || trimmed.equals("current", ignoreCase = true)
    }

    fun isDateRangeValid(startRaw: String, endRaw: String, isCurrent: Boolean): Boolean {
        if (isCurrent || startRaw.isBlank() || endRaw.isBlank()) return true
        val startYm = toYearMonthKey(startRaw) ?: return true
        val endYm = toYearMonthKey(endRaw) ?: return true
        return endYm >= startYm
    }

    private fun toYearMonthKey(raw: String): Int? {
        val trimmed = raw.trim()
        Regex("""^(\d{4})[-/](\d{1,2})(?:[-/]\d{1,2})?$""").matchEntire(trimmed)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            return y * 100 + mo
        }
        Regex("""^(\d{4})$""").matchEntire(trimmed)?.let { m ->
            return (m.groupValues[1].toIntOrNull() ?: return null) * 100 + 1
        }
        Regex("""^([A-Za-z]{3,9})\s+(\d{4})$""").matchEntire(trimmed)?.let { m ->
            val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
            val idx = months.indexOf(m.groupValues[1].take(3).lowercase())
            val y = m.groupValues[2].toIntOrNull() ?: return null
            return if (idx >= 0) y * 100 + (idx + 1) else null
        }
        return null
    }

    fun normalizeUrlForDisplay(url: String): String =
        url.trim().removePrefix("https://").removePrefix("http://").trimEnd('/')
}
