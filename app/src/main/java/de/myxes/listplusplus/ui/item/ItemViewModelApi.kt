package de.myxes.listplusplus.ui.item

import androidx.lifecycle.ViewModel
import de.myxes.listplusplus.domain.logic.AppointmentRow
import de.myxes.listplusplus.domain.model.TagSummary
import kotlinx.coroutines.flow.StateFlow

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

/** What [ItemScreen] uses. The app binds [ItemViewModel] to it, the previews an invented one. */
abstract class ItemViewModelApi : ViewModel() {
    /** Null until the entry is found. */
    abstract val uiState: StateFlow<ItemUiState?>

    abstract fun onEvent(event: ItemEvent)
}
