package de.myxes.listplusplus.domain.model

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Appointment(val date: LocalDate, val time: LocalTime? = null) {
    fun inlineDate() = date.format(day) + (time?.let { " " + it.format(clock) } ?: "")

    fun label(): String = date.format(day) + (time?.let { " · " + it.format(clock) + " Uhr" } ?: "")

    fun past(now: LocalDateTime): Boolean = date.isBefore(now.toLocalDate()) ||
        (date == now.toLocalDate() && time != null && time.isBefore(now.toLocalTime().withSecond(0).withNano(0)))

    companion object {
        private val day = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.GERMANY)
        private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)
        private val pattern = Regex(
            // Only explicit dates such as 24.12.2026 or 24.12.26. Words like "morgen" are deliberately not recognized.
            """\b(\d{1,2})\.(\d{1,2})\.(\d{4}|\d{2})\b""" +
                """(?:[,\s]+(?:um\s+)?(?:(\d{1,2}):(\d{2})|(\d{1,2})\s*Uhr)\b)?""",
            RegexOption.IGNORE_CASE
        )

        fun suggestions(text: String): List<Appointment> =
            pattern.findAll(text).mapNotNull(::parse).distinct().take(6).toList()

        // Dates without a time remain ordinary prose unless they start a line.
        internal fun inCommentLine(line: String): Sequence<Pair<IntRange, Appointment>> =
            pattern.findAll(line).mapNotNull { match ->
                val slot = parse(match) ?: return@mapNotNull null
                if (match.range.first > 0 && slot.time == null) null else match.range to slot
            }

        internal fun fromNoteLine(line: String): Sequence<HistoryEntry> =
            inCommentLine(line).map { (range, slot) ->
                val before = line.substring(0, range.first).trimEnd()
                val after = line.substring(range.last + 1).trimStart(' ', '\t', ',', ';', ':', '-', '–', '·')
                val description = if (before.isEmpty()) after else line.trim()
                HistoryEntry(description, appointment = slot)
            }

        private fun parse(match: MatchResult): Appointment? {
            val v = match.groupValues
            return try {
                val year = v[3].toInt().let { if (v[3].length == 2) 2000 + it else it }
                val date = LocalDate.of(year, v[2].toInt(), v[1].toInt())
                val time = when {
                    v[4].isNotEmpty() -> LocalTime.of(v[4].toInt(), v[5].toInt())
                    v[6].isNotEmpty() -> LocalTime.of(v[6].toInt(), 0)
                    else -> null
                }
                Appointment(date, time)
            } catch (_: DateTimeException) {
                null
            }
        }
    }
}

/** How an appointment recurs. Files written before this existed simply have none. */
enum class Repeat {
    NONE, YEARLY;

    /** The first occurrence that has not passed yet. Counting from the first date keeps 29 February stable. */
    fun next(first: Appointment, now: LocalDateTime): Appointment {
        if (this == NONE) return first
        fun at(years: Long) = first.copy(date = first.date.plusYears(years))
        var years = (now.year - first.date.year - 1L).coerceAtLeast(0)
        while (at(years).past(now)) years++
        return at(years)
    }
}
