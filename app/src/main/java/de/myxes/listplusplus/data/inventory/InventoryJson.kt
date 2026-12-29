package de.myxes.listplusplus.data.inventory

import de.myxes.listplusplus.data.legacy.LegacyDocument
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.domain.model.ItemList
import de.myxes.listplusplus.domain.model.Packing
import de.myxes.listplusplus.domain.model.Repeat
import de.myxes.listplusplus.domain.model.Tag
import org.json.JSONArray
import org.json.JSONObject
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The stored JSON document: an array of a header with the inventory and its tags, and an object
 * with all items. Writing always uses the newest version, older ones are read by [LegacyDocument].
 */
object InventoryJson {
    private const val VERSION = 3

    fun isCurrent(document: JSONArray): Boolean = document.getJSONObject(0).let { header ->
        header.has("tags") && header.optInt("version", 0) >= VERSION
    }

    /** Reads a document of any version and rejects it if anything in it contradicts itself. */
    fun read(document: JSONArray): Inventory =
        if (isCurrent(document)) readTags(document) else LegacyDocument.read(document)

    /** Reads a document with tags, which exist since version 2. */
    internal fun readTags(document: JSONArray): Inventory {
        val items = readItems(document)
        val header = document.getJSONObject(0)
        require(header.getInt("version") in 2..VERSION && !header.has("categories"))

        val main = header.getJSONObject("inventory")
        val inventory = Inventory(main.getString("name"))
        require(main.getString("id") == inventory.id)
        inventory.reserveIds(main.optInt("nextItemId", 0))
        val all = readMembers(main, items)
        require(all.size == items.size)
        all.forEach { inventory.add(it) }
        inventory.readArrangement(main)

        val ids = hashSetOf(inventory.id)
        for (row in header.getJSONArray("tags").objects()) {
            val tag = Tag(row.getString("name"), row.getString("id"))
            require(tag.id.isNotBlank() && tag.name.isNotBlank() && ids.add(tag.id))
            inventory.add(tag)
            readMembers(row, items).forEach(tag::link)
            tag.readArrangement(row)
        }
        return inventory
    }

    private fun ItemList.readArrangement(row: JSONObject) {
        val ids = members.mapTo(hashSetOf()) { it.id }
        readOrder(row, ids)?.let(::restoreOrder)
        packing = readPacking(row, ids)
    }

    internal fun readItems(document: JSONArray): Map<String, Item> {
        require(document.length() == 2)
        val items = document.getJSONObject(1).getJSONArray("items").objects().map(::readItem)
        return items.associateBy { it.id }.also { require(it.size == items.size) }
    }

    /** The items a tag or folder refers to. */
    internal fun readMembers(row: JSONObject, items: Map<String, Item>): List<Item> {
        val ids = row.getJSONArray("itemids").strings()
        require(ids.distinct().size == ids.size)
        return ids.map { requireNotNull(items[it]) }
    }

    /** The order chosen by hand. It has to name exactly the [visible] items. */
    internal fun readOrder(row: JSONObject, visible: Set<String>): List<String>? =
        row.stringsOrNull("itemOrder")?.also { require(it.size == visible.size && it.toSet() == visible) }

    internal fun readPacking(row: JSONObject, visible: Set<String>): Packing? {
        val packed = row.stringsOrNull("packed").orEmpty()
        require(packed.distinct().size == packed.size && visible.containsAll(packed))
        return Packing(row.optBoolean("packingEnabled", false), packed).takeIf { it.enabled || packed.isNotEmpty() }
    }

    private fun readItem(row: JSONObject): Item {
        val id = row.getString("id")
        // The first versions stored a single photo and no history.
        val photos = row.stringsOrNull("photoPathList") ?: listOf(row.getString("photoPath"))
        val item = Item(id, row.getString("name"), row.getString("creationDate"), photos.toMutableList())
        require(id == item.id && id.toInt() >= 0)
        val comment = row.getString("comment")
        if (row.has("history")) item.history.addAll(readHistory(row.getJSONArray("history")))
        else item.comment = comment
        return item
    }

    fun readHistory(rows: JSONArray): List<HistoryEntry> = try {
        rows.objects().map { row ->
            val created = row.stringOrNull("created")?.let(LocalDateTime::parse)
            val time = row.stringOrNull("time")?.let(LocalTime::parse)
            val date = row.stringOrNull("date")?.let(LocalDate::parse)
            val done = row.optBoolean("done", false)
            val reminder = row.stringOrNull("reminder")?.takeIf { it != NO_REMINDER }
            require(reminder == null || reminder in reminders)
            require(date != null || (time == null && !done && reminder == null))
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

    fun write(inventory: Inventory): String {
        val header = JSONObject()
            .put("version", VERSION)
            .put("inventory", writeList(inventory).put("nextItemId", inventory.nextItemId))
            .put("tags", JSONArray(inventory.tags.map(::writeList)))
        val items = JSONArray(inventory.members.sortedBy { it.id.toInt() }.map(::writeItem))
        return JSONArray().put(header).put(JSONObject().put("items", items)).toString()
    }

    private fun writeList(list: ItemList) = JSONObject().apply {
        val shown = list.items.map { it.id }
        put("id", list.id)
        put("name", list.name)
        put("itemids", JSONArray(list.members.map { it.id }))
        if (list.customOrder.isNotEmpty()) put("itemOrder", JSONArray(shown))
        list.packing?.takeIf { it.enabled || it.itemIds.isNotEmpty() }?.let { packing ->
            put("packingEnabled", packing.enabled)
            put("packed", JSONArray(shown.filter { it in packing.itemIds }))
        }
    }

    private fun writeItem(item: Item) = JSONObject().apply {
        put("id", item.id)
        put("name", item.name)
        put("comment", item.comment)
        put("history", writeHistory(item.history))
        put("creationDate", item.creationDate)
        put("photoPathList", JSONArray(item.photoPathList))
    }

    fun writeHistory(entries: List<HistoryEntry>) = JSONArray(entries.map(::writeEntry))

    private fun writeEntry(entry: HistoryEntry) = JSONObject().apply {
        put("type", if (entry.appointment == null) "comment" else "appointment")
        put("text", entry.text)
        entry.created?.let { put("created", it.toString()) }
        entry.appointment?.let { slot ->
            put("date", slot.date.toString())
            entry.lineIndex?.let { put("lineIndex", it) }
            slot.time?.let { put("time", it.toString()) }
            put("done", entry.done)
            entry.reminder?.let { put("reminder", it) }
            if (entry.repeat != Repeat.NONE) put("repeat", entry.repeat.name)
        }
    }

    private const val NO_REMINDER = "NONE"
    private val reminders = setOf("AT", "QUARTER", "HOUR", "DAY")
}

internal fun JSONArray.objects() = List(length()) { getJSONObject(it) }
private fun JSONArray.strings() = List(length()) { getString(it) }
private fun JSONObject.stringsOrNull(key: String) = if (has(key)) getJSONArray(key).strings() else null
private fun JSONObject.stringOrNull(key: String) = if (has(key)) getString(key) else null
