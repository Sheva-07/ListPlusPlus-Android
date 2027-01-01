package de.myxes.listplusplus.ui.item

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.lists.ListRepository
import de.myxes.listplusplus.domain.logic.Period
import de.myxes.listplusplus.domain.logic.appointments
import de.myxes.listplusplus.domain.logic.comment
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn

class ItemViewModel(
    private val lists: ListRepository,
    private val savedState: SavedStateHandle
) : ItemViewModelApi() {
    // Swiping to an item with extra tags must not narrow the group on refresh.
    private var anchorId: String = checkNotNull(savedState["id"])
    private val selected = savedState.getStateFlow("selected", anchorId)

    override val uiState = combine(lists.state.filterNotNull(), selected) { state, id ->
        val item = lists.item(id) ?: return@combine null
        // Global search may open a page outside the filtered list.
        val inList = state.items.any { it.id == id }
        val labels = state.allTags.map { if (inList) it else it.copy(active = false) }
        val pages = lists.pages(lists.item(anchorId) ?: item).map { entry ->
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

    override fun onEvent(event: ItemEvent) {
        when (event) {
            is ItemEvent.Select -> savedState["selected"] = event.id
            is ItemEvent.RemovePhoto -> lists.removePhoto(event.id, event.path)
            is ItemEvent.Assign -> {
                if (event.id == selected.value) anchorId = event.id
                lists.assignTags(event.id, event.tags, event.newNames)
            }
        }
    }
}
