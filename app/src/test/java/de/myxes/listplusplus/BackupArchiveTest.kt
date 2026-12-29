package de.myxes.listplusplus

import de.myxes.listplusplus.data.BackupArchive
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveTest {
    @TempDir lateinit var root: File
    private val zip get() = root.resolve("backup.zip")

    private fun snapshot(path: String): String {
        val data = JSONArray("""[{"categories":[{"id":"000","name":"Main","itemids":[]},
            {"id":"000000","name":"Test","itemids":["000"]}]},
            {"items":[{"name":"Test","comment":"Grüße","creationDate":"01-01-2026",
            "photoPathList":[],"id":"000"}]}]""")
        paths(data).put(path).put(path)
        return data.toString()
    }

    private fun paths(data: JSONArray) =
        data.getJSONObject(1).getJSONArray("items").getJSONObject(0).getJSONArray("photoPathList")

    private fun plain(value: Any): Any = when (value) {
        is JSONArray -> List(value.length()) { plain(value.get(it)) }
        is JSONObject -> value.keys().asSequence().associateWith { plain(value.get(it)) }
        else -> value
    }

    private fun write(path: String) = BackupArchive.write(snapshot(path), zip, listOf(root))
    private fun photo() = root.resolve("test.jpg").apply { writeBytes(ByteArray(70000) { it.toByte() }) }

    @Test fun documentAndPhotosSurvive() {
        val image = photo()
        write(image.path)
        val portable = BackupArchive.read(zip, destination = null)
        assertFalse(portable.contains("test.jpg"))
        val folder = root.resolve("restored")
        val restored = JSONArray(BackupArchive.read(zip, folder))
        assertEquals(1, folder.listFiles()!!.size)
        val output = File(paths(restored).getString(0))
        assertArrayEquals(image.readBytes(), output.readBytes())
        assertEquals(output.path, paths(restored).getString(1))
        paths(restored).put(0, image.path).put(1, image.path)
        // Compare the parsed structures: the order of object keys is not part of the document.
        assertEquals(plain(JSONArray(snapshot(image.path))), plain(restored))
    }

    @Test fun encryptedArchivesAreRejected() {
        val json = root.resolve("inventory.json").apply { writeText(snapshot("none")) }
        ZipFile(zip, "test-password".toCharArray()).use { archive ->
            archive.addFile(json, ZipParameters().apply {
                isEncryptFiles = true
                encryptionMethod = EncryptionMethod.AES
            })
        }
        assertThrows(IllegalArgumentException::class.java) { BackupArchive.read(zip, root.resolve("import")) }
        assertFalse(root.resolve("import").exists())
    }

    @Test fun missingPhotosAreReported() {
        assertThrows(BackupArchive.MissingPhoto::class.java) { write(root.resolve("missing").path) }
    }

    @Test fun photosOutsideOfTheGivenFoldersAreNotIncluded() {
        val image = photo()
        assertThrows(BackupArchive.MissingPhoto::class.java) {
            BackupArchive.write(snapshot(image.path), zip, listOf(root.resolve("photos")))
        }
    }

    @Test fun pathsFromTheArchiveAreNeverUsed() {
        for (path in listOf("../outside.jpg", "images/1.jpg", "/absolute.jpg")) {
            ZipOutputStream(zip.outputStream()).use {
                it.putNextEntry(ZipEntry("inventory.json"))
                it.write(snapshot(path).toByteArray())
                it.closeEntry()
            }
            assertThrows(Exception::class.java) { BackupArchive.read(zip, root.resolve("import")) }
            assertFalse(root.resolve("import").exists())
        }
    }

    @Test fun brokenReferencesAreRejected() {
        val data = JSONArray(snapshot("none"))
        data.getJSONObject(0).getJSONArray("categories").getJSONObject(1).getJSONArray("itemids").put("001")
        assertThrows(IllegalArgumentException::class.java) {
            BackupArchive.write(data.toString(), zip, listOf(root))
        }
    }

    @Test fun damagedArchivesAreRejected() {
        write(photo().path)
        val bytes = zip.readBytes()
        zip.writeBytes(bytes.copyOf(23))
        assertThrows(Exception::class.java) { BackupArchive.read(zip, destination = null) }
        zip.writeText("kein zip")
        assertThrows(Exception::class.java) { BackupArchive.read(zip, destination = null) }
    }
}
