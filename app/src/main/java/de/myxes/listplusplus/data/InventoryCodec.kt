package de.myxes.listplusplus.data

import de.myxes.listplusplus.domain.Appointment
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Item
import de.myxes.listplusplus.domain.Reminder
import de.myxes.listplusplus.domain.Repeat
import org.json.JSONArray
import org.json.JSONObject
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The stored JSON document. Every older format can still be read, writing always uses the newest one.
 * Old documents have only itemids. Their implicit order is the numeric item ID.
 */
object InventoryCodec {
    private const val VERSION = 3
    private const val SEPARATOR = " · "
    private val folderId = Regex("000(?:[0-9]{3})+")

    fun needsMigration(data: JSONArray): Boolean =
        data.getJSONObject(0).optInt("version", 0) < VERSION

    /** Reads a document of any version and turns legacy folders into tags. */
    fun loadTags(data: JSONArray): Category {
        val old = decode(data)
        if (!needsMigration(data)) return old
        val root = Category.inventory()
        root.reserveIds(old.nextItemId)
        root.name = old.name
        fun combine(sources: List<Category>, target: Category) {
            val items = sources.flatMap { it.allItems }.distinctBy { it.id }
            items.forEach(target::addItem)
            target.restoreOrder(items.map { it.id })
            target.isPackingEnabled = sources.any { it.isPackingEnabled }
            target.restorePacked(sources.flatMap { it.packedIds }.distinct())
        }
        combine(listOf(old), root)
        val tags = old.allCategories.drop(1)
        val labels = if (old.isTagInventory) originalLabels(tags) else
            tags.associateWith { it.name.trim().ifEmpty { "Tag" } }
        for ((name, sources) in tags.groupBy { labels.getValue(it) }) {
            val first = sources.firstOrNull { it.name == name } ?: sources.first()
            val tag = Category(name, root)
            tag.id = first.id
            combine(listOf(first) + sources.filterNot { it === first }, tag)
        }
        return root
    }

    // V2 used folder IDs for imported tags and UUIDs for user-created tags.
    // Strip only a prefix confirmed by the original chain of parent IDs.
    private fun originalLabels(tags: List<Category>): Map<Category, String> {
        val paths = mutableMapOf<String, String>()
        val labels = tags.associateWith { it.name }.toMutableMap()
        for (tag in tags.sortedBy { it.id.length }) {
            if (!folderId.matches(tag.id)) continue
            val prefix = if (tag.id.length == 6) "" else
                (paths[tag.id.dropLast(3)] ?: continue) + SEPARATOR
            val name = tag.name.removePrefix(prefix)
            paths[tag.id] = prefix + name
            if (name.isNotBlank() && SEPARATOR !in name) labels[tag] = name
        }
        return labels
    }

    /** Reads a document as it is and rejects it if anything in it contradicts itself. */
    fun decode(data: JSONArray): Category {
        require(data.length() == 2)
        val items = data.getJSONObject(1).getJSONArray("items").objects().map(::decodeItem)
        val itemsById = items.associateBy { it.id }
        require(itemsById.size == items.size)

        val header = data.getJSONObject(0)
        val flat = header.has("tags")
        val rows = if (flat) {
            require(header.getInt("version") in 2..VERSION && !header.has("categories"))
            listOf(header.getJSONObject("inventory")) + header.getJSONArray("tags").objects()
        } else header.getJSONArray("categories").objects()
        require(rows.isNotEmpty())

        val root = if (flat) Category.inventory() else Category()
        val categories = linkedMapOf<String, Category>()
        for (row in rows) {
            val id = row.getString("id")
            val name = row.getString("name")
            val category = when {
                categories.isEmpty() -> root.also {
                    it.name = name
                    it.reserveIds(row.optInt("nextItemId", 0))
                }
                flat -> {
                    require(id.isNotBlank() && name.isNotBlank())
                    Category(name, root).also { it.id = id }
                }
                else -> {
                    val parent = requireNotNull(categories[id.dropLast(3)])
                    require(parent.subcategory.size < 1000)
                    Category(name, parent)
                }
            }
            require(category.id == id && categories.put(id, category) == null)
            val references = row.getJSONArray("itemids").strings()
            require(references.distinct().size == references.size)
            references.forEach { category.addItem(requireNotNull(itemsById[it])) }
            if (flat && category === root) require(references.toSet() == itemsById.keys)
            category.isPackingEnabled = row.optBoolean("packingEnabled", false)
        }
        require(categories.values.flatMapTo(hashSetOf()) { it.currentItems.map(Item::id) } == itemsById.keys)

        // A folder also shows the items of its subfolders, so all of them have to be known by now.
        for ((category, row) in categories.values.zip(rows)) {
            val visible = category.allItems.map { it.id }.toSet()
            row.stringsOrNull("itemOrder")?.let { order ->
                require(order.size == visible.size && order.toSet() == visible)
                category.restoreOrder(order)
            }
            row.stringsOrNull("packed")?.let { packed ->
                require(packed.distinct().size == packed.size && visible.containsAll(packed))
                category.restorePacked(packed)
            }
        }
        return root
    }

    private fun decodeItem(row: JSONObject): Item {
        val id = row.getString("id")
        val photos = row.stringsOrNull("photoPathList") ?: listOf(row.getString("photoPath"))
        val item = Item(
            id, row.getString("name"), row.getString("comment"), row.getString("creationDate"), photos.toMutableList()
        )
        require(id == item.id && id.toInt() >= 0)
        if (row.has("history")) {
            item.history.clear()
            item.history.addAll(decodeHistory(row.getJSONArray("history")))
        }
        return item
    }

    fun decodeHistory(rows: JSONArray): List<HistoryEntry> = try {
        rows.objects().map { row ->
            val created = row.stringOrNull("created")?.let(LocalDateTime::parse)
            val time = row.stringOrNull("time")?.let(LocalTime::parse)
            val date = row.stringOrNull("date")?.let(LocalDate::parse)
            val done = row.optBoolean("done", false)
            val reminder = Reminder.valueOf(row.optString("reminder", Reminder.NONE.name))
            require(date != null || (time == null && !done && reminder == Reminder.NONE))
            HistoryEntry(
                text = row.getString("text"),
                created = created,
                appointment = date?.let { Appointment(it, time) },
                done = done,
                reminder = reminder,
                lineIndex = row.optInt("lineIndex", -1).takeIf { it >= 0 },
                repeat = Repeat.valueOf(row.optString("repeat", Repeat.NONE.name))
            )
        }
    } catch (e: DateTimeException) {
        throw IllegalArgumentException("Invalid entry date", e)
    }

    fun encode(root: Category): String {
        val header = JSONObject()
        if (root.isTagInventory) {
            header.put("version", VERSION)
                .put("inventory", encodeCategory(root))
                .put("tags", JSONArray(root.subcategory.map(::encodeCategory)))
        } else {
            // Parents come before their children, which is what reading relies on.
            header.put("categories", JSONArray(root.allCategories.sortedBy { it.id }.map(::encodeCategory)))
        }
        val items = JSONArray(root.allItems.sortedBy { it.id.toInt() }.map(::encodeItem))
        return JSONArray().put(header).put(JSONObject().put("items", items)).toString()
    }

    private fun encodeCategory(category: Category) = JSONObject().apply {
        put("id", category.id)
        put("name", category.name)
        put("itemids", JSONArray(category.currentItems.map { it.id }))
        if (category.supercategory == null) put("nextItemId", category.nextItemId)
        val packed = category.packedIds
        if (category.isPackingEnabled || packed.isNotEmpty()) {
            put("packingEnabled", category.isPackingEnabled)
            put("packed", JSONArray(packed))
        }
        if (category.customOrder.isNotEmpty()) put("itemOrder", JSONArray(category.allItems.map { it.id }))
    }

    private fun encodeItem(item: Item) = JSONObject().apply {
        put("id", item.id)
        put("name", item.name)
        put("comment", item.comment)
        put("history", encodeHistory(item.history))
        put("creationDate", item.creationDate)
        put("photoPathList", JSONArray(item.photoPathList))
    }

    fun encodeHistory(entries: List<HistoryEntry>) = JSONArray(entries.map(::encodeEntry))

    private fun encodeEntry(entry: HistoryEntry) = JSONObject().apply {
        put("type", if (entry.appointment == null) "comment" else "appointment")
        put("text", entry.text)
        entry.created?.let { put("created", it.toString()) }
        entry.appointment?.let { slot ->
            put("date", slot.date.toString())
            entry.lineIndex?.let { put("lineIndex", it) }
            slot.time?.let { put("time", it.toString()) }
            put("done", entry.done)
            if (entry.reminder != Reminder.NONE) put("reminder", entry.reminder.name)
            if (entry.repeat != Repeat.NONE) put("repeat", entry.repeat.name)
        }
    }

    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
    private fun JSONArray.strings() = List(length()) { getString(it) }
    private fun JSONObject.stringsOrNull(key: String) = if (has(key)) getJSONArray(key).strings() else null
    private fun JSONObject.stringOrNull(key: String) = if (has(key)) getString(key) else null
}
