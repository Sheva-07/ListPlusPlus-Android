package de.myxes.listplusplus

import android.graphics.Bitmap
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.myxes.listplusplus.data.BackupRepository
import de.myxes.listplusplus.data.BackupSummary
import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.data.InventorySession
import de.myxes.listplusplus.data.PhotoStorage
import de.myxes.listplusplus.data.PrivateInventory
import de.myxes.listplusplus.data.readablePhotos
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.Item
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
    private val inventory = PrivateInventory(File(folder, "inventory"))
    private val scope = CoroutineScope(Dispatchers.Default)
    private val photos = PhotoStorage(context)
    private val backups = BackupRepository(context, InventorySession(inventory, scope))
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
        val root = Category.inventory()
        root.assign(Item("Kamera", root).apply { photoPathList += stored }, listOf(Category("Urlaub", root)))
        val snapshot = InventoryCodec.encode(root)
        inventory.save(snapshot)

        val archive = backups.create(snapshot).also { created += it }
        val exported = File(folder, "export.zip")
        backups.export(archive, exported.toUri())
        val received = backups.receive(exported.toUri())
        assertEquals(BackupSummary(items = 1, tags = 1, photos = 1), backups.summarize(received))

        val restored = backups.restore(received).allItems.single()
        val photo = readablePhotos(restored.photoPathList).single().value
        created += photo
        created += checkNotNull(photo.parentFile)
        assertNotEquals(stored, photo.path)
        assertArrayEquals(taken.readBytes(), photo.readBytes())
        assertEquals("Kamera", inventory.load().allItems.single().name)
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
