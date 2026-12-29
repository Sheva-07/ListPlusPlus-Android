package de.myxes.listplusplus.ui.agenda

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.domain.logic.Period
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class AgendaViewModel(
    private val inventory: InventoryRepository,
    private val savedState: SavedStateHandle
) : AgendaViewModelApi() {
    private val period = savedState.getStateFlow("period", Period.UPCOMING)

    override val uiState = combine(inventory.state, period) { _, period -> AgendaUiState(period, inventory.agenda(period)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgendaUiState(period.value))

    override fun show(value: Period) {
        savedState["period"] = value
    }
}
