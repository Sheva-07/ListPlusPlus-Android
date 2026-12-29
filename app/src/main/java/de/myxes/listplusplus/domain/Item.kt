package de.myxes.listplusplus.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

class Item(
    id: String,
    var name: String,
    comment: String,
    val creationDate: String,
    val photoPathList: MutableList<String>
) {
    val id = Category.formatId(id.toInt())
    val history = arrayListOf<HistoryEntry>()

    /** The history as one text. Setting it replaces the history with a single note. */
    var comment: String
        get() = history.commentText()
        set(value) {
            history.clear()
            if (value.isNotEmpty()) history.add(HistoryEntry(value))
        }

    init { this.comment = comment }

    /** Creates an item with the next free ID inside [category]. */
    constructor(name: String, category: Category) :
        this(category.allocateItemId(), name, comment = "", LocalDate.now().format(creationFormat), arrayListOf()) {
        category.addItem(this)
    }

    private companion object {
        val creationFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    }
}
