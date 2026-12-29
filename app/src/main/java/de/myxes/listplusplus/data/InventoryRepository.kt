package de.myxes.listplusplus.data

import de.myxes.listplusplus.domain.Category

interface InventoryRepository {
    fun load(): Category
    /** Commits [snapshot] as a new version or throws. Earlier versions are never touched. */
    fun save(snapshot: String)
}
