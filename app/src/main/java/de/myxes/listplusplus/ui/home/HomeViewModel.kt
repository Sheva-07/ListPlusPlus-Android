package de.myxes.listplusplus.ui.home

import de.myxes.listplusplus.data.inventory.InventoryRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class HomeViewModel(private val inventory: InventoryRepository) : HomeViewModelApi() {
    override val state = inventory.state

    private val _moved = Channel<Unit>(Channel.BUFFERED)
    override val moved = _moved.receiveAsFlow()

    override fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.ToggleConnections -> inventory.toggleConnections()
            is HomeEvent.ToggleTag -> inventory.toggle(event.id)
            is HomeEvent.PinTag -> inventory.pin(event.id)
            is HomeEvent.MoveItem -> if (inventory.moveItem(event.sourceId, event.targetId)) _moved.trySend(Unit)
            HomeEvent.UndoMove -> inventory.undoMove()
            is HomeEvent.AddTagToItem -> inventory.addTagToItem(event.itemId, event.tagId)
        }
    }
}
