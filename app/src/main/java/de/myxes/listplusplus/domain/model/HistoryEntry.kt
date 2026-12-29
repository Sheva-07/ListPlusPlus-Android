package de.myxes.listplusplus.domain.model

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A note or an appointment. All entries of an item together form its comment. */
data class HistoryEntry(
    val text: String,
    val created: LocalDateTime? = null, // Preserve timestamps only when supplied by older files.
    val appointment: Appointment? = null,
    val done: Boolean = false,
    /** The app has no reminders any more. The value is only passed on, so that no document loses anything. */
    val reminder: String? = null,
    val lineIndex: Int? = null,
    val repeat: Repeat = Repeat.NONE
) {
    fun heading(): String = appointment?.let { (if (done) "Erledigt · " else "Termin · ") + it.label() }
        ?: created?.format(stamp) ?: "Bisheriger Kommentar"

    private companion object {
        val stamp: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.uuuu · HH:mm", Locale.GERMANY)
    }
}
