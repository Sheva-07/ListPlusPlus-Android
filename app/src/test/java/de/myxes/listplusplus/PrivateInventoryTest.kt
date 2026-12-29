package de.myxes.listplusplus

import de.myxes.listplusplus.data.LegacySource
import de.myxes.listplusplus.data.PrivateInventory
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PrivateInventoryTest {
    @TempDir lateinit var root: File
    private val private get() = root.resolve("private")
    private val old get() = root.resolve("old").apply { mkdirs() }

    private fun document(photo: String = "") = JSONArray("""[{"categories":[{"id":"000","name":"Main","itemids":[]},
        {"id":"000000","name":"Einkauf","itemids":["000"]}]},
        {"items":[{"id":"000","name":"Milch","comment":"2 Liter","creationDate":"01-01-2026",
        "photoPathList":[${if (photo.isEmpty()) "" else JSONArray(listOf(photo)).getString(0).let { "\"$it\"" }}]}]}]""").toString()

    private class Old(private val text: String?, private val folder: File) : LegacySource {
        var reads = 0
        override fun latest(): String? { reads++; return text }
        override fun copyPhoto(path: String, target: File): Boolean {
            val source = File(folder, File(path).name).takeIf { it.isFile } ?: return false
            source.copyTo(target)
            return true
        }
    }

    private fun versions() = private.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".json") }.sorted()

    @Test fun importsOldDataOnceAndCopiesPhotos() {
        val photo = old.resolve("photo123.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val snapshot = document("/storage/emulated/0/Documents/MyInventoryFolderNew/photo123.jpg")
        val legacy = Old(snapshot, old)
        val store = PrivateInventory(private, legacy)

        val loaded = store.load()
        assertEquals(listOf("Milch"), loaded.allItems.map { it.name })
        assertEquals("2 Liter", loaded.allItems.single().comment)
        val copy = File(loaded.allItems.single().photoPathList.single())
        assertTrue(copy.startsWith(private), "photo must live in private storage: $copy")
        assertArrayEquals(byteArrayOf(1, 2, 3), copy.readBytes())
        assertTrue(photo.isFile, "the old photo must stay where it was")

        // Later starts read private storage only.
        PrivateInventory(private, legacy).load()
        assertEquals(1, legacy.reads)
    }

    @Test fun missingOldPhotoKeepsItsPath() {
        val path = "/storage/emulated/0/Documents/MyInventoryFolderNew/gone.jpg"
        val loaded = PrivateInventory(private, Old(document(path), old)).load()
        assertEquals(listOf(path), loaded.allItems.single().photoPathList)
    }

    @Test fun lastVersionNeverWrapsOrOverwrites() {
        private.mkdirs()
        private.resolve("jsonarray99998.json").writeText(document())
        val store = PrivateInventory(private)
        store.save(document())
        assertThrows(IllegalStateException::class.java) { store.save(document("new.jpg")) }
        assertEquals(document(), private.resolve("jsonarray99999.json").readText())
        assertEquals(2, versions().size)
    }

    @Test fun everySaveIsANewVersion() {
        val store = PrivateInventory(private)
        assertTrue(store.load().allItems.isEmpty())
        store.save(document())
        store.save(document())
        assertEquals(listOf("jsonarray00001.json", "jsonarray00002.json"), versions())
        assertEquals(listOf("Milch"), store.load().allItems.map { it.name })
    }

    @Test fun invalidSnapshotIsNeverWritten() {
        val store = PrivateInventory(private)
        store.save(document())
        assertThrows(Exception::class.java) { store.save("kaputt") }
        assertEquals(listOf("jsonarray00001.json"), versions())
    }
}
