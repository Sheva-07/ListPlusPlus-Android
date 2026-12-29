package de.myxes.listplusplus

import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.domain.Appointment
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Reminder
import de.myxes.listplusplus.domain.commentText
import de.myxes.listplusplus.domain.editedComment
import de.myxes.listplusplus.domain.insertAppointment
import de.myxes.listplusplus.domain.numericTime
import de.myxes.listplusplus.domain.phoneNumbers
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.LocalDate
import java.time.LocalTime

class CommentDocumentTest {
    @Test fun phoneLinesKeepFormattingAndExcludeDates() {
        val notes = "Tel. +49 (30) 123-45\nMobil: 0176 43210\nTel. 112\nTel. 112\n0405551234"
        assertEquals(listOf("+49 (30) 123-45", "0176 43210", "112", "0405551234"), notes.phoneNumbers())
        assertTrue("04.04.2027 09:15\n01.04.2027\nTel. \n4 Socken".phoneNumbers().isEmpty())
    }

    @Test fun newEntriesOmitCreationTimestamp() {
        val rows = InventoryCodec.encodeHistory(listOf(HistoryEntry("Notiz"), HistoryEntry("Training", appointment = date)))
        assertFalse(rows.getJSONObject(0).has("created"))
        assertFalse(rows.getJSONObject(1).has("created"))
        assertEquals("14:30", rows.getJSONObject(1).getString("time"))
    }

    @Test fun olderTimestampSurvivesSaving() {
        val rows = JSONArray("""[{"text":"Notiz","created":"2026-12-15T21:40:15"}]""")
        val saved = InventoryCodec.encodeHistory(InventoryCodec.decodeHistory(rows))
        assertEquals("2026-12-15T21:40:15", saved.getJSONObject(0).getString("created"))
    }

    private val date = Appointment(LocalDate.of(2026, 12, 17), LocalTime.of(14, 30))
    private val entry = HistoryEntry("Training", appointment = date, reminder = Reminder.HOUR, lineIndex = 1)
    private val entries = listOf(HistoryEntry("Training\nSchuhe"), entry)

    @Test fun inlineDateSurvivesJson() {
        val json = InventoryCodec.encodeHistory(entries)
        assertEquals("comment", json.getJSONObject(0).getString("type"))
        val row = json.getJSONObject(1)
        assertEquals("appointment", row.getString("type"))
        assertEquals("2026-12-17", row.getString("date"))
        assertEquals("14:30", row.getString("time"))
        val restored = InventoryCodec.decodeHistory(JSONArray(json.toString()))
        assertEquals(entries, restored)
        assertEquals("Training\n17.12.2026 14:30\nSchuhe", restored.commentText())
    }

    @Test fun editDateRetainsReminder() {
        val changed = entries.editedComment("Training\n18.12.2026 18:05\nSchuhe")
        assertEquals(Reminder.HOUR, changed.last().reminder)
        assertEquals("18.12.2026 18:05", changed.last().appointment?.inlineDate())
    }

    @Test fun ordinaryDatesRemainPlainText() {
        val notes = listOf(HistoryEntry("Hinweis"))
        assertNull(notes.editedComment("17.12.2026 14:30").single().appointment)
    }

    @Test fun preserveLinesAfterDate() {
        val text = "Vorher\n" + entries.commentText() + "\nNoch eine Zeile"
        assertEquals(text, entries.editedComment(text).commentText())
    }

    @Test fun removeDateKeepsNotes() {
        val saved = entries.editedComment("Training\nSchuhe")
        assertEquals(entries.take(1), saved)
    }

    @Test fun legacyEntryWithoutType() {
        val rows = JSONArray("""[{"text":"Test","date":"2026-12-17","time":"14:30"}]""")
        assertEquals("17.12.2026 14:30 Test", InventoryCodec.decodeHistory(rows).commentText())
    }

    @ParameterizedTest @ValueSource(strings = ["00:00", "09:05", "23:59", "12:30"])
    fun validTime(value: String) {
        assertEquals(LocalTime.parse(value), numericTime(value.take(2), value.takeLast(2)))
    }

    @ParameterizedTest @ValueSource(strings = ["24:00", "12:60", "99:99", ":30", "08:", "01:1", "x:02"])
    fun invalidTime(value: String) {
        assertNull(numericTime(value.substringBefore(':'), value.substringAfter(':')))
    }

    @Test fun appendAfterExistingDateDoesNotCopyIt() {
        val old = listOf(HistoryEntry("Training"), entry.copy(lineIndex = null))
        val text = old.commentText()
        val added = old.insertAppointment(text, text.length, date.inlineDate(), date.copy(time = LocalTime.NOON))
        val restored = InventoryCodec.decodeHistory(InventoryCodec.encodeHistory(added))
        assertEquals("Training\n17.12.2026 14:30\n17.12.2026 12:00", restored.commentText())
        assertEquals("", restored.last().text)
        assertEquals(Reminder.HOUR, restored[1].reminder)
    }

    @Test fun insertAfterFirstLine() {
        val text = entries.commentText()
        val saved = entries.insertAppointment(text, 3, "Training", date.copy(time = LocalTime.NOON))
        assertEquals("Training\n17.12.2026 12:00\n17.12.2026 14:30\nSchuhe", saved.commentText())
    }
}
