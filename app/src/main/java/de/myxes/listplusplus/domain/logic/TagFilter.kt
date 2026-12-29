package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.domain.model.ItemList
import de.myxes.listplusplus.domain.model.Tag

/** The tags chosen as a filter, and what is shown because of them. None of it is stored. */
class TagFilter(val inventory: Inventory) {
    private val selected = linkedSetOf<Tag>()
    val active get() = selected.toList()

    /** The list whose order is shown and changed: the first chosen tag, or the whole inventory. */
    val primary: ItemList get() = selected.firstOrNull() ?: inventory

    /** A tag kept first in the tag column, even without matches, until the filter changes. */
    var pinned: Tag? = null
        private set

    fun select(tag: Tag) {
        selected.clear()
        toggle(tag)
    }

    fun toggle(tag: Tag) {
        require(tag in inventory.tags)
        pinned = null
        if (!selected.add(tag)) selected.remove(tag)
    }

    /** Leave the filter of [tag] but keep it on top, so entries of the remaining filter can be dragged onto it. */
    fun pin(tag: Tag) {
        if (tag in selected) toggle(tag)
        pinned = tag
    }

    /** Has to be called when [tag] is deleted. */
    fun forget(tag: Tag) {
        selected.remove(tag)
        if (pinned === tag) pinned = null
    }

    /** The items that have all chosen tags. */
    fun visible(): List<Item> {
        val others = selected.drop(1)
        return primary.items.filter { item -> others.all { item in it.members } }
    }

    /** Insert at the target's visible position, leaving hidden slots and other tags untouched. */
    fun moveVisible(source: Item, target: Item): Boolean {
        val shown = visible().toMutableList()
        val from = shown.indexOf(source)
        val to = shown.indexOf(target)
        if (from < 0 || to < 0 || from == to) return false
        shown.add(to, shown.removeAt(from))
        val slots = shown.toHashSet()
        val reordered = shown.iterator()
        val list = primary
        list.restoreOrder(list.items.map { if (it in slots) reordered.next().id else it.id })
        return true
    }

    /**
     * The tags that can be added to the filter, best first, with the number of items that would
     * be left. [uses] says how often each tag was chosen before.
     */
    fun suggestions(uses: Map<String, Int>): Map<Tag, Int> {
        val scope = if (selected.isEmpty()) null else visible().toHashSet()
        val counts = inventory.tags
            .filterNot { it in selected }
            .associateWith { tag -> if (scope == null) tag.members.size else tag.members.count { it in scope } }
        return counts.keys
            .filter { scope == null || counts.getValue(it) > 0 || it === pinned }
            // The pinned tag keeps its place on top, so repeated drops land on the same row.
            .sortedWith(compareByDescending<Tag> { it === pinned }
                .thenByDescending { counts.getValue(it) }
                .thenByDescending { uses[it.id] ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .associateWith { counts.getValue(it) }
    }
}
