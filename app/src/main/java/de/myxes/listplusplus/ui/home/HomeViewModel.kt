package de.myxes.listplusplus.ui.home

import androidx.lifecycle.SavedStateHandle
import de.myxes.listplusplus.data.lists.ListRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class HomeViewModel(
    private val lists: ListRepository,
    private val savedState: SavedStateHandle
) : HomeViewModelApi() {
    override val state = lists.state
    override val showConnections = savedState.getStateFlow("showConnections", true)

    private val _moved = Channel<Unit>(Channel.BUFFERED)
    override val moved = _moved.receiveAsFlow()

    override fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.ToggleConnections -> savedState["showConnections"] = !showConnections.value
            is HomeEvent.ToggleTag -> lists.toggle(event.id)
            is HomeEvent.PinTag -> lists.pin(event.id)
            is HomeEvent.MoveItem -> if (lists.moveItem(event.sourceId, event.targetId)) _moved.trySend(Unit)
            HomeEvent.UndoMove -> lists.undoMove()
            is HomeEvent.AddTagToItem -> lists.addTagToItem(event.itemId, event.tagId)
        }
    }
}
