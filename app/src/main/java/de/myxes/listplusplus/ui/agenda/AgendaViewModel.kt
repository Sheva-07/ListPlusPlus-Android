package de.myxes.listplusplus.ui.agenda

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.domain.AppointmentRow
import de.myxes.listplusplus.domain.Period
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AgendaUiState(val period: Period = Period.UPCOMING, val rows: List<AppointmentRow> = emptyList())

class AgendaViewModel(
    private val store: InventoryStore,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val period = savedState.getStateFlow("period", Period.UPCOMING)

    val uiState = combine(store.state, period) { _, period -> AgendaUiState(period, store.agenda(period)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgendaUiState(period.value))

    fun show(value: Period) {
        savedState["period"] = value
    }
}
