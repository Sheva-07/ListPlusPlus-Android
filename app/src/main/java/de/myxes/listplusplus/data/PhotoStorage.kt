package de.myxes.listplusplus.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Copies chosen and taken photos into private storage. */
class PhotoStorage(private val context: Context, private val io: CoroutineDispatcher = Dispatchers.IO) {
    /** A new temporary file for the camera app to write into. */
    fun createCameraFile(): File =
        File.createTempFile("photo", ".jpg", File(context.cacheDir, "camera").apply { mkdirs() })

    fun shareableUri(file: File): Uri = context.shareableUri(file)

    /** Returns the paths of the copies, in the order of [uris]. Unreadable photos are left out. */
    suspend fun import(uris: List<Uri>): List<String> = withContext(io) {
        uris.mapNotNull { uri -> runCatching { copy(uri) }.getOrNull() }
    }

    private fun copy(uri: Uri): String {
        val file = File.createTempFile("photo", ".jpg", AppStorage.photos(context).apply { mkdirs() })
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

/** Lets another app read [file], which has to be in one of the folders of `backup_paths.xml`. */
fun Context.shareableUri(file: File): Uri = FileProvider.getUriForFile(this, "$packageName.backups", file)

/** The existing files of [paths] with the position of the path they belong to. */
suspend fun readablePhotos(paths: List<String>): List<IndexedValue<File>> = withContext(Dispatchers.IO) {
    paths.flatMapIndexed { index, path ->
        candidates(path).filter { it.isFile && it.canRead() }.map { IndexedValue(index, it) }
    }
}

/** The places a stored photo path can refer to, including the formats of older versions. */
private fun candidates(path: String): List<File> {
    val raw = when {
        path.startsWith("file:") -> path.toUri().path ?: return emptyList()
        path.startsWith("storage/") -> "/$path"
        else -> path
    }
    val original = File(raw)
    val name = original.name
    if (name.isBlank() || name == "." || name == "..") return emptyList()
    val local = File(LegacyInventory.folder, name)
    return when {
        raw == name -> listOf(local)
        !original.isAbsolute -> emptyList()
        raw.contains("/Android/data/MyInventoryFolder/") ||
            raw.contains("/Documents/MyInventoryFolderNew/") -> listOf(original, local).distinct()
        else -> listOf(original)
    }
}
