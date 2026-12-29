package de.myxes.listplusplus.domain

/** A tag as the screens show it. [count] is set for tags of the tag column. */
data class TagSummary(
    val id: String,
    val name: String,
    val itemIds: Set<String>,
    val count: Int = itemIds.size,
    val pinned: Boolean = false,
    val active: Boolean = false,
    /** Position in the line palette. A tag keeps it for as long as the app runs. */
    val colorIndex: Int = 0
)

data class EntrySummary(val id: String, val name: String)

/**
 * An immutable snapshot of what the home screen shows. The domain model itself is mutable;
 * [revision] grows with every change, so that screens derived from the model are recomputed
 * even when nothing visible on the home screen differs.
 */
data class InventoryState(
    val revision: Long,
    val activeTags: List<TagSummary>,
    /** The tag column, in the order of its counts. */
    val tags: List<TagSummary>,
    /** Every tag, in its stored order. */
    val allTags: List<TagSummary>,
    val items: List<EntrySummary>,
    val totalCount: Int,
    val showConnections: Boolean,
    val appointmentSoon: Boolean
) {
    fun membershipsOf(itemId: String) = allTags.filter { itemId in it.itemIds }
}
