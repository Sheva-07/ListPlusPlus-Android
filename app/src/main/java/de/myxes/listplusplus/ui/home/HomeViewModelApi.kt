package de.myxes.listplusplus.ui.home

import androidx.lifecycle.ViewModel
import de.myxes.listplusplus.domain.model.InventoryState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

sealed interface HomeEvent {
    data object ToggleConnections : HomeEvent
    data class ToggleTag(val id: String) : HomeEvent
    data class PinTag(val id: String) : HomeEvent
    data class MoveItem(val sourceId: String, val targetId: String) : HomeEvent
    data object UndoMove : HomeEvent
    data class AddTagToItem(val itemId: String, val tagId: String) : HomeEvent
}

/** What [HomeScreen] uses. The app binds [HomeViewModel] to it, the previews an invented one. */
abstract class HomeViewModelApi : ViewModel() {
    /** Null until an inventory is loaded. */
    abstract val state: StateFlow<InventoryState?>

    /** Emits once for every reordered entry, which can be undone for a moment. */
    abstract val moved: Flow<Unit>

    abstract fun onEvent(event: HomeEvent)
}
