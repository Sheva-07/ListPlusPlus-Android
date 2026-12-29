package de.myxes.listplusplus.ui.item

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.domain.AppointmentRow
import de.myxes.listplusplus.domain.Period
import de.myxes.listplusplus.domain.TagSummary
import de.myxes.listplusplus.domain.appointments
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn

data class ItemPage(
    val id: String,
    val name: String,
    val comment: String,
    val photos: List<String>,
    val tags: List<TagSummary>,
    val next: AppointmentRow? = null
)

data class ItemUiState(val pages: List<ItemPage>, val selected: Int, val tags: List<TagSummary>)

sealed interface ItemEvent {
    data class Select(val id: String) : ItemEvent
    data class Assign(val id: String, val tags: Set<String>, val newNames: Set<String>) : ItemEvent
    data class RemovePhoto(val id: String, val path: String) : ItemEvent
}

class ItemViewModel(
    private val store: InventoryStore,
    private val savedState: SavedStateHandle
) : ViewModel() {
    // Swiping to an item with extra tags must not narrow the group on refresh.
    private var anchorId: String = checkNotNull(savedState["id"])
    private val selected = savedState.getStateFlow("selected", anchorId)

    val uiState = combine(store.state.filterNotNull(), selected) { state, id ->
        val item = store.item(id) ?: return@combine null
        // Global search may open a page outside the filtered list.
        val inList = state.items.any { it.id == id }
        val labels = state.allTags.map { if (inList) it else it.copy(active = false) }
        val pages = store.pages(store.item(anchorId) ?: item).map { entry ->
            ItemPage(
                id = entry.id,
                name = entry.name,
                comment = entry.comment,
                photos = entry.photoPathList.toList(),
                tags = labels.filter { entry.id in it.itemIds }.sortedByDescending { it.active },
                next = appointments(listOf(entry), Period.UPCOMING).firstOrNull()
            )
        }
        val index = pages.indexOfFirst { it.id == id }
        if (index < 0) null else ItemUiState(pages, index, labels)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onEvent(event: ItemEvent) {
        when (event) {
            is ItemEvent.Select -> savedState["selected"] = event.id
            is ItemEvent.RemovePhoto -> store.removePhoto(event.id, event.path)
            is ItemEvent.Assign -> {
                if (event.id == selected.value) anchorId = event.id
                store.assignTags(event.id, event.tags, event.newNames)
            }
        }
    }
}
