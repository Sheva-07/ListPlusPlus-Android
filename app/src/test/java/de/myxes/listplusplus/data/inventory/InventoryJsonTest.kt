package de.myxes.listplusplus.data.inventory

import de.myxes.listplusplus.data.backup.BackupArchive
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.testing.read
import de.myxes.listplusplus.testing.reload
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate

class InventoryJsonTest {
    @Test fun sharedBackupKeepsBothReferences(@TempDir dir: File) {
        val inventory = Inventory()
        inventory.createItem("Test", listOf(inventory.createTag("Fach")))
        val archive = File(dir, "test.zip")
        BackupArchive.write(InventoryJson.write(inventory), archive, listOf(dir))
        val copy = read(BackupArchive.read(archive, destination = null))
        assertSame(copy.items.single(), copy.tags.single().items.single())
    }

    /** Earlier versions had reminders. Their values stay in the document. */
    @Test fun remindersAreKeptAndDefaultToNone() {
        val entry = HistoryEntry("Test", appointment = Appointment(LocalDate.of(2027, 3, 28)), reminder = "HOUR")
        val rows = InventoryJson.writeHistory(listOf(entry))
        assertEquals("HOUR", rows.getJSONObject(0).getString("reminder"))
        assertEquals(entry, InventoryJson.readHistory(rows).single())
        rows.getJSONObject(0).put("reminder", "NONE")
        assertNull(InventoryJson.readHistory(rows).single().reminder)
        rows.getJSONObject(0).remove("reminder")
        assertNull(InventoryJson.readHistory(rows).single().reminder)
        rows.getJSONObject(0).put("reminder", "SOMETIMES")
        assertThrows(IllegalArgumentException::class.java) { InventoryJson.readHistory(rows) }
    }

    @Test fun largeItemIdsAreSortedByNumber() {
        val inventory = Inventory()
        inventory.reserveIds(999)
        inventory.createItem("A")
        inventory.createItem("B")
        assertEquals(listOf("999", "1000"), reload(inventory).items.map { it.id })
    }

    @Test fun contradictingDocumentsAreRejected() {
        val inventory = Inventory()
        inventory.createItem("Test", listOf(inventory.createTag("Tag")))
        fun rejects(change: (header: JSONObject, tag: JSONObject) -> Unit) {
            val data = JSONArray(InventoryJson.write(inventory))
            val header = data.getJSONObject(0)
            change(header, header.getJSONArray("tags").getJSONObject(0))
            assertThrows(IllegalArgumentException::class.java) { InventoryJson.read(data) }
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
