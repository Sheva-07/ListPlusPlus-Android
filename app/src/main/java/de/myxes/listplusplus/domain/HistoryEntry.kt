package de.myxes.listplusplus.domain

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A note or an appointment. All entries of an item together form its comment. */
data class HistoryEntry(
    val text: String,
    val created: LocalDateTime? = null, // Preserve timestamps only when supplied by older files.
    val appointment: Appointment? = null,
    val done: Boolean = false,
    val reminder: Reminder = Reminder.NONE,
    val lineIndex: Int? = null,
    val repeat: Repeat = Repeat.NONE
) {
    fun heading(): String = appointment?.let { (if (done) "Erledigt · " else "Termin · ") + it.label() }
        ?: created?.format(stamp) ?: "Bisheriger Kommentar"

    private companion object {
        val stamp: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.uuuu · HH:mm", Locale.GERMANY)
    }
}

/** Legacy JSON values only. Old entries round-trip without scheduling notifications. */
enum class Reminder { NONE, AT, QUARTER, HOUR, DAY }
