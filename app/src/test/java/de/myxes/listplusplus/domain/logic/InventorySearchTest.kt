package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime

class InventorySearchTest {
    private val inventory = Inventory()
    private val sport = inventory.createTag("Sport")
    private val towel = inventory.createItem("Handtuch", listOf(sport, inventory.createTag("Strand")))

    init {
        towel.history.add(
            HistoryEntry("Kontrolle", appointment = Appointment(LocalDate.of(2028, 3, 5), LocalTime.of(9, 15)))
        )
        towel.history.add(HistoryEntry("Zweite Notiz"))
    }

    private val appointment = InventorySearch.Comment(towel, "Termin · 05.03.2028 · 09:15 Uhr · Kontrolle")
    private fun find(query: String) = InventorySearch(inventory).find(query)

    @Test fun tagsAreFoundByTheirName() {
        val result = find("SPORT")
        assertEquals(listOf(sport), result.tags)
        // An entry is not a hit only because one of its tags is.
        assertTrue(result.items.isEmpty())
        assertTrue(result.comments.isEmpty())
    }

    @Test fun nothingIsFoundWithoutATerm() {
        assertEquals(InventorySearch.Results(), find(""))
        assertEquals(InventorySearch.Results(), find("  "))
        assertEquals(InventorySearch.Results(), find("unbekannt"))
    }

    @Test fun namesTagsAndEveryMatchingNoteAreListedSeparately() {
        val tag = inventory.createTag("Reise")
        val bag = inventory.createItem("Reisetasche", listOf(tag))
        bag.history.add(HistoryEntry("Reise nach Bonn"))
        bag.history.add(HistoryEntry("Reise nach Berlin"))
        val result = find("Reise")
        assertEquals(listOf(tag), result.tags)
        assertEquals(listOf(bag), result.items)
        // The newest note comes first.
        assertEquals(listOf("Reise nach Berlin", "Reise nach Bonn"), result.comments.map { it.excerpt })
        assertTrue(result.comments.all { it.item === bag })
    }

    @Test fun appointmentsAreFoundByDateAndTime() {
        for (query in listOf("5.3.2028", "05.03.2028", "2028-03-05", "09:15", "Termin")) {
            assertEquals(listOf(appointment), find(query).comments, query)
        }
    }

    @Test fun termsCanBeSpreadOverNameTagsAndNote() {
        val direct = inventory.createItem("Kontrolle")
        assertEquals(listOf(direct), find("Kontrolle").items)
        assertEquals(listOf(appointment), find(" handTuch   KONTROLLE ").comments)
        assertEquals(listOf(appointment), find("Sport Kontrolle").comments)
        assertTrue(find("Sport unbekannt").comments.isEmpty())
    }

    @Test fun excerptStartsShortlyBeforeTheMatch() {
        towel.comment = "x".repeat(300) + " Prüfwort"
        assertEquals("…" + "x".repeat(17) + " Prüfwort", find("prüfwort").comments.single().excerpt)
    }
}
