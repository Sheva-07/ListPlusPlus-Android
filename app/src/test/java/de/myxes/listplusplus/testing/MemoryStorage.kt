package de.myxes.listplusplus.testing

import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.data.inventory.InventoryStorage
import de.myxes.listplusplus.domain.model.Inventory
import org.json.JSONArray

/** Keeps the saved versions in memory. Until the first one, it loads [initial]. */
class MemoryStorage(private val initial: Inventory = Inventory()) : InventoryStorage {
    val writes = mutableListOf<String>()
    var fail = false

    override fun load(): Inventory {
        check(!fail)
        return writes.lastOrNull()?.let(::read) ?: initial
    }

    override fun save(snapshot: String) {
        check(!fail)
        writes.add(snapshot)
    }

    /** The version saved last, read back the way the app would. */
    fun saved() = read(writes.last())
}

fun read(document: String): Inventory = InventoryJson.read(JSONArray(document))

/** Saves and loads the way a document would be stored on the device. */
fun reload(inventory: Inventory): Inventory = read(InventoryJson.write(inventory))
