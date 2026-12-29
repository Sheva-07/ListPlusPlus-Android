package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.domain.model.Repeat
import java.time.LocalTime

internal fun numericTime(hours: String, minutes: String): LocalTime? {
    if (!hours.matches(Regex("[0-9]{1,2}")) || !minutes.matches(Regex("[0-9]{2}"))) return null
    val h = hours.toInt()
    val m = minutes.toInt()
    return if (h < 24 && m < 60) LocalTime.of(h, m) else null
}

/** The history as one text. Setting it replaces the history with a single note. */
var Item.comment: String
    get() = history.commentText()
    set(value) {
        history.clear()
        if (value.isNotEmpty()) history.add(HistoryEntry(value))
    }

// Existing items may already have the same description in a note and an appointment.
internal fun List<HistoryEntry>.commentText(): String {
    val notes = noteText()
    val lines = notes.lineSequence().map { it.trim() }.toSet()
    val result = if (notes.isEmpty()) mutableListOf() else notes.lines().toMutableList()
    filter { it.appointment != null }.sortedBy { it.lineIndex ?: Int.MAX_VALUE }.forEach { entry ->
        val stamp = requireNotNull(entry.appointment).inlineDate()
        val body = entry.text.takeUnless { it.isBlank() || it.trim() in lines }
        val index = entry.lineIndex?.coerceIn(0, result.size) ?: result.size
        result.addAll(index, (stamp + (body?.let { " $it" } ?: "")).lines())
    }
    return result.joinToString("\n")
}

private val datePrefix = Regex("""^(\d{2}\.\d{2}\.\d{4})(?: (\d{2}):(\d{2}))?(?: |$)""")

// Resolve unchanged dates first so that deleting one line never moves its reminder to another date.
internal fun List<HistoryEntry>.editedComment(text: String, locateDates: Boolean = false): List<HistoryEntry> {
    if (!locateDates && text == commentText()) return this
    val dates = filter { it.appointment != null }
    if (dates.isEmpty()) return withNoteText(text)
    val lines = text.lines()
    val oldNote = noteText().lines().map { it.trim() }.toSet()
    val used = mutableSetOf<Int>()
    val matches = mutableMapOf<Int, Int>()
    for (i in dates.indices.reversed()) {
        val entry = dates[i]
        val stamp = requireNotNull(entry.appointment).inlineDate()
        val found = lines.indices.filter { it !in used && (lines[it] == stamp || lines[it].startsWith("$stamp ")) }
        val index = entry.lineIndex?.takeIf { it in found } ?: found.lastOrNull() ?: continue
        matches[i] = index
        used.add(index)
    }
    val updated = dates.mapIndexedNotNull { i, entry ->
        val oldSlot = requireNotNull(entry.appointment)
        val index = matches[i] ?: entry.lineIndex?.takeIf { it in lines.indices && it !in used }
            ?: return@mapIndexedNotNull null
        val line = lines[index]
        val slot = if (i in matches) oldSlot else {
            val prefix = datePrefix.find(line)?.value?.trim() ?: return@mapIndexedNotNull null
            val parsed = Appointment.suggestions(prefix).singleOrNull() ?: return@mapIndexedNotNull null
            if (parsed.inlineDate() != prefix || (oldSlot.time != null && parsed.time == null)) return@mapIndexedNotNull null
            used.add(index)
            parsed
        }
        val description = line.removePrefix(slot.inlineDate()).trimStart()
        val old = entry.text
        val body = when {
            description.isEmpty() && old.trim() in oldNote -> old
            '\n' in old && description == old.substringBefore('\n') &&
                lines.drop(index + 1).take(old.lines().size - 1) == old.lines().drop(1) -> {
                for (offset in 1 until old.lines().size) used.add(index + offset)
                old
            }
            else -> description
        }
        entry.copy(text = body, appointment = slot, lineIndex = index)
    }
    val notes = lines.filterIndexed { index, _ -> index !in used }.joinToString("\n")
    return filter { it.appointment == null }.withNoteText(notes) + updated
}

internal fun List<HistoryEntry>.insertAppointment(
    text: String, cursor: Int, excerpt: String, slot: Appointment, repeat: Repeat = Repeat.NONE
): List<HistoryEntry> {
    val index = if (text.isEmpty()) 0 else text.take(cursor).count { it == '\n' } + 1
    val entries = editedComment(text, locateDates = true).map { entry ->
        val old = entry.lineIndex
        if (old != null && old >= index) entry.copy(lineIndex = old + 1) else entry
    }
    val description = excerpt.trim().takeIf { value ->
        value.isNotEmpty() && text.lineSequence().any { it.trim() == value } &&
            none { entry -> entry.appointment?.inlineDate()?.let { value.startsWith(it) } == true }
    }.orEmpty()
    return entries + HistoryEntry(description, appointment = slot, lineIndex = index, repeat = repeat)
}

internal fun List<HistoryEntry>.noteText() =
    asReversed().filter { it.appointment == null }.joinToString("\n\n") { it.text }

// Keep unchanged sections and their timestamps, even when a note contains blank lines.
internal fun List<HistoryEntry>.withNoteText(text: String): List<HistoryEntry> {
    if (text == noteText()) return this
    val notes = indices.reversed().filter { this[it].appointment == null }
    if (text.isBlank()) return filter { it.appointment != null }
    if (notes.isEmpty()) return this + HistoryEntry(text)
    var first = 0
    var last = notes.lastIndex
    var remaining = text
    while (first < last) {
        val prefix = this[notes[first]].text + "\n\n"
        if (!remaining.startsWith(prefix)) break
        remaining = remaining.removePrefix(prefix)
        first++
    }
    while (first < last) {
        val suffix = "\n\n" + this[notes[last]].text
        if (!remaining.endsWith(suffix)) break
        remaining = remaining.removeSuffix(suffix)
        last--
    }
    val result = toMutableList()
    val parts = remaining.split("\n\n")
    if (parts.size == last - first + 1) {
        parts.forEachIndexed { offset, part ->
            val index = notes[first + offset]
            result[index] = this[index].copy(text = part)
        }
    } else {
        val index = notes[first]
        result[index] = this[index].copy(text = remaining)
        for (i in first + 1..last) result.removeAt(notes[i])
    }
    return result
}
