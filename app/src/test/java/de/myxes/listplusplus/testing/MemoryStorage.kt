package de.myxes.listplusplus.testing

import de.myxes.listplusplus.data.lists.ListJson
import de.myxes.listplusplus.data.lists.ListStorage
import de.myxes.listplusplus.domain.model.ListData
import org.json.JSONArray

/** Keeps the saved versions in memory. Until the first one, it loads [initial]. */
class MemoryStorage(private val initial: ListData = ListData()) : ListStorage {
    val writes = mutableListOf<String>()
    var fail = false

    override fun load(): ListData {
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

fun read(document: String): ListData = ListJson.read(JSONArray(document))

/** Saves and loads the way a document would be stored on the device. */
fun reload(lists: ListData): ListData = read(ListJson.write(lists))
