package de.myxes.listplusplus

import android.graphics.Bitmap
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.myxes.listplusplus.data.backup.BackupRepository
import de.myxes.listplusplus.data.backup.BackupSummary
import de.myxes.listplusplus.data.inventory.InventoryFiles
import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.data.inventory.SaveQueue
import de.myxes.listplusplus.data.photos.PhotoStorage
import de.myxes.listplusplus.domain.model.Inventory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Photos and backups with real files, going through the content provider like another app would. */
@RunWith(AndroidJUnit4::class)
class StorageTest {
    private val context = ApplicationProvider.getApplicationContext<TestApplication>()
    private val folder = File(context.cacheDir, "storage-test").apply { deleteRecursively(); mkdirs() }
    private val storage = InventoryFiles(File(folder, "inventory"))
    private val scope = CoroutineScope(Dispatchers.Default)
    private val photos = PhotoStorage(context)
    private val backups = BackupRepository(context, SaveQueue(storage, scope))
    private val created = mutableListOf<File>()

    @After fun cleanUp() {
        scope.cancel()
        folder.deleteRecursively()
        created.forEach { it.delete() }
    }

    private fun picture(): File = photos.createCameraFile().also { file ->
        created += file
        val bitmap = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }

    @Test fun aBackupBringsBackEntriesAndPhotos() = runBlocking {
        val taken = picture()
        val stored = photos.import(listOf(photos.shareableUri(taken))).single()
        created += File(stored)
        val inventory = Inventory()
        inventory.createItem("Kamera", listOf(inventory.createTag("Urlaub"))).photoPathList += stored
        val snapshot = InventoryJson.write(inventory)
        storage.save(snapshot)

        val archive = backups.create(snapshot).also { created += it }
        val exported = File(folder, "export.zip")
        backups.export(archive, exported.toUri())
        val received = backups.receive(exported.toUri())
        assertEquals(BackupSummary(items = 1, tags = 1, photos = 1), backups.summarize(received))

        val restored = backups.restore(received).items.single()
        val photo = photos.readable(restored.photoPathList).single().value
        created += photo
        created += checkNotNull(photo.parentFile)
        assertNotEquals(stored, photo.path)
        assertArrayEquals(taken.readBytes(), photo.readBytes())
        assertEquals("Kamera", storage.load().items.single().name)
        // The version from before the restore is still there.
        assertEquals(2, File(folder, "inventory").listFiles { file -> file.extension == "json" }?.size)
    }

    @Test fun aFileThatIsNoPictureIsNotImported() = runBlocking {
        val text = File(folder, "text.jpg").apply { writeText("kein Bild") }
        val taken = picture()
        val stored = photos.import(listOf(text.toUri(), photos.shareableUri(taken)))
        created += stored.map(::File)
        assertArrayEquals(taken.readBytes(), File(stored.single()).readBytes())
    }
}
