package de.myxes.listplusplus.data.lists

import de.myxes.listplusplus.data.backup.BackupArchive
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.ListData
import de.myxes.listplusplus.testing.read
import de.myxes.listplusplus.testing.reload
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate

class ListJsonTest {
    @Test fun sharedBackupKeepsBothReferences(@TempDir dir: File) {
        val lists = ListData()
        lists.createItem("Test", listOf(lists.createTag("Fach")))
        val archive = File(dir, "test.zip")
        BackupArchive.write(ListJson.write(lists), archive, listOf(dir))
        val copy = read(BackupArchive.read(archive, destination = null))
        assertSame(copy.items.single(), copy.tags.single().items.single())
    }

    /** Earlier versions had reminders. Their values stay in the document. */
    @Test fun remindersAreKeptAndDefaultToNone() {
        val entry = HistoryEntry("Test", appointment = Appointment(LocalDate.of(2027, 3, 28)), reminder = "HOUR")
        val rows = ListJson.writeHistory(listOf(entry))
        assertEquals("HOUR", rows.getJSONObject(0).getString("reminder"))
        assertEquals(entry, ListJson.readHistory(rows).single())
        rows.getJSONObject(0).put("reminder", "NONE")
        assertNull(ListJson.readHistory(rows).single().reminder)
        rows.getJSONObject(0).remove("reminder")
        assertNull(ListJson.readHistory(rows).single().reminder)
        rows.getJSONObject(0).put("reminder", "SOMETIMES")
        assertThrows(IllegalArgumentException::class.java) { ListJson.readHistory(rows) }
    }

    @Test fun largeItemIdsAreSortedByNumber() {
        val lists = ListData()
        lists.reserveIds(999)
        lists.createItem("A")
        lists.createItem("B")
        assertEquals(listOf("999", "1000"), reload(lists).items.map { it.id })
    }

    @Test fun contradictingDocumentsAreRejected() {
        val lists = ListData()
        lists.createItem("Test", listOf(lists.createTag("Tag")))
        fun rejects(change: (header: JSONObject, tag: JSONObject) -> Unit) {
            val data = JSONArray(ListJson.write(lists))
            val header = data.getJSONObject(0)
            change(header, header.getJSONArray("tags").getJSONObject(0))
            assertThrows(IllegalArgumentException::class.java) { ListJson.read(data) }
        }
        rejects { _, tag -> tag.getJSONArray("itemids").put("404") }
        rejects { _, tag -> tag.getJSONArray("itemids").put("000") }
        rejects { _, tag -> tag.put("itemOrder", JSONArray(listOf("000", "000"))) }
        rejects { _, tag -> tag.put("packed", JSONArray(listOf("404"))) }
        rejects { _, tag -> tag.put("name", " ") }
        rejects { _, tag -> tag.put("id", "000") }
        rejects { header, _ -> header.getJSONObject("inventory").put("itemids", JSONArray()) }
        rejects { header, _ -> header.put("version", 4) }
    }
}
