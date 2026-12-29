package de.myxes.listplusplus.data.inventory

import de.myxes.listplusplus.domain.logic.AppointmentRow
import de.myxes.listplusplus.domain.logic.Period
import de.myxes.listplusplus.domain.logic.TagFilter
import de.myxes.listplusplus.domain.logic.appointments
import de.myxes.listplusplus.domain.model.EntrySummary
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.InventoryState
import de.myxes.listplusplus.domain.model.Item
import de.myxes.listplusplus.domain.model.ItemList
import de.myxes.listplusplus.domain.model.Tag
import de.myxes.listplusplus.domain.model.TagSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDateTime

/**
 * The one inventory all screens work on. Owns the mutable domain model and publishes it
 * as immutable [InventoryState] snapshots. Every change is saved at once. Only the main thread may call it.
 */
class InventoryRepository(
    private val saves: SaveQueue,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val onTagChosen: (String) -> Unit = {}
) {
    private val _state = MutableStateFlow<InventoryState?>(null)
    /** Null until an inventory is loaded. */
    val state: StateFlow<InventoryState?> = _state.asStateFlow()

    /** True while the newest change could not be written. */
    val unsaved get() = saves.unsaved

    private var filter: TagFilter? = null
    private val selection get() = checkNotNull(filter) { "No inventory is loaded" }
    private var showConnections = true
    private var tagUses = emptyMap<String, Int>()
    private var revision = 0L
    private val colors = mutableMapOf<String, Int>()
    /** The list that was reordered last, with the order it had before. */
    private var orderBeforeMove: Pair<ItemList, List<String>>? = null

    val isLoaded get() = filter != null

    /** The loaded model, to read from. Changes only go through the functions below. */
    val current get() = selection.inventory

    suspend fun load() = open(saves.load())

    /** Replaces whatever is loaded by [inventory], which is already stored. */
    fun open(inventory: Inventory) {
        orderBeforeMove = null
        filter = TagFilter(inventory)
        refresh()
    }

    /** Forgets the loaded inventory, so that the next start of the app reads it again. */
    fun close() {
        orderBeforeMove = null
        filter = null
        _state.value = null
    }

    /** The document as it would be saved. */
    fun snapshot(): String = InventoryJson.write(current)

    fun retrySave() = saves.retry()

    /** How often each tag was chosen as a filter. It only influences the order of the tags. */
    fun updateTagUses(value: Map<String, Int>) {
        tagUses = value
        refresh()
    }

    fun item(id: String?) = filter?.inventory?.items?.firstOrNull { it.id == id }
    fun tag(id: String?) = filter?.inventory?.tags?.firstOrNull { it.id == id }

    /** Paging follows the list the entry was opened from. Outside of it, e.g. from the search, all entries. */
    fun pages(item: Item): List<Item> {
        val visible = selection.visible()
        return if (item in visible) visible else current.items
    }

    fun agenda(period: Period): List<AppointmentRow> =
        filter?.let { appointments(it.inventory.items, period, LocalDateTime.now(clock)) }.orEmpty()

    // Entries

    /** A new entry gets the chosen tags, which are the active filters unless some were removed. */
    fun createItem(name: String, tagIds: Set<String>): Item {
        val item = current.createItem(name, current.tags.filter { it.id in tagIds })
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
        current.remove(item)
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
        val list = selection.primary
        val before = list.customOrder
        if (!selection.moveVisible(source, target)) return false
        orderBeforeMove = list to before
        persist()
        return true
    }

    /** Takes back the last [moveItem] and nothing else. Saved as a version of its own, like every change. */
    fun undoMove() {
        val (list, order) = orderBeforeMove ?: return
        orderBeforeMove = null
        if (list is Tag && list !in current.tags) return
        val present = list.items.mapTo(hashSetOf()) { it.id }
        list.restoreOrder(order.filter { it in present })
        persist()
    }

    /** The tags of the other entries called [name], or null if there is no such entry. */
    fun namesakeTags(name: String, exceptId: String? = null): List<String>? {
        val others = current.items.filter { it.id != exceptId && it.name.equals(name, ignoreCase = true) }
        if (others.isEmpty()) return null
        return others.flatMap(current::tagsOf).map { it.name }.distinct()
    }

    // Tags of an entry

    /** Assigns exactly the existing tags [tagIds] and creates the ones named in [newNames]. */
    fun assignTags(itemId: String, tagIds: Set<String>, newNames: Set<String>) {
        val item = item(itemId) ?: return
        val tags = current.tags.filterTo(linkedSetOf()) { it.id in tagIds }
        newNames.mapTo(tags) { name ->
            current.tags.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: current.createTag(name)
        }
        assign(item, tags)
    }

    /** Dropping an entry onto a tag adds that tag. */
    fun addTagToItem(itemId: String, tagId: String) {
        val item = item(itemId) ?: return
        val tag = tag(tagId) ?: return
        if (item !in selection.visible()) return
        val tags = current.tagsOf(item)
        if (tag !in tags) assign(item, tags + tag)
    }

    fun removeTagFromItem(itemId: String, tagId: String) {
        val item = item(itemId) ?: return
        val tag = tag(tagId) ?: return
        val tags = current.tagsOf(item)
        if (tag in tags) assign(item, tags - tag)
    }

    private fun assign(item: Item, tags: Collection<Tag>) {
        current.assign(item, tags)
        persist()
    }

    // Tags

    /** A new tag becomes part of the filter. */
    fun createTag(name: String) {
        choose(current.createTag(name))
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
        current.remove(tag)
        persist()
    }

    fun isTagNameTaken(name: String, exceptId: String? = null) =
        current.tags.any { it.id != exceptId && it.name.equals(name, ignoreCase = true) }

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

    private fun choose(tag: Tag) {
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
        saves.save(snapshot())
        refresh()
    }

    private fun refresh() {
        val filter = filter ?: return
        val inventory = filter.inventory
        val active = filter.active
        inventory.tags.forEach { tag -> if (tag.id !in colors) colors[tag.id] = colors.size }
        fun Tag.summary(count: Int = members.size) = TagSummary(
            id = id,
            name = name,
            itemIds = members.mapTo(hashSetOf()) { it.id },
            count = count,
            pinned = this === filter.pinned,
            active = this in active,
            colorIndex = colors.getValue(id)
        )
        val now = LocalDateTime.now(clock)
        val tomorrow = now.toLocalDate().plusDays(1)
        _state.value = InventoryState(
            revision = ++revision,
            activeTags = active.map { it.summary() },
            tags = filter.suggestions(tagUses).map { (tag, count) -> tag.summary(count) },
            allTags = inventory.tags.map { it.summary() },
            items = filter.visible().map { EntrySummary(it.id, it.name) },
            totalCount = inventory.items.size,
            showConnections = showConnections,
            appointmentSoon = appointments(inventory.items, Period.UPCOMING, now).any { !it.slot.date.isAfter(tomorrow) }
        )
    }
}
