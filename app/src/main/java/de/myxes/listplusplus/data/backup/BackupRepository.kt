package de.myxes.listplusplus.data.backup

import android.content.Context
import android.net.Uri
import de.myxes.listplusplus.data.AppFolders
import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.data.inventory.SaveQueue
import de.myxes.listplusplus.data.legacy.LegacyFolder
import de.myxes.listplusplus.data.shareableUri
import de.myxes.listplusplus.domain.model.Inventory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/** What a backup contains, shown before anything is replaced. */
data class BackupSummary(val items: Int, val tags: Int, val photos: Int)

/** Creates, checks and restores backup files. Every function may be called from the main thread. */
class BackupRepository(
    private val saves: SaveQueue,
    cacheDir: File,
    /** The private photo folder. Restored photos are unpacked into a folder of their own inside it. */
    private val photos: File,
    /** The photo folder of earlier versions, which old entries may still refer to. */
    private val legacyPhotos: File,
    private val openInput: (Uri) -> InputStream?,
    private val openOutput: (Uri) -> OutputStream?,
    private val uriFor: (File) -> Uri,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    constructor(context: Context, saves: SaveQueue) : this(
        saves,
        cacheDir = context.cacheDir,
        photos = AppFolders.photos(context),
        legacyPhotos = LegacyFolder.location,
        openInput = { context.contentResolver.openInputStream(it) },
        openOutput = { context.contentResolver.openOutputStream(it, "wt") },
        uriFor = context::shareableUri
    )

    private val shared = File(cacheDir, "shared-backups")
    private val incoming = File(cacheDir, "incoming-backups")

    /** Writes [snapshot] and its photos into a temporary archive. */
    suspend fun create(snapshot: String): File = withContext(io) {
        shared.mkdirs()
        val cutoff = System.currentTimeMillis() - KEEP_SHARED_MILLIS
        shared.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"))
        val file = File.createTempFile("ListPlusPlus_${stamp}_", ".zip", shared)
        try {
            BackupArchive.write(snapshot, file, listOf(photos, legacyPhotos))
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        file
    }

    /** Lets another app read a created backup. */
    fun shareableUri(file: File): Uri = uriFor(file)

    /** Copies a created backup to the place the user chose. */
    suspend fun export(file: File, target: Uri): Unit = withContext(io) {
        require(file.isFile) { "The backup is gone" }
        checkNotNull(openOutput(target)) { "The target cannot be written" }.use { output ->
            file.inputStream().use { check(it.copyTo(output) == file.length()) }
        }
    }

    /** Copies a backup the user chose into the cache, so that it cannot change between check and restore. */
    suspend fun receive(source: Uri): File = withContext(io) {
        incoming.deleteRecursively()
        incoming.mkdirs()
        val file = File(incoming, "backup.zip")
        checkNotNull(openInput(source)) { "The file cannot be read" }.use { input ->
            val copied = file.outputStream().use(input::copyTo)
            require(copied in 1..BackupArchive.MAX_BYTES) { "The file is empty or too large" }
        }
        file
    }

    /** Checks the whole archive and counts what is in it. */
    suspend fun summarize(file: File): BackupSummary = withContext(io) {
        val inventory = InventoryJson.read(JSONArray(BackupArchive.read(file, destination = null)))
        val photos = inventory.items.flatMap { it.photoPathList }.distinct().size
        BackupSummary(inventory.items.size, inventory.tags.size, photos)
    }

    /** Saves the content of [file] as the newest version and returns it. Earlier versions stay. */
    suspend fun restore(file: File): Inventory = withContext(io) {
        require(file.isFile) { "The backup is gone" }
        photos.mkdirs()
        val folder = File(photos, "Wiederhergestellt_${UUID.randomUUID()}")
        val snapshot = BackupArchive.read(file, folder)
        val inventory = try {
            saves.restore(snapshot)
        } catch (e: CancellationException) {
            // The queued write still happens, so the photos must stay.
            throw e
        } catch (e: Exception) {
            folder.deleteRecursively()
            throw e
        }
        file.delete()
        inventory
    }

    private companion object {
        const val KEEP_SHARED_MILLIS = 24 * 60 * 60 * 1000L
    }
}
