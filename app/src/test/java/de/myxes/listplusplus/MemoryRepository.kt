package de.myxes.listplusplus

import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.data.InventoryRepository
import de.myxes.listplusplus.domain.Category
import org.json.JSONArray

/** Keeps the saved versions in memory. Until the first one, it loads [initial]. */
class MemoryRepository(private val initial: Category = Category.inventory()) : InventoryRepository {
    val writes = mutableListOf<String>()
    var fail = false

    override fun load(): Category {
        check(!fail)
        return writes.lastOrNull()?.let { InventoryCodec.loadTags(JSONArray(it)) } ?: initial
    }

    override fun save(snapshot: String) {
        check(!fail)
        writes.add(snapshot)
    }

    /** The version saved last, read back the way the app would. */
    fun saved() = InventoryCodec.loadTags(JSONArray(writes.last()))
}

/** Saves and loads the way a document would be stored on the device. */
fun reload(root: Category): Category = InventoryCodec.decode(JSONArray(InventoryCodec.encode(root)))
