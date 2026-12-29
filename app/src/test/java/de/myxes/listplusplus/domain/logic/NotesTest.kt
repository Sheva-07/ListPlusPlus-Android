package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.testing.reload
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate
import java.time.LocalTime

class NotesTest {
    @Test fun appointmentPreviewShowsSharedLineOnlyOnce() {
        val item = Item("0", "Halle")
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
        assertEquals(result, InventoryJson.readHistory(InventoryJson.writeHistory(result)))
    }

    @Test fun changingMiddleNotePreservesAdjacentTimestamps() {
        val notes = listOf(HistoryEntry("A"), date, HistoryEntry("B"), HistoryEntry("C"))
        assertEquals(listOf(notes[0], date, notes[2].copy(text = "X"), notes[3]),
            notes.withNoteText("C\n\nX\n\nA"))
    }

    @Test fun clearingNotesLeavesAppointmentOnly() {
        val inventory = Inventory()
        val item = inventory.createItem("Arzt")
        item.history.addAll(listOf(date, HistoryEntry("privat")).withNoteText(""))
        val saved = reload(inventory).items.single()
        assertEquals(listOf(date), saved.history)
        assertEquals("", saved.history.noteText())
        assertFalse(saved.comment.contains("privat"))
    }

    @Test fun longCommentRoundTrip() {
        val inventory = Inventory()
        val text = "Training 🏃\n\n".repeat(3000)
        inventory.createItem("Lang").history.add(HistoryEntry(text))
        val saved = reload(inventory).items.single()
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
}
