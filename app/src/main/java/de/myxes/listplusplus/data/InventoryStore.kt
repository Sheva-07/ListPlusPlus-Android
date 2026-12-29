package de.myxes.listplusplus.data

import de.myxes.listplusplus.domain.AppointmentRow
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.EntrySummary
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.InventoryState
import de.myxes.listplusplus.domain.Item
import de.myxes.listplusplus.domain.Period
import de.myxes.listplusplus.domain.TagFilter
import de.myxes.listplusplus.domain.TagSummary
import de.myxes.listplusplus.domain.appointments
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * Owns the mutable domain model and publishes it as immutable [InventoryState] snapshots.
 * Every change is saved at once. Only the main thread may call it.
 */
class InventoryStore(
    private val session: InventorySession,
    private val onTagChosen: (String) -> Unit = {}
) {
    private val _state = MutableStateFlow<InventoryState?>(null)
    /** Null until an inventory is loaded. */
    val state: StateFlow<InventoryState?> = _state.asStateFlow()

    private var filter: TagFilter? = null
    private val selection get() = checkNotNull(filter) { "No inventory is loaded" }
    private var showConnections = true
    private var usage = TagUsage()
    private var revision = 0L
    private val colors = mutableMapOf<String, Int>()
    /** The list that was reordered last, with the order it had before. */
    private var orderBeforeMove: Pair<Category, List<String>>? = null

    val isLoaded get() = filter != null

    /** The loaded model, to read from. Changes only go through the functions below. */
    val root get() = selection.root

    fun bind(root: Category) {
        orderBeforeMove = null
        filter = TagFilter(root)
        refresh()
    }

    /** Forgets the loaded inventory, so that the next screen reads it again. */
    fun clear() {
        orderBeforeMove = null
        filter = null
        _state.value = null
    }

    /** The document as it would be saved. */
    fun snapshot(): String = InventoryCodec.encode(root)

    fun updateUsage(value: TagUsage) {
        usage = value
        refresh()
    }

    fun item(id: String?) = filter?.root?.allItems?.firstOrNull { it.id == id }
    fun tag(id: String?) = filter?.root?.subcategory?.firstOrNull { it.id == id }

    /** Paging follows the list the entry was opened from. Outside of it, e.g. from the search, all entries. */
    fun pages(item: Item): List<Item> {
        val visible = selection.visible()
        return if (item in visible) visible else root.allItems
    }

    fun agenda(period: Period): List<AppointmentRow> =
        filter?.let { appointments(it.root.allItems, period) }.orEmpty()

    // Entries

    /** A new entry gets the chosen tags, which are the active filters unless some were removed. */
    fun createItem(name: String, tagIds: Set<String>): Item {
        val item = Item(name, root)
        root.assign(item, root.subcategory.filter { it.id in tagIds })
        persist()
        return item
    }

    fun renameItem(id: String, name: String) {
        val item = item(id) ?: return
        item.name = name
        persist()
    }

    fun removeItem(id: String) {
        val item = item(id) ?: return
        root.deleteItem(item)
        persist()
    }

    /** Replaces the notes and appointments of an entry. */
    fun updateHistory(itemId: String, entries: List<HistoryEntry>) {
        val history = item(itemId)?.history ?: return
        if (entries == history) return
        history.clear()
        history.addAll(entries)
        persist()
    }

    /** The first of [paths] becomes the first photo of the entry. Saved as one version. */
    fun addPhotos(itemId: String, paths: List<String>) {
        val item = item(itemId) ?: return
        item.photoPathList.addAll(0, paths)
        persist()
    }

    fun removePhoto(itemId: String, path: String) {
        if (item(itemId)?.photoPathList?.remove(path) == true) persist()
    }

    /** Reorders within the shown list. Returns whether anything changed. */
    fun moveItem(sourceId: String, targetId: String): Boolean {
        val source = item(sourceId) ?: return false
        val target = item(targetId) ?: return false
        val owner = selection.primary
        val before = owner.customOrder
        if (!selection.moveVisible(source, target)) return false
        orderBeforeMove = owner to before
        persist()
        return true
    }

    /** Takes back the last [moveItem] and nothing else. Saved as a version of its own, like every change. */
    fun undoMove() {
        val (owner, order) = orderBeforeMove ?: return
        orderBeforeMove = null
        if (owner !in root.allCategories) return
        val present = owner.allItems.mapTo(hashSetOf()) { it.id }
        owner.restoreOrder(order.filter { it in present })
        persist()
    }

    /** The tags of the other entries called [name], or null if there is no such entry. */
    fun namesakeTags(name: String, exceptId: String? = null): List<String>? {
        val others = root.allItems.filter { it.id != exceptId && it.name.equals(name, ignoreCase = true) }
        if (others.isEmpty()) return null
        return others.flatMap(root::memberships).map { it.name }.distinct()
    }

    // Tags of an entry

    /** Assigns exactly the existing tags [tagIds] and creates the ones named in [newNames]. */
    fun assignTags(itemId: String, tagIds: Set<String>, newNames: Set<String>) {
        val item = item(itemId) ?: return
        val tags = root.subcategory.filterTo(linkedSetOf()) { it.id in tagIds }
        newNames.mapTo(tags) { name ->
            root.subcategory.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: Category(name, root)
        }
        assign(item, tags.toList())
    }

    /** Dropping an entry onto a tag adds that tag. */
    fun addTagToItem(itemId: String, tagId: String) {
        val item = item(itemId) ?: return
        val tag = tag(tagId) ?: return
        if (item !in selection.visible()) return
        val tags = root.memberships(item)
        if (tag !in tags) assign(item, tags + tag)
    }

    fun removeTagFromItem(itemId: String, tagId: String) {
        val item = item(itemId) ?: return
        val tag = tag(tagId) ?: return
        val tags = root.memberships(item)
        if (tag in tags) assign(item, tags - tag)
    }

    private fun assign(item: Item, tags: List<Category>) {
        root.assign(item, tags)
        persist()
    }

    // Tags

    /** A new tag becomes part of the filter. */
    fun createTag(name: String) {
        val tag = Category(name, root)
        choose(tag)
        persist()
    }

    fun renameTag(id: String, name: String) {
        val tag = tag(id) ?: return
        tag.name = name
        persist()
    }

    fun removeTag(id: String) {
        val tag = tag(id) ?: return
        selection.forget(tag)
        persist()
    }

    fun isTagNameTaken(name: String, exceptId: String? = null) =
        root.subcategory.any { it.id != exceptId && it.name.equals(name, ignoreCase = true) }

    // What is shown. None of it is saved.

    /** Shows only the entries of this tag. */
    fun select(tagId: String) {
        val tag = tag(tagId) ?: return
        selection.select(tag)
        refresh()
    }

    fun toggle(tagId: String) {
        choose(tag(tagId) ?: return)
        refresh()
    }

    private fun choose(tag: Category) {
        if (tag !in selection.active) onTagChosen(tag.id)
        selection.toggle(tag)
    }

    /** Leave this tag's filter and keep it on top of the tag column as a drop target. */
    fun pin(tagId: String) {
        val tag = tag(tagId) ?: return
        selection.pin(tag)
        refresh()
    }

    fun toggleConnections() {
        showConnections = !showConnections
        refresh()
    }

    private fun persist() {
        session.save(snapshot())
        refresh()
    }

    private fun refresh() {
        val filter = filter ?: return
        val root = filter.root
        val active = filter.active
        root.subcategory.forEach { tag -> if (tag.id !in colors) colors[tag.id] = colors.size }
        fun Category.summary(count: Int = currentItems.size) = TagSummary(
            id = id,
            name = name,
            itemIds = currentItems.mapTo(hashSetOf()) { it.id },
            count = count,
            pinned = this === filter.pinned,
            active = this in active,
            colorIndex = colors.getValue(id)
        )
        val tomorrow = LocalDate.now().plusDays(1)
        _state.value = InventoryState(
            revision = ++revision,
            activeTags = active.map { it.summary() },
            tags = filter.suggestions(usage.favorites, usage.uses).map { (tag, count) -> tag.summary(count) },
            allTags = root.subcategory.map { it.summary() },
            items = filter.visible().map { EntrySummary(it.id, it.name) },
            totalCount = root.allItems.size,
            showConnections = showConnections,
            appointmentSoon = appointments(root.allItems, Period.UPCOMING).any { !it.slot.date.isAfter(tomorrow) }
        )
    }
}
