package de.myxes.listplusplus.domain.model

import java.util.UUID

/** Items in an order that the user can change: the whole inventory or the items of one tag. */
sealed class ItemList(var name: String) {
    abstract val id: String

    private val added = linkedSetOf<Item>()
    private val order = mutableListOf<String>()

    /** The items in the order they were added. */
    val members: Set<Item> get() = added

    /** The items as they are shown: in the order chosen by hand, the remaining ones by their ID. */
    val items: List<Item>
        get() {
            val rest = added.associateByTo(mutableMapOf()) { it.id }
            return order.mapNotNull { rest.remove(it) } + rest.values.sortedBy { it.id.toInt() }
        }

    /** The IDs of the order chosen by hand. Items can be missing from it. */
    val customOrder: List<String> get() = order.toList()

    /** Not used by the app, see [Packing]. */
    var packing: Packing? = null

    fun restoreOrder(ids: List<String>) {
        order.clear()
        order.addAll(ids)
    }

    /** Items are added and removed through [Inventory], which keeps all lists consistent. */
    internal fun link(item: Item) {
        added.add(item)
    }

    internal fun unlink(item: Item) {
        added.remove(item)
        order.remove(item.id)
        packing = packing?.let { it.copy(itemIds = it.itemIds - item.id) }
    }
}

/** The state of a packing mode that the app no longer has. It is only passed on, so that no document loses anything. */
data class Packing(val enabled: Boolean, val itemIds: List<String>)

class Tag(name: String, override val id: String = UUID.randomUUID().toString()) : ItemList(name)

/** Everything the user has stored: all items and all tags. An item can have any number of tags, or none. */
class Inventory(name: String = "Main") : ItemList(name) {
    override val id get() = ID

    private val allTags = mutableListOf<Tag>()
    val tags: List<Tag> get() = allTags

    /** IDs are never used twice, not even after an item was deleted. */
    var nextItemId = 0
        private set

    fun reserveIds(next: Int) {
        nextItemId = maxOf(nextItemId, next)
    }

    fun createItem(name: String, tags: Collection<Tag> = emptyList()): Item =
        Item(Item.formatId(nextItemId), name).also { add(it, tags) }

    fun add(item: Item, tags: Collection<Tag> = emptyList()) {
        reserveIds(Math.addExact(item.id.toInt(), 1))
        link(item)
        assign(item, tagsOf(item) + tags)
    }

    fun remove(item: Item) {
        allTags.forEach { it.unlink(item) }
        unlink(item)
    }

    fun createTag(name: String): Tag = Tag(name).also(::add)

    fun add(tag: Tag) {
        allTags.add(tag)
    }

    /** Its items stay in the inventory. */
    fun remove(tag: Tag) {
        allTags.remove(tag)
    }

    fun tagsOf(item: Item): List<Tag> = allTags.filter { item in it.members }

    /** Gives [item] exactly these tags. */
    fun assign(item: Item, tags: Collection<Tag>) {
        require(item in members && allTags.containsAll(tags))
        for (tag in allTags) if (tag in tags) tag.link(item) else tag.unlink(item)
    }

    companion object {
        const val ID = "000"
    }
}
