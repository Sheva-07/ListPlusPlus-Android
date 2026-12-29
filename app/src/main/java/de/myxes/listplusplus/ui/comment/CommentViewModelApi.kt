package de.myxes.listplusplus.ui.comment

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Repeat

/** What [CommentScreen] uses. The app binds [CommentViewModel] to it, the previews an invented one. */
abstract class CommentViewModelApi : ViewModel() {
    abstract val title: String
    abstract val draft: TextFieldState
    abstract val changed: Boolean

    /** The notes and appointments that the draft stands for. */
    abstract fun edit(): List<HistoryEntry>

    /** True if storing [updated] would delete an appointment that the user did not just add. */
    abstract fun removesAppointment(updated: List<HistoryEntry>, added: Int = 0): Boolean

    /** A date already written near the cursor, offered as the start value of the dialog. */
    abstract fun suggestion(excerpt: String): Appointment?

    abstract fun insert(
        cursor: Int, excerpt: String, slot: Appointment, repeat: Repeat = Repeat.NONE
    ): List<HistoryEntry>

    /** Takes over an inserted appointment into the draft and returns the new cursor position. */
    abstract fun stage(entries: List<HistoryEntry>): Int

    abstract fun save(entries: List<HistoryEntry>)
}
