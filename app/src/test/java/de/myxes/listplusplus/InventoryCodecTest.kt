package de.myxes.listplusplus

import de.myxes.listplusplus.data.BackupArchive
import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.domain.Appointment
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Item
import de.myxes.listplusplus.domain.Reminder
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate

class InventoryCodecTest {
    @Test fun legacyReferencesKeepNumericOrder() {
        val root = InventoryCodec.decode(JSONArray("""[
            {"categories":[{"id":"000","name":"Main","itemids":[]},
              {"id":"000000","name":"Sport","itemids":["001","000"]}]},
            {"items":[{"id":"000","name":"A","comment":"x","creationDate":"01-01-2020","photoPath":"img.jpg"},
              {"id":"001","name":"B","comment":"","creationDate":"02-01-2020","photoPathList":[]}]}
        ]"""))
        assertEquals(listOf("A","B"), root.subcategory.single().allItems.map { it.name })
        assertEquals("img.jpg", reload(root).allItems.first().photoPathList.single())
    }

    @Test fun sharedEditsAndIndependentOrderSurviveReload() {
        val root = Category()
        val a = Category("Strand", root)
        val b = Category("Sport", root)
        val towel = Item("Handtuch", a)
        val bottle = Item("Flasche", a)
        b.addItem(towel)
        b.addItem(towel)
        b.addItem(bottle)
        b.restoreOrder(listOf(bottle.id, towel.id))
        val loaded = reload(root)
        assertEquals(2, loaded.allItems.size)
        val first = loaded.subcategory.first().allItems
        val second = loaded.subcategory.last().allItems
        assertSame(first[0], second[1])
        second[1].comment = "Test"
        assertEquals("Test", first[0].comment)
        assertEquals("000", loaded.allItems.first().id)
        assertEquals("001", second.first().id)
    }

    @Test fun noOrphansAndNoIdReuse() {
        val root = Category()
        val child = Category("Fach", root)
        val a = Item("A", child)
        root.assign(a, listOf(root, child))
        assertThrows(IllegalArgumentException::class.java) { root.assign(a, emptyList()) }
        root.assign(a, listOf(root))
        assertTrue(child.allItems.isEmpty())
        val removed = Item("B", child)
        root.subcategory.remove(child)
        val copy = reload(root)
        assertEquals("A", copy.allItems.single().name)
        assertNotEquals(removed.id, Item("C", copy).id)
    }

    @Test fun nestedFoldersKeepTheirAssignments() {
        val root = Category()
        val a = Category("A", root)
        val b = Category("B", root)
        val c = Category("C", b)
        val d = Category("D", c)
        val item = Item("Test", d)
        a.addItem(item)
        val copy = reload(root)
        assertEquals(1, copy.allItems.size)
        assertEquals(2, copy.memberships(copy.allItems.single()).size)
        assertEquals("D", copy.subcategory.last().subcategory.single().subcategory.single().name)
    }

    @Test fun sharedBackupKeepsBothReferences(@TempDir dir: File) {
        val root = Category()
        val item = Item("Test", root)
        Category("Fach", root).addItem(item)
        val archive = File(dir, "test.zip")
        BackupArchive.write(InventoryCodec.encode(root), archive, listOf(dir))
        val copy = InventoryCodec.decode(JSONArray(BackupArchive.read(archive, destination = null)))
        assertSame(copy.currentItems.single(), copy.subcategory.single().currentItems.single())
    }

    /** Earlier versions had reminders. Their values stay in the document. */
    @Test fun remindersAreKeptAndDefaultToNone() {
        val entry = HistoryEntry("Test", appointment = Appointment(LocalDate.of(2027, 3, 28)), reminder = Reminder.HOUR)
        val root = Category()
        Item("Test", root).history.add(entry)
        val data = JSONArray(InventoryCodec.encode(root))
        assertEquals(entry, InventoryCodec.decode(data).allItems.single().history.single())
        data.getJSONObject(1).getJSONArray("items").getJSONObject(0)
            .getJSONArray("history").getJSONObject(0).remove("reminder")
        assertEquals(Reminder.NONE, InventoryCodec.decode(data).allItems.single().history.single().reminder)
    }

    @Test fun largeItemIdsAndInvalidOrder() {
        val root = Category()
        root.reserveIds(999)
        Item("A", root)
        Item("B", root)
        assertEquals(listOf("999", "1000"), reload(root).allItems.map { it.id })
        root.restoreOrder(listOf("999","999"))
        val bad = JSONArray(InventoryCodec.encode(root))
        bad.getJSONObject(0).getJSONArray("categories").getJSONObject(0)
            .put("itemOrder", JSONArray().put("999").put("999"))
        assertThrows(IllegalArgumentException::class.java) { InventoryCodec.decode(bad) }
    }
}
