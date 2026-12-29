package de.myxes.listplusplus.data.legacy

import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Packing
import de.myxes.listplusplus.testing.read
import de.myxes.listplusplus.testing.reload
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.LocalDate

/** Documents of earlier versions must stay readable: they are real data and real backups. */
class LegacyDocumentTest {
    private fun row(id: String, name: String, vararg items: String) =
        JSONObject().put("id", id).put("name", name).put("itemids", JSONArray(items.toList()))

    private fun item(id: String, name: String) = JSONObject().put("id", id).put("name", name).put("comment", "")
        .put("creationDate", "01-01-2020").put("photoPathList", JSONArray())

    private fun folders(items: List<JSONObject>, vararg rows: JSONObject) =
        JSONArray().put(JSONObject().put("categories", JSONArray(rows.toList())))
            .put(JSONObject().put("items", JSONArray(items)))

    private fun pathTags(items: List<JSONObject>, vararg rows: JSONObject) =
        JSONArray().put(
            JSONObject().put("version", 2).put("tags", JSONArray(rows.toList()))
                .put("inventory", row("000", "Main", *items.map { it.getString("id") }.toTypedArray()))
        ).put(JSONObject().put("items", JSONArray(items)))

    /** Reads an old document and also checks that saving it once is enough to make it a current one. */
    private fun migrate(document: JSONArray): Inventory {
        assertFalse(InventoryJson.isCurrent(document))
        val saved = InventoryJson.write(InventoryJson.read(document))
        assertTrue(InventoryJson.isCurrent(JSONArray(saved)))
        assertFalse(JSONArray(saved).getJSONObject(0).has("categories"))
        return reload(read(saved))
    }

    private fun Inventory.tag(name: String) = tags.single { it.name == name }

    @Test fun theFirstFormatWithASinglePhotoIsRead() {
        val inventory = migrate(JSONArray("""[
            {"categories":[{"id":"000","name":"Main","itemids":[]},
              {"id":"000000","name":"Sport","itemids":["001","000"]}]},
            {"items":[{"id":"000","name":"A","comment":"x","creationDate":"01-01-2020","photoPath":"img.jpg"},
              {"id":"001","name":"B","comment":"","creationDate":"02-01-2020","photoPathList":[]}]}
        ]"""))
        // References alone say nothing about the order, it is the one of the IDs.
        assertEquals(listOf("A", "B"), inventory.tag("Sport").items.map { it.name })
        assertEquals("img.jpg", inventory.items.first().photoPathList.single())
        assertEquals("x", inventory.items.first().comment)
        assertEquals("02-01-2020", inventory.items.last().creationDate)
    }

    @Test fun oldNotesArePreservedWithoutAutomaticAppointments() {
        val document = folders(
            listOf(item("000", "Test").put("comment", "Notiz vom 28.12.2026")), row("000", "Main", "000")
        )
        val entry = migrate(document).items.single().history.single()
        assertEquals("Notiz vom 28.12.2026", entry.text)
        assertNull(entry.created)
        assertNull(entry.appointment)
    }

    @Test fun deepFoldersBecomeTags() {
        val inventory = migrate(folders(
            listOf(item("000", "Handtuch")),
            row("000", "Main"), row("000000", "Reise"), row("000000000", "Sport"),
            row("000000000000", "Fitness"), row("000000000000000", "Dusche", "000")
        ))
        assertEquals(listOf("Reise", "Sport", "Fitness", "Dusche"), inventory.tags.map { it.name })
        inventory.tags.forEach { assertSame(inventory.items.single(), it.items.single()) }
    }

    @Test fun foldersKeepTheirOrderPackingHistoryAndPhotos() {
        val towel = item("000", "Handtuch").put("photoPathList", JSONArray(listOf("test.jpg")))
            .put("history", JSONArray("""[{"text":"Probe","date":"2030-01-01"}]"""))
        val inventory = migrate(folders(
            listOf(towel, item("001", "Schuhe")),
            row("000", "Main").put("nextItemId", 80),
            row("000000", "Sport", "001").put("itemOrder", JSONArray(listOf("001", "000")))
                .put("packingEnabled", true).put("packed", JSONArray(listOf("000"))),
            row("000000000", "Fitness", "000"),
            row("000001", "Strand", "000")
        ))
        val item = inventory.items.single { it.id == "000" }
        assertEquals(listOf("Sport", "Fitness", "Strand"), inventory.tagsOf(item).map { it.name })
        assertEquals(listOf("001", "000"), inventory.tag("Sport").items.map { it.id })
        assertEquals(Packing(enabled = true, listOf("000")), inventory.tag("Sport").packing)
        assertNull(inventory.tag("Fitness").packing)
        assertEquals(listOf(HistoryEntry("Probe", appointment = Appointment(LocalDate.of(2030, 1, 1)))), item.history)
        assertEquals(listOf("test.jpg"), item.photoPathList)
        assertEquals("080", inventory.createItem("Neu").id)
    }

    @Test fun foldersOfTheSameNameBecomeOneTag() {
        val inventory = migrate(folders(
            listOf(item("000", "A"), item("001", "B")),
            row("000", "Main"), row("000000", "Reise"), row("000000000", "Tasche", "000"),
            row("000001", "Sport"), row("000001000", "Tasche", "001")
        ))
        assertEquals(listOf("Reise", "Tasche", "Sport"), inventory.tags.map { it.name })
        assertEquals(2, inventory.tag("Tasche").items.size)
        assertEquals(2, inventory.items.size)
    }

    @Test fun tagsNamedAfterTheirPathGetTheirOwnNameBack() {
        val inventory = migrate(pathTags(
            listOf(item("000", "Hemd"), item("001", "Shorts")),
            row("000000", "Firma", "000"),
            row("000001", "Urlaub", "001"),
            row("000000000", "Firma · Packliste", "000"),
            row("000001000", "Urlaub · Packliste", "001"),
            row("000000000000", "Firma · Packliste · Klamotten", "000"),
            row("000001000000", "Urlaub · Packliste · Klamotten", "001")
                .put("packingEnabled", true).put("packed", JSONArray(listOf("001"))),
            row("5f0c7a52-3c1b-4b58-9a53-0d6f3f6f1c11", "Privat · Original")
        ))
        assertEquals(
            setOf("Firma", "Urlaub", "Packliste", "Klamotten", "Privat · Original"),
            inventory.tags.map { it.name }.toSet()
        )
        val clothes = inventory.tag("Klamotten")
        assertEquals(listOf("Hemd", "Shorts"), clothes.items.map { it.name })
        assertEquals(Packing(enabled = true, listOf("001")), clothes.packing)
        val shirt = inventory.items.first()
        assertEquals(setOf("Firma", "Packliste", "Klamotten"), inventory.tagsOf(shirt).map { it.name }.toSet())
    }

    @Test fun contradictingFoldersAreRejected() {
        val items = listOf(item("000", "A"))
        val broken = listOf(
            // An unknown item, an item without a folder, a folder without its parent, a wrong order.
            folders(items, row("000", "Main", "000", "404")),
            folders(items, row("000", "Main")),
            folders(items, row("000", "Main", "000"), row("000000000", "Verwaist")),
            folders(items, row("000", "Main", "000").put("itemOrder", JSONArray(listOf("000", "000"))))
        )
        for (document in broken) {
            assertThrows(IllegalArgumentException::class.java, { InventoryJson.read(document) }, document.toString())
        }
    }
}
