package de.myxes.listplusplus.domain

import java.util.Locale
import java.util.UUID

/**
 * A tag, or the inventory that holds all tags and items.
 * Legacy folder trees are supported for import. New inventories have a single item registry.
 */
class Category private constructor(
    private val registry: Boolean,
    val supercategory: Category?,
    var id: String,
    var name: String
) {
    val subcategory = arrayListOf<Category>()
    val currentItems = arrayListOf<Item>()
    val main: Category get() = supercategory?.main ?: this
    val isTagInventory get() = main.registry
    var nextItemId = 0
        private set
    private val order = mutableListOf<String>()

    /** Earlier versions had a packing mode. Its values are only kept, so that old documents lose nothing. */
    var isPackingEnabled = false
    private val packed = linkedSetOf<String>()

    /** The root of a legacy folder tree. */
    constructor() : this(registry = false, supercategory = null, id = ROOT_ID, name = ROOT_NAME)

    constructor(name: String, parent: Category) : this(
        registry = false,
        supercategory = parent,
        id = if (parent.registry) UUID.randomUUID().toString() else parent.id + formatId(parent.subcategory.size),
        name = name
    ) {
        require(!parent.isTagInventory || parent.registry)
        parent.subcategory.add(this)
    }

    companion object {
        private const val ROOT_ID = "000"
        private const val ROOT_NAME = "Main"

        fun inventory() = Category(registry = true, supercategory = null, id = ROOT_ID, name = ROOT_NAME)
        fun formatId(number: Int) = String.format(Locale.ROOT, "%03d", number)
    }

    fun allocateItemId(): String {
        val value = main.nextItemId
        main.reserveIds(Math.addExact(value, 1))
        return formatId(value)
    }

    fun reserveIds(next: Int) { nextItemId = maxOf(nextItemId, next) }

    val allCategories: List<Category> get() = listOf(this) + subcategory.flatMap { it.allCategories }

    fun addItem(item: Item) {
        supercategory?.takeIf { it.registry }?.addItem(item)
        if (item !in currentItems) currentItems.add(item)
        main.reserveIds(Math.addExact(item.id.toInt(), 1))
    }

    private fun detach(item: Item) {
        currentItems.remove(item)
        order.remove(item.id)
        packed.remove(item.id)
    }

    fun deleteItem(item: Item) = main.allCategories.forEach { it.detach(item) }
    fun memberships(item: Item) = main.allCategories.filter { !it.registry && item in it.currentItems }
    fun assign(item: Item, selected: List<Category>) {
        val groups = main.allCategories.filterNot { it.registry }
        require((isTagInventory || selected.isNotEmpty()) && groups.containsAll(selected))
        if (isTagInventory) main.addItem(item)
        groups.forEach { if (it in selected) it.addItem(item) else it.detach(item) }
    }

    val allItems: List<Item> get() {
        val visible = (if (registry) currentItems else allCategories.flatMap { it.currentItems })
            .associateByTo(mutableMapOf()) { it.id }
        return order.mapNotNull { visible.remove(it) } + visible.values.sortedBy { it.id.toInt() }
    }

    /** The order chosen by hand. Items missing from it follow by their ID. */
    val customOrder get() = order.toList()
    fun restoreOrder(ids: List<String>) { order.clear(); order.addAll(ids) }

    val packedIds get() = allItems.map { it.id }.filter { it in packed }
    fun restorePacked(ids: List<String>) { packed.clear(); packed.addAll(ids) }
}
