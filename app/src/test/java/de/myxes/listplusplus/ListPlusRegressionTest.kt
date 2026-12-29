package de.myxes.listplusplus

import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.domain.Appointment
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.InventorySearch
import de.myxes.listplusplus.domain.Item
import de.myxes.listplusplus.domain.noteText
import de.myxes.listplusplus.domain.withNoteText
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate
import java.time.LocalTime

class ListPlusRegressionTest {
    @Test fun appointmentPreviewShowsSharedLineOnlyOnce() {
        val item = Item("Halle", Category())
        item.history.add(HistoryEntry("Schuhe\nTraining"))
        item.history.add(HistoryEntry("Training", appointment = Appointment(LocalDate.of(2028, 1, 1), LocalTime.NOON)))
        val preview = item.comment
        assertEquals(1, preview.lines().count { it == "Training" })
        assertTrue(preview.contains("12:00"))
        assertEquals("Schuhe\nTraining", item.history.noteText())
    }

    private val today = LocalDate.of(2028, 1, 31)
    private val date = HistoryEntry("Kontrolle", appointment = Appointment(today, LocalTime.NOON))

    @ParameterizedTest
    @ValueSource(strings = ["", "ÄÖÜ ß 🏖️", "Erste\n\nZweite", "vorne\n", "\nAnfang", "a\n\n\nb", "  Rand  ", "Punkt \"A\""])
    fun editBetweenAppointments(text: String) {
        val completed = date.copy(done = true)
        val before = listOf(date, HistoryEntry("alt", null), completed, HistoryEntry("neu"))
        val result = before.withNoteText(text)
        assertEquals(text, result.noteText())
        assertEquals(listOf(date, completed), result.filter { it.appointment != null })
        assertSame(result, result.withNoteText(text))
        assertEquals(result, InventoryCodec.decodeHistory(InventoryCodec.encodeHistory(result)))
    }

    @Test fun changingMiddleNotePreservesAdjacentTimestamps() {
        val notes = listOf(HistoryEntry("A"), date, HistoryEntry("B"), HistoryEntry("C"))
        assertEquals(listOf(notes[0], date, notes[2].copy(text = "X"), notes[3]),
            notes.withNoteText("C\n\nX\n\nA"))
    }

    @Test fun clearingNotesLeavesAppointmentOnly() {
        val root = Category()
        val item = Item("Arzt", root)
        item.history.addAll(listOf(date, HistoryEntry("privat")).withNoteText(""))
        val saved = reload(root).allItems.single()
        assertEquals(listOf(date), saved.history)
        assertEquals("", saved.history.noteText())
        assertFalse(saved.comment.contains("privat"))
    }

    @Test fun longCommentRoundTrip() {
        val root = Category()
        val text = "Training 🏃\n\n".repeat(3000)
        Item("Lang", root).history.add(HistoryEntry(text))
        val saved = reload(root).allItems.single()
        assertEquals(text, saved.history.noteText())
        assertEquals(text, saved.comment)
    }

    @ParameterizedTest
    @CsvSource("31.12.2029,2029-12-31", "29.02.2028,2028-02-29", "1.2.2028,2028-02-01")
    fun calendarBoundaries(input: String, expected: String) {
        assertEquals(listOf(Appointment(LocalDate.parse(expected))), Appointment.suggestions(input))
    }

    @ParameterizedTest
    @ValueSource(strings = ["29.02.2027", "31.04.2028", "00.01.2028", "31.01.2028 24:00",
        "31.01.2028 12:60", "31.01.2028 99 Uhr", "heute", "MORGEN", "übermorgen", "in 2 Wochen"])
    fun rejectInvalidSuggestions(text: String) {
        assertTrue(Appointment.suggestions(text).isEmpty())
    }

    @Test fun repeatedDateDoesNotDuplicateSuggestion() {
        assertEquals(listOf(Appointment(today, LocalTime.MIDNIGHT)),
            Appointment.suggestions("31.01.2028 0 Uhr, 31.01.2028 00:00"))
    }

    @Test fun upcomingUntilEndOfMinute() {
        val slot = Appointment(today, LocalTime.NOON)
        assertFalse(slot.past(today.atTime(12, 0, 59)))
        assertTrue(slot.past(today.atTime(12, 1)))
    }

    @Test fun allDayAppointmentStaysUntilMidnight() {
        val slot = Appointment(today)
        assertFalse(slot.past(today.atTime(LocalTime.MAX)))
        assertTrue(slot.past(today.plusDays(1).atStartOfDay()))
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 7, 8, 25, 101])
    fun sharedItemsRetainIdentityOrderAndPacking(count: Int) {
        val root = Category()
        val first = Category("Sport", root)
        val second = Category("Strand", root)
        first.isPackingEnabled = true
        repeat(count) { i -> second.addItem(Item("Handtuch $i", first)) }
        first.restorePacked(first.allItems.filterIndexed { i, _ -> i % 2 == 0 }.map { it.id })
        val saved = reload(root)
        val (a, b) = saved.subcategory
        assertEquals(count, saved.allItems.size)
        assertEquals(first.allItems.map { it.id }, a.allItems.map { it.id })
        val other = b.allItems.associateBy { it.id }
        a.allItems.forEach { item ->
            assertSame(item, other[item.id])
            assertEquals(item.name.substringAfterLast(" ").toInt() % 2 == 0, item.id in a.packedIds)
            assertFalse(item.id in b.packedIds)
        }
        assertEquals(count, InventorySearch(InventoryCodec.loadTags(JSONArray(InventoryCodec.encode(root)))).find("handtuch").items.size)
    }

    @Test fun cannotRemoveLastTagAccidentally() {
        val root = Category()
        val tag = Category("Sport", root)
        val item = Item("Ball", tag)
        assertThrows(IllegalArgumentException::class.java) { root.assign(item, emptyList()) }
        assertSame(item, tag.allItems.single())
    }

    @Test fun sameNameDifferentTagsSurviveRepeatedSave() {
        val root = Category()
        val a = Category("Sport", root)
        val b = Category("Strand", root)
        val first = Item("Handtuch", a)
        val second = Item("Handtuch", b)
        root.assign(first, listOf(a, b))
        val saved = reload(reload(root))
        assertEquals(setOf(first.id, second.id), saved.allItems.map { it.id }.toSet())
        assertEquals(2, saved.memberships(saved.allItems.single { it.id == first.id }).size)
    }
}
