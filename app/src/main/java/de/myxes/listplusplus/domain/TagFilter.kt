package de.myxes.listplusplus.domain

/** Selection is UI state. Removing a tag never removes an item from the inventory. */
class TagFilter(val root: Category) {
    private val selected = linkedSetOf<Category>()
    val active get() = selected.toList()

    /** The list whose order is shown and changed: the first chosen tag, or the whole inventory. */
    val primary get() = selected.firstOrNull() ?: root

    /** A tag kept first in the tag column, even without matches, until the filter changes. */
    var pinned: Category? = null
        private set

    fun select(tag: Category) {
        selected.clear()
        toggle(tag)
    }

    fun toggle(tag: Category) {
        require(tag in root.subcategory)
        pinned = null
        if (!selected.add(tag)) selected.remove(tag)
    }

    /** Leave the filter of [tag] but keep it on top, so entries of the remaining filter can be dragged onto it. */
    fun pin(tag: Category) {
        if (tag in selected) toggle(tag)
        pinned = tag
    }

    fun forget(tag: Category) {
        selected.remove(tag)
        if (pinned === tag) pinned = null
        root.subcategory.remove(tag)
    }

    /** The items that have all chosen tags. */
    fun visible(): List<Item> {
        val others = selected.drop(1).map { it.currentItems.toHashSet() }
        return primary.allItems.filter { item -> others.all { item in it } }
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
        val owner = primary
        owner.restoreOrder(owner.allItems.map { if (it in slots) reordered.next().id else it.id })
        return true
    }

    /** Counts describe the intersection after adding each tag. */
    fun suggestions(favorites: Set<String>, uses: Map<String, Int>): Map<Category, Int> {
        val scope = if (selected.isEmpty()) null else visible().toHashSet()
        val counts = root.subcategory.asSequence()
            .filterNot { it in selected }
            .associateWith { tag ->
                if (scope == null) tag.currentItems.size else tag.currentItems.count { it in scope }
            }
        return counts.keys
            .filter { scope == null || counts.getValue(it) > 0 || it === pinned }
            // The pinned tag keeps its place on top, so repeated drops land on the same row.
            .sortedWith(compareByDescending<Category> { it === pinned }
                .thenByDescending { counts.getValue(it) }
                .thenByDescending { it.id in favorites }
                .thenByDescending { uses[it.id] ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .associateWith { counts.getValue(it) }
    }
}
