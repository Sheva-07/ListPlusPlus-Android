package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.domain.model.Tag
import java.time.format.DateTimeFormatter

/** An index of all names, tags and comments. It stores nothing, the last search terms are kept in the settings. */
class InventorySearch(inventory: Inventory) {
    /** A matching note or appointment of [item]. [excerpt] starts shortly before the first match. */
    data class Comment(val item: Item, val excerpt: String)

    /** [items] are those whose name contains every search term. */
    data class Results(
        val items: List<Item> = emptyList(),
        val tags: List<Tag> = emptyList(),
        val comments: List<Comment> = emptyList()
    )

    private class Note(val entry: HistoryEntry, val text: String)
    private class Row(val item: Item, val name: String, val tags: List<String>, val notes: List<Note>)

    private val tags = inventory.tags.toList()
    private val rows = inventory.items.map { item ->
        Row(item, item.name.lowercase(), inventory.tagsOf(item).map { it.name }, item.history.asReversed().map(::index))
    }

    // Appointments are also found by the other ways to write their date.
    private fun index(entry: HistoryEntry): Note {
        val date = entry.appointment?.date
        val words = listOfNotNull(
            entry.heading(), entry.text, date?.toString(), date?.format(shortDate), date?.let { "Termin" }
        )
        return Note(entry, words.joinToString(" ").lowercase())
    }

    fun find(input: String): Results {
        if (input.isBlank()) return Results()
        val terms = input.trim().lowercase().split(whitespace)
        val named = mutableListOf<Item>()
        val comments = mutableListOf<Comment>()
        for (row in rows) {
            val remaining = terms.filterNot { it in row.name }
            if (remaining.isEmpty()) named.add(row.item)
            // A note has to contain one of the terms. The others may be in the name or in a tag of its entry.
            row.notes.filter { note ->
                terms.any { it in note.text } && remaining.all { term ->
                    term in note.text || row.tags.any { it.contains(term, ignoreCase = true) }
                }
            }.mapTo(comments) { Comment(row.item, excerpt(it.entry, terms)) }
        }
        return Results(
            items = named,
            tags = tags.filter { tag -> terms.all { tag.name.contains(it, ignoreCase = true) } },
            comments = comments
        )
    }

    private fun excerpt(entry: HistoryEntry, terms: List<String>): String {
        val body = entry.text.replace(whitespace, " ")
        val match = terms.map { body.indexOf(it, ignoreCase = true) }.filter { it >= 0 }.minOrNull() ?: 0
        val start = (match - LEAD).coerceAtLeast(0)
        val text = (if (start > 0) "…" else "") + body.drop(start).take(LENGTH)
        val heading = entry.heading().takeIf { entry.created != null || entry.appointment != null }
        return listOfNotNull(heading, text).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private companion object {
        const val LEAD = 18
        const val LENGTH = 100
        val whitespace = Regex("\\s+")
        val shortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.uuuu")
    }
}
