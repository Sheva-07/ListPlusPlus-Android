package de.myxes.listplusplus.data.legacy

import de.myxes.listplusplus.data.inventory.InventoryFiles
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.model.Inventory
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class LegacyImportTest {
    @TempDir lateinit var root: File
    private val private get() = root.resolve("private")
    private val old get() = root.resolve("old").apply { mkdirs() }

    private fun document(vararg photos: String) = """[{"categories":[{"id":"000","name":"Main","itemids":[]},
        {"id":"000000","name":"Einkauf","itemids":["000"]}]},
        {"items":[{"id":"000","name":"Milch","comment":"2 Liter","creationDate":"01-01-2026",
        "photoPathList":[${photos.joinToString(",") { "\"$it\"" }}]}]}]"""

    private class Old(private val text: String?, private val folder: File) : LegacySource {
        override fun latest() = text
        override fun copyPhoto(path: String, target: File): Boolean {
            val source = File(folder, File(path).name).takeIf { it.isFile } ?: return false
            source.copyTo(target)
            return true
        }
    }

    private fun load(text: String?): Inventory {
        val import = LegacyImport(Old(text, old), private.resolve("photos"))
        return InventoryFiles(private, firstDocument = import::document).load()
    }

    @Test fun oldDataIsImportedWithCopiesOfItsPhotos() {
        val photo = old.resolve("photo123.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val item = load(document("/storage/emulated/0/Documents/MyInventoryFolderNew/photo123.jpg")).items.single()
        assertEquals("Milch", item.name)
        assertEquals("2 Liter", item.comment)
        val copy = File(item.photoPathList.single())
        assertTrue(copy.startsWith(private), "photo must live in private storage: $copy")
        assertArrayEquals(byteArrayOf(1, 2, 3), copy.readBytes())
        assertTrue(photo.isFile, "the old photo must stay where it was")
    }

    @Test fun aMissingPhotoKeepsItsPath() {
        val path = "/storage/emulated/0/Documents/MyInventoryFolderNew/gone.jpg"
        assertEquals(listOf(path), load(document(path)).items.single().photoPathList)
    }

    @Test fun photosOfTheSameNameDoNotOverwriteEachOther() {
        old.resolve("a.jpg").writeText("Foto")
        val paths = load(document("/eins/a.jpg", "/zwei/a.jpg", "/eins/a.jpg")).items.single().photoPathList
        assertEquals(listOf("a.jpg", "1_a.jpg", "a.jpg"), paths.map { File(it).name })
    }

    @Test fun withoutOldDataTheInventoryIsEmpty() {
        assertTrue(load(null).items.isEmpty())
        assertFalse(private.exists())
    }
}
