package de.myxes.listplusplus.ui.home.board

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateSetOf
import de.myxes.listplusplus.domain.model.InventoryState

/** The rows of both columns whose buttons are revealed. Several can be open at the same time. */
@Stable
internal class OpenSwipes {
    private val rows = mutableStateSetOf<RowRef>()
    val any get() = rows.isNotEmpty()

    operator fun contains(row: RowRef) = row in rows

    operator fun set(row: RowRef, open: Boolean) {
        if (open) rows.add(row) else rows.remove(row)
    }

    fun close() = rows.clear()

    /** Forgets rows that were deleted or filtered out. Otherwise Back would first close something invisible. */
    fun keepShown(state: InventoryState) {
        if (rows.isEmpty()) return
        val shown = state.tags.mapTo(hashSetOf()) { RowRef(true, it.id) }
        state.items.mapTo(shown) { RowRef(false, it.id) }
        rows.retainAll(shown)
    }
}
