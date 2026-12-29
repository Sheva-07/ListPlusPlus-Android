package de.myxes.listplusplus.data

import android.content.Context
import de.myxes.listplusplus.domain.Category
import org.json.JSONArray
import java.io.File
import java.util.Locale

/** App-private storage. Other apps cannot read it and it needs no storage permission. */
object AppStorage {
    const val PHOTOS = "photos"
    fun inventory(context: Context) = File(context.filesDir, "inventory")
    fun photos(context: Context) = File(inventory(context), PHOTOS)
}

/**
 * Every save is kept as its own numbered version, as before. Nothing is overwritten:
 * a new version is written to a temporary file first and renamed only when complete.
 */
class PrivateInventory(
    private val directory: File,
    private val legacy: LegacySource? = null
) : InventoryRepository {
    private val pattern = Regex("jsonarray([0-9]{5})[.]json")
    private val photos = File(directory, AppStorage.PHOTOS)

    /** The number and file of the newest version. */
    private fun newest(): Pair<Int, File>? = directory.listFiles().orEmpty()
        .mapNotNull { file -> pattern.matchEntire(file.name)?.let { it.groupValues[1].toInt() to file } }
        .maxByOrNull { it.first }

    override fun load(): Category {
        if (newest() == null) legacy?.latest()?.let { save(adoptPhotos(it, legacy)) }
        val (_, file) = newest() ?: return Category.inventory()
        val document = JSONArray(file.readText())
        val root = InventoryCodec.loadTags(document)
        if (InventoryCodec.needsMigration(document)) save(InventoryCodec.encode(root))
        return root
    }

    // Copy photos of the old folder next to the data and point the document at the copies.
    private fun adoptPhotos(snapshot: String, source: LegacySource): String {
        val data = JSONArray(snapshot)
        val items = data.getJSONObject(1).getJSONArray("items")
        val copies = mutableMapOf<String, String>()
        for (i in 0 until items.length()) {
            val paths = items.getJSONObject(i).optJSONArray("photoPathList") ?: continue
            for (j in 0 until paths.length()) {
                val path = paths.getString(j)
                val copy = copies.getOrPut(path) {
                    photos.mkdirs()
                    val name = File(path).name.ifBlank { "photo.jpg" }
                    var target = File(photos, name)
                    var n = 1
                    while (target.exists()) target = File(photos, "${n++}_$name")
                    if (source.copyPhoto(path, target)) target.absolutePath else path
                }
                paths.put(j, copy)
            }
        }
        return data.toString()
    }

    @Synchronized
    override fun save(snapshot: String) {
        InventoryCodec.decode(JSONArray(snapshot))
        directory.mkdirs()
        val next = (newest()?.first ?: 0) + 1
        check(next <= 99999)
        val target = File(directory, String.format(Locale.ROOT, "jsonarray%05d.json", next))
        check(!target.exists())
        val temp = File(directory, target.name + ".tmp")
        try {
            temp.outputStream().use { output ->
                output.write(snapshot.toByteArray())
                output.fd.sync()
            }
            check(temp.renameTo(target))
        } finally {
            temp.delete()
        }
    }
}
