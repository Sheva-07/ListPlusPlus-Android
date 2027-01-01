package de.myxes.listplusplus.data.lists

import de.myxes.listplusplus.domain.model.ListData

/** Where the lists are stored. Tests and previews replace it with one in memory. */
interface ListStorage {
    fun load(): ListData

    /** Commits [snapshot] as a new version or throws. Earlier versions are never touched. */
    fun save(snapshot: String)
}
