package de.myxes.listplusplus.data.legacy

import org.json.JSONArray
import java.io.File

/** Takes over the newest document of [source] once, on the first start with private storage. */
class LegacyImport(private val source: LegacySource, private val photos: File) {
    /** The document with its photos copied into the private folder, or null if there is nothing to import. */
    fun document(): String? = source.latest()?.let(::adoptPhotos)

    private fun adoptPhotos(document: String): String {
        val data = JSONArray(document)
        val items = data.getJSONObject(1).getJSONArray("items")
        val copies = mutableMapOf<String, String>()
        for (i in 0 until items.length()) {
            val paths = items.getJSONObject(i).optJSONArray("photoPathList") ?: continue
            for (j in 0 until paths.length()) {
                val path = paths.getString(j)
                paths.put(j, copies.getOrPut(path) { copy(path) })
            }
        }
        return data.toString()
    }

    /** Returns the path of the copy, or the old one if the photo cannot be read. */
    private fun copy(path: String): String {
        photos.mkdirs()
        val name = File(path).name.ifBlank { "photo.jpg" }
        var target = File(photos, name)
        var n = 1
        while (target.exists()) target = File(photos, "${n++}_$name")
        return if (source.copyPhoto(path, target)) target.absolutePath else path
    }
}
