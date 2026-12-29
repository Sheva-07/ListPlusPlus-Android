package de.myxes.listplusplus.data.legacy

import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.data.inventory.objects
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.domain.model.ItemList
import de.myxes.listplusplus.domain.model.Packing
import de.myxes.listplusplus.domain.model.Tag
import org.json.JSONArray

/**
 * Reads the documents of earlier versions.
 *
 * - Version 1 had no version number and a tree of folders. Every folder becomes a tag.
 * - Version 2 already had tags, but those made from folders were named after their whole path,
 *   e.g. "Reise · Tasche". They get back the name of their folder.
 *
 * Folders of the same name become one tag.
 */
internal object LegacyDocument {
    /** A folder or an old tag, with the items it showed in their order. */
    private class Source(val id: String, val name: String, val items: List<Item>, val packing: Packing?) {
        constructor(list: ItemList) : this(list.id, list.name, list.items, list.packing)
    }

    fun read(document: JSONArray): Inventory =
        if (document.getJSONObject(0).has("tags")) readPathTags(document) else readFolders(document)

    private fun readPathTags(document: JSONArray): Inventory {
        val old = InventoryJson.readTags(document)
        val tags = old.tags.map(::Source)
        val labels = folderNames(tags)
        return merge(Source(old), old.nextItemId, tags.groupBy { labels.getValue(it) })
    }

    private class Folder(val id: String, val name: String, val ownItems: List<Item>) {
        val children = mutableListOf<Folder>()
        val withDescendants: List<Folder> get() = listOf(this) + children.flatMap { it.withDescendants }
    }

    private fun readFolders(document: JSONArray): Inventory {
        val items = InventoryJson.readItems(document)
        val rows = document.getJSONObject(0).getJSONArray("categories").objects()
        require(rows.isNotEmpty())
        // The ID of a folder is the ID of its parent and its own position inside of it.
        val folders = linkedMapOf<String, Folder>()
        for (row in rows) {
            val folder = Folder(row.getString("id"), row.getString("name"), InventoryJson.readMembers(row, items))
            if (folders.isEmpty()) {
                require(folder.id == Inventory.ID)
            } else {
                val siblings = requireNotNull(folders[folder.id.dropLast(3)]).children
                require(siblings.size < 1000 && folder.id == folder.id.dropLast(3) + Item.formatId(siblings.size))
                siblings.add(folder)
            }
            folders[folder.id] = folder
        }
        require(folders.values.flatMapTo(hashSetOf()) { it.ownItems }.size == items.size)

        // A folder also showed the items of its subfolders.
        val sources = folders.values.zip(rows) { folder, row ->
            val visible = folder.withDescendants.flatMap { it.ownItems }.distinct().associateBy { it.id }
            val order = InventoryJson.readOrder(row, visible.keys) ?: visible.keys.sortedBy { it.toInt() }
            folder to Source(
                folder.id, folder.name, order.map(visible::getValue), InventoryJson.readPacking(row, visible.keys)
            )
        }.toMap()
        val root = folders.values.first()
        val tags = root.withDescendants.drop(1).map(sources::getValue)
        return merge(
            sources.getValue(root),
            nextItemId = rows.first().optInt("nextItemId", 0),
            tags = tags.groupBy { it.name.trim().ifEmpty { "Tag" } }
        )
    }

    private fun merge(all: Source, nextItemId: Int, tags: Map<String, List<Source>>): Inventory {
        val inventory = Inventory(all.name)
        inventory.reserveIds(nextItemId)
        all.items.forEach { inventory.add(it) }
        inventory.arrange(listOf(all))
        for ((name, sources) in tags) {
            val first = sources.firstOrNull { it.name == name } ?: sources.first()
            val tag = Tag(name, first.id)
            inventory.add(tag)
            tag.arrange(listOf(first) + (sources - first))
        }
        return inventory
    }

    private fun ItemList.arrange(sources: List<Source>) {
        val items = sources.flatMap { it.items }.distinct()
        items.forEach(::link)
        restoreOrder(items.map { it.id })
        val packings = sources.mapNotNull { it.packing }
        if (packings.isNotEmpty()) {
            packing = Packing(packings.any { it.enabled }, packings.flatMap { it.itemIds }.distinct())
        }
    }

    private const val SEPARATOR = " · "
    private val folderId = Regex("000(?:[0-9]{3})+")

    // Tags made from folders kept the folder's ID, tags created by the user have a UUID.
    // Strip only a prefix confirmed by the original chain of parent IDs.
    private fun folderNames(tags: List<Source>): Map<Source, String> {
        val paths = mutableMapOf<String, String>()
        val names = tags.associateWith { it.name }.toMutableMap()
        for (tag in tags.sortedBy { it.id.length }) {
            if (!folderId.matches(tag.id)) continue
            val prefix = if (tag.id.length == 6) "" else (paths[tag.id.dropLast(3)] ?: continue) + SEPARATOR
            val name = tag.name.removePrefix(prefix)
            paths[tag.id] = prefix + name
            if (name.isNotBlank() && SEPARATOR !in name) names[tag] = name
        }
        return names
    }
}
