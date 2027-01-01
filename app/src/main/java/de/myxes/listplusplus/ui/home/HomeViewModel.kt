package de.myxes.listplusplus.ui.home

import de.myxes.listplusplus.data.lists.ListRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class HomeViewModel(private val lists: ListRepository) : HomeViewModelApi() {
    override val state = lists.state

    private val _moved = Channel<Unit>(Channel.BUFFERED)
    override val moved = _moved.receiveAsFlow()

    override fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.ToggleConnections -> lists.toggleConnections()
            is HomeEvent.ToggleTag -> lists.toggle(event.id)
            is HomeEvent.PinTag -> lists.pin(event.id)
            is HomeEvent.MoveItem -> if (lists.moveItem(event.sourceId, event.targetId)) _moved.trySend(Unit)
            HomeEvent.UndoMove -> lists.undoMove()
            is HomeEvent.AddTagToItem -> lists.addTagToItem(event.itemId, event.tagId)
        }
    }
}
