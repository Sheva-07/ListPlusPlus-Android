package de.myxes.listplusplus.data.inventory

import de.myxes.listplusplus.domain.model.Inventory

/** Where the inventory is stored. Tests and previews replace it with one in memory. */
interface InventoryStorage {
    fun load(): Inventory

    /** Commits [snapshot] as a new version or throws. Earlier versions are never touched. */
    fun save(snapshot: String)
}
