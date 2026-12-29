package de.myxes.listplusplus.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.core.net.toUri
import java.io.File

/** Reads the newest document of the storage used before the app moved to private storage. */
interface LegacySource {
    fun latest(): String?
    /** Copies a photo of the old folder into [target]. Returns false if it cannot be read. */
    fun copyPhoto(path: String, target: File): Boolean
}

/**
 * Read-only access to Documents/MyInventoryFolderNew, where older versions kept their data.
 * It is used once to import the newest version. The old folder is never changed.
 */
class LegacyInventory(context: Context) : LegacySource {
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
        val source = listOf(original, File(folder, original.name)).firstOrNull { it.isFile && it.canRead() }
            ?: return false
        source.copyTo(target)
        target.length() > 0
    }.getOrElse { target.delete(); false }

    companion object {
        const val DIRECTORY = "Documents/MyInventoryFolderNew/"
        val folder get() = File(Environment.getExternalStorageDirectory(), DIRECTORY)
    }
}
