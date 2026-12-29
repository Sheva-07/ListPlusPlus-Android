package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.domain.model.Repeat
import java.time.LocalDateTime

enum class Period { UPCOMING, PAST, ALL }

/**
 * One line of the agenda. [slot] is the day it is listed under, which for an appointment that
 * [repeats] is its next occurrence and not the date in [entry].
 */
data class AppointmentRow(
    val itemId: String,
    val itemName: String,
    val entry: HistoryEntry,
    val slot: Appointment,
    val repeats: Boolean = false
)

/** The stored appointments of [items] and those that are only written into a comment. */
fun appointments(items: List<Item>, period: Period, now: LocalDateTime = LocalDateTime.now()): List<AppointmentRow> {
    val rows = items.distinctBy { it.id }.flatMap { item ->
        val saved = item.history.filter { it.appointment != null }
        val typed = item.comment.lineSequence()
            .flatMap(Appointment::fromNoteLine)
            .filter { entry -> saved.none { it.appointment == entry.appointment } }
            .distinctBy { it.appointment }
        (saved + typed).mapNotNull { entry ->
            val written = entry.appointment ?: return@mapNotNull null
            // A repeating appointment always shows its next occurrence and never counts as past.
            val repeats = entry.repeat != Repeat.NONE && !entry.done
            val slot = if (repeats) entry.repeat.next(written, now) else written
            val past = !repeats && (entry.done || slot.past(now))
            if (period != Period.ALL && past != (period == Period.PAST)) null
            else AppointmentRow(item.id, item.name, entry, slot, repeats)
        }
    }.sortedWith(compareBy({ it.slot.date }, { it.slot.time }, { it.itemName }))
    return if (period == Period.PAST) rows.asReversed() else rows
}
