package de.myxes.listplusplus.ui.agenda

import androidx.lifecycle.ViewModel
import de.myxes.listplusplus.domain.logic.AppointmentRow
import de.myxes.listplusplus.domain.logic.Period
import kotlinx.coroutines.flow.StateFlow

data class AgendaUiState(val period: Period = Period.UPCOMING, val rows: List<AppointmentRow> = emptyList())

/** What [AgendaScreen] uses. The app binds [AgendaViewModel] to it, the previews an invented one. */
abstract class AgendaViewModelApi : ViewModel() {
    abstract val uiState: StateFlow<AgendaUiState>

    abstract fun show(value: Period)
}
