package de.myxes.listplusplus.domain.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One entry of the list. [creationDate] is stored as "31-12-2026". */
class Item(
    id: String,
    var name: String,
    val creationDate: String = LocalDate.now().format(creationFormat),
    val photoPathList: MutableList<String> = mutableListOf()
) {
    val id = formatId(id.toInt())

    /** The notes and appointments that together form the comment. */
    val history = mutableListOf<HistoryEntry>()

    companion object {
        private val creationFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy")

        fun formatId(number: Int): String = String.format(Locale.ROOT, "%03d", number)
    }
}
