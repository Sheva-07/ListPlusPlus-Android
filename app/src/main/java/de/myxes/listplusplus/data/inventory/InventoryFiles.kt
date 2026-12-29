package de.myxes.listplusplus.data.inventory

import de.myxes.listplusplus.domain.model.Inventory
import org.json.JSONArray
import java.io.File
import java.util.Locale

/**
 * Every save is kept as its own numbered version. Nothing is overwritten: a new version is
 * written to a temporary file first and renamed only when complete.
 */
class InventoryFiles(
    private val directory: File,
    /** Supplies the document to start with as long as there is no version yet, or null for an empty inventory. */
    private val firstDocument: () -> String? = { null }
) : InventoryStorage {
    private val pattern = Regex("jsonarray([0-9]{5})[.]json")

    /** The number and file of the newest version. */
    private fun newest(): Pair<Int, File>? = directory.listFiles().orEmpty()
        .mapNotNull { file -> pattern.matchEntire(file.name)?.let { it.groupValues[1].toInt() to file } }
        .maxByOrNull { it.first }

    override fun load(): Inventory {
        if (newest() == null) firstDocument()?.let(::save)
        val (_, file) = newest() ?: return Inventory()
        val document = JSONArray(file.readText())
        val inventory = InventoryJson.read(document)
        if (!InventoryJson.isCurrent(document)) save(InventoryJson.write(inventory))
        return inventory
    }

    @Synchronized
    override fun save(snapshot: String) {
        // Never store a document that could not be read again.
        InventoryJson.read(JSONArray(snapshot))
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
