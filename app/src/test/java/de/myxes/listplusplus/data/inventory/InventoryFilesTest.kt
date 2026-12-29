package de.myxes.listplusplus.data.inventory

import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class InventoryFilesTest {
    @TempDir lateinit var root: File
    private val private get() = root.resolve("private")

    private fun document(photo: String = "") = JSONArray("""[{"categories":[{"id":"000","name":"Main","itemids":[]},
        {"id":"000000","name":"Einkauf","itemids":["000"]}]},
        {"items":[{"id":"000","name":"Milch","comment":"2 Liter","creationDate":"01-01-2026",
        "photoPathList":[${if (photo.isEmpty()) "" else JSONArray(listOf(photo)).getString(0).let { "\"$it\"" }}]}]}]""").toString()

    private fun versions() = private.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".json") }.sorted()

    @Test fun theFirstDocumentIsUsedOnlyOnce() {
        var reads = 0
        val storage = InventoryFiles(private) { reads++; document() }
        assertEquals(listOf("Milch"), storage.load().items.map { it.name })
        // Later starts read private storage only.
        InventoryFiles(private) { reads++; document() }.load()
        assertEquals(1, reads)
    }

    @Test fun lastVersionNeverWrapsOrOverwrites() {
        private.mkdirs()
        private.resolve("jsonarray99998.json").writeText(document())
        val storage = InventoryFiles(private)
        storage.save(document())
        assertThrows(IllegalStateException::class.java) { storage.save(document("new.jpg")) }
        assertEquals(document(), private.resolve("jsonarray99999.json").readText())
        assertEquals(2, versions().size)
    }

    @Test fun everySaveIsANewVersion() {
        val storage = InventoryFiles(private)
        assertTrue(storage.load().items.isEmpty())
        storage.save(document())
        storage.save(document())
        assertEquals(listOf("jsonarray00001.json", "jsonarray00002.json"), versions())
        assertEquals(listOf("Milch"), storage.load().items.map { it.name })
    }

    @Test fun invalidSnapshotIsNeverWritten() {
        val storage = InventoryFiles(private)
        storage.save(document())
        assertThrows(Exception::class.java) { storage.save("kaputt") }
        assertEquals(listOf("jsonarray00001.json"), versions())
    }
}
