package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.data.backup.BackupArchive
import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.testing.read
import de.myxes.listplusplus.testing.reload
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class AgendaTest {
    @Test fun existingNoteCanBeEditedAndClearedWithoutChangingAppointments() {
        val old = HistoryEntry("Alt\n\nAbsatz", null)
        val date = HistoryEntry("Termin", appointment = Appointment(today))
        val recent = HistoryEntry("Neu")
        val entries = listOf(old, date, recent)
        assertEquals("Neu\n\nAlt\n\nAbsatz", entries.noteText())
        assertSame(entries, entries.withNoteText(entries.noteText()))
        val changed = entries.withNoteText("Neu\n\nAlt\n\nAbsatz ergänzt")
        assertEquals(listOf(old.copy(text = old.text + " ergänzt"), date, recent), changed)
        assertEquals(listOf(date), changed.withNoteText(""))
        assertEquals("Erste Notiz", listOf(date).withNoteText("Erste Notiz").noteText())
    }

    @Test fun scrollablePreviewIncludesAllEntriesNewestFirst() {
        val item = Item("0", "Test")
        for (i in 1..5) item.history.add(HistoryEntry("Notiz $i"))
        val preview = item.comment
        assertEquals((5 downTo 1).map { "Notiz $it" }, preview.lines().filter { it.startsWith("Notiz ") })
    }

    private val today = LocalDate.of(2026, 12, 14)
    private val now = today.atTime(11, 0, 30)
    private fun detect(text: String) = Appointment.suggestions(text)

    @Test fun germanDatesAndTimes() {
        assertEquals(listOf(Appointment(today.plusWeeks(2), LocalTime.of(10, 30))),
            detect("Kontrolle am 28.12.2026 um 10:30 Uhr."))
        assertEquals(listOf(Appointment(today, LocalTime.of(9, 0))), detect("14.12.2026 9 Uhr"))
        assertEquals(Appointment(today), detect("14.12.2026").single())
    }

    @Test fun relativeWordsAreNotDates() {
        for (text in listOf("heute", "Morgen 9 Uhr", "übermorgen", "in 2 Wochen, in 4 Monaten und in 2 Jahren"))
            assertTrue(detect(text).isEmpty(), text)
        assertEquals(listOf(today), detect("heute oder 14.12.2026").map { it.date })
    }

    @Test fun invalidDatesDoNotGenerateAppointments() {
        for (text in listOf("31.02.2027", "29.02.2025", "28.12.2026 um 26:15", "Beispiel")) {
            assertTrue(detect(text).isEmpty(), text)
        }
    }

    @Test fun upcomingPastAndCompleted() {
        val item = Item("0", "Test")
        fun add(text: String, slot: Appointment, done: Boolean = false) {
            item.history.add(HistoryEntry(text, now, slot, done))
        }
        add("later", Appointment(today.plusDays(1)))
        add("earlier", Appointment(today, LocalTime.of(10, 59)))
        add("all-day", Appointment(today))
        add("now", Appointment(today, LocalTime.of(11, 0)))
        add("done", Appointment(today.plusDays(3)), true)
        val items = listOf(item, item)
        assertEquals(listOf("all-day", "now", "later"), appointments(items, Period.UPCOMING, now).map { it.entry.text })
        assertEquals(listOf("done", "earlier"), appointments(items, Period.PAST, now).map { it.entry.text })
        assertEquals(5, appointments(items, Period.ALL, now).size)
    }

    @Test fun typedDatesAppearInAgendaWithoutChangingTheNote() {
        val inventory = Inventory()
        val item = inventory.createItem("Zahnarzt")
        val note = "1.1.20 Alt\n20.11.28 10:00 Kontrolle bis 31.08.2029\nGekauft am 12.06.2025"
        item.comment = note
        val all = appointments(inventory.items, Period.ALL, now)
        assertEquals(listOf(Appointment(LocalDate.of(2020, 1, 1)),
            Appointment(LocalDate.of(2028, 11, 20), LocalTime.of(10, 0))), all.map { it.slot })
        assertEquals(listOf("Alt", "Kontrolle bis 31.08.2029"), all.map { it.entry.text })
        assertEquals(1, appointments(inventory.items, Period.UPCOMING, now).size)
        assertEquals(1, appointments(inventory.items, Period.PAST, now).size)
        assertEquals(note, item.comment)
    }

    @Test fun typedTimesInProseFollowEditsAndDeletionAcrossReloads() {
        val inventory = Inventory()
        val item = inventory.createItem("Test")
        item.comment = "Am 18.11.2028 um 9:15 und am 19.11.2028 12:45"
        fun slots() = appointments(reload(inventory).items,
            Period.ALL, now).map { it.slot.inlineDate() }
        assertEquals(listOf("18.11.2028 09:15", "19.11.2028 12:45"), slots())
        item.comment = "Am 18.11.2028 um 10:30"
        assertEquals(listOf("18.11.2028 10:30"), slots())
        item.comment = "Am 18.11.2028"
        assertTrue(slots().isEmpty())
    }

    @Test fun onlyValidDatesAtColumnZeroCount() {
        val item = Item("0", "Handtuch")
        item.comment = " 12.06.2025\n\t12.06.2025\n- 12.06.2025\n31.02.2027 oder 01.03.2027\n" +
            "28.12.2026 um 26:15\nKosten 25 Euro\r\n14.12.26 um 9 Uhr Abholung"
        val row = appointments(listOf(item), Period.ALL, now).single()
        assertEquals(Appointment(today, LocalTime.of(9, 0)), row.slot)
        assertEquals("Abholung", row.entry.text)
    }

    @Test fun savedAppointmentIsNotListedTwice() {
        val inventory = Inventory()
        val item = inventory.createItem("Zahnarzt")
        item.history.add(HistoryEntry("20.11.2028 10:00 Notiz"))
        item.history.add(HistoryEntry("", appointment = Appointment(LocalDate.of(2028, 11, 20), LocalTime.of(10, 0)), lineIndex = 1))
        assertEquals(1, appointments(inventory.items, Period.ALL, now).size)
    }

    @Test fun historySurvivesArchive(@TempDir dir: File) {
        val inventory = Inventory()
        val item = inventory.createItem("Test")
        inventory.assign(item, listOf(inventory.createTag("Fach")))
        item.history.add(HistoryEntry("Notiz", now))
        item.history.add(HistoryEntry("1", now, Appointment(today), true))
        item.history.add(HistoryEntry("", now, Appointment(today.plusYears(2), LocalTime.NOON)))
        val file = dir.resolve("test.zip")
        BackupArchive.write(InventoryJson.write(inventory), file, listOf(dir))
        val restored = read(BackupArchive.read(file, destination = null))
        assertEquals(item.history, restored.items.single().history)
        assertEquals(2, appointments(restored.items, Period.ALL, now).size)
        assertSame(restored.items.single(), restored.tags.single().items.single())
    }

    @Test fun editedOrDeletedAppointmentsLeaveNoGhosts() {
        val inventory = Inventory()
        val item = inventory.createItem("Test")
        val entry = HistoryEntry("Notiz", now, Appointment(today))
        item.history.add(entry)
        item.history[0] = entry.copy(appointment = Appointment(today.plusDays(1)))
        assertEquals(today.plusDays(1), appointments(inventory.items, Period.ALL, now).single().slot.date)
        item.history.clear()
        val restored = reload(inventory)
        assertTrue(appointments(restored.items, Period.ALL, now).isEmpty())
    }
}
