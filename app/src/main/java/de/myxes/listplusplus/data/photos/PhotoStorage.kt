package de.myxes.listplusplus.data.photos

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import de.myxes.listplusplus.data.AppFolders
import de.myxes.listplusplus.data.legacy.LegacyFolder
import de.myxes.listplusplus.data.shareableUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Copies chosen and taken photos into private storage and finds the stored ones. */
class PhotoStorage(private val context: Context, private val io: CoroutineDispatcher = Dispatchers.IO) {
    /** A new temporary file for the camera app to write into. */
    fun createCameraFile(): File =
        File.createTempFile("photo", ".jpg", File(context.cacheDir, "camera").apply { mkdirs() })

    fun shareableUri(file: File): Uri = context.shareableUri(file)

    /** Returns the paths of the copies, in the order of [uris]. Unreadable photos are left out. */
    suspend fun import(uris: List<Uri>): List<String> = withContext(io) {
        uris.mapNotNull { uri -> runCatching { copy(uri) }.getOrNull() }
    }

    /** The existing files of [paths] with the position of the path they belong to. */
    suspend fun readable(paths: List<String>): List<IndexedValue<File>> = withContext(io) {
        paths.flatMapIndexed { index, path ->
            LegacyFolder.photoCandidates(path).filter { it.isFile && it.canRead() }.map { IndexedValue(index, it) }
        }
    }

    private fun copy(uri: Uri): String {
        val file = File.createTempFile("photo", ".jpg", AppFolders.photos(context).apply { mkdirs() })
        try {
            checkNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                file.outputStream().use(input::copyTo)
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            check(bounds.outWidth > 0 && bounds.outHeight > 0)
            return file.absolutePath
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }
}
