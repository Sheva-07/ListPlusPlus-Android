package de.myxes.listplusplus.data.legacy

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.core.net.toUri
import java.io.File

/** The storage used before the app moved to private storage. */
interface LegacySource {
    /** The newest document, or null if there is none. */
    fun latest(): String?

    /** Copies a photo into [target]. Returns false if it cannot be read. */
    fun copyPhoto(path: String, target: File): Boolean
}

/** Read-only access to Documents/MyInventoryFolderNew. The folder is never changed. */
class LegacyFolder(context: Context) : LegacySource {
    private val resolver = context.contentResolver
    private val files = MediaStore.Files.getContentUri("external")
    private val pattern = Regex("jsonarray([0-9]{5})[.]json")

    // Without full access, MediaStore still lists the files this app created itself.
    private fun ownLatest(): Uri? {
        val query = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "relative_path=? AND _display_name LIKE ?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(DIRECTORY, "jsonarray%.json"))
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "_display_name DESC")
        }
        return runCatching {
            resolver.query(files, arrayOf("_id", "_display_name"), query, null)?.use {
                while (it.moveToNext()) {
                    if (pattern.matches(it.getString(1))) return@use ContentUris.withAppendedId(files, it.getLong(0))
                }
                null
            }
        }.getOrNull()
    }

    override fun latest(): String? {
        val uri = ownLatest() ?: return null
        return resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    }

    override fun copyPhoto(path: String, target: File): Boolean = runCatching {
        val raw = if (path.startsWith("file:")) path.toUri().path ?: return false else path
        val original = File(raw)
        val source = listOf(original, File(location, original.name)).firstOrNull { it.isFile && it.canRead() }
            ?: return false
        source.copyTo(target)
        target.length() > 0
    }.getOrElse { target.delete(); false }

    companion object {
        private const val DIRECTORY = "Documents/MyInventoryFolderNew/"
        val location get() = File(Environment.getExternalStorageDirectory(), DIRECTORY)

        /** The places a stored photo path can refer to, including the formats of earlier versions. */
        fun photoCandidates(path: String): List<File> {
            val raw = when {
                path.startsWith("file:") -> path.toUri().path ?: return emptyList()
                path.startsWith("storage/") -> "/$path"
                else -> path
            }
            val original = File(raw)
            val name = original.name
            if (name.isBlank() || name == "." || name == "..") return emptyList()
            val local = File(location, name)
            return when {
                raw == name -> listOf(local)
                !original.isAbsolute -> emptyList()
                raw.contains("/Android/data/MyInventoryFolder/") ||
                    raw.contains("/Documents/MyInventoryFolderNew/") -> listOf(original, local).distinct()
                else -> listOf(original)
            }
        }
    }
}
