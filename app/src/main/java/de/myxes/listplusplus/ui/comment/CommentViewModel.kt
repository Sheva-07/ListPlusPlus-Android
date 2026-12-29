package de.myxes.listplusplus.ui.comment

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.domain.Appointment
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Repeat
import de.myxes.listplusplus.domain.commentText
import de.myxes.listplusplus.domain.editedComment
import de.myxes.listplusplus.domain.insertAppointment
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.json.JSONArray

/**
 * Keeps the draft of one entry's comment. Appointments inserted through the dialog are
 * staged together with it and only stored when the editor is closed with "Speichern".
 */
class CommentViewModel(
    private val store: InventoryStore,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val itemId: String = checkNotNull(savedState["id"])
    private val item get() = store.item(itemId)

    val title = item?.name.orEmpty()
    private val initial = item?.comment.orEmpty()
    val draft = TextFieldState(savedState["draft"] ?: initial)

    private var staged: List<HistoryEntry>? =
        savedState.get<String>("staged")?.let { InventoryCodec.decodeHistory(JSONArray(it)) }
    private val history get() = staged ?: item?.history?.toList().orEmpty()

    val changed get() = draft.text.toString() != initial

    init {
        snapshotFlow { draft.text.toString() }
            .onEach { savedState["draft"] = it }
            .launchIn(viewModelScope)
    }

    fun edit() = history.editedComment(draft.text.toString())

    /** True if storing [updated] would delete an appointment that the user did not just add. */
    fun removesAppointment(updated: List<HistoryEntry>, added: Int = 0) =
        updated.count { it.appointment != null } - added < history.count { it.appointment != null }

    /** A date already written near the cursor, offered as the start value of the dialog. */
    fun suggestion(excerpt: String): Appointment? {
        if (history.any { entry ->
                entry.appointment?.inlineDate()?.let { excerpt.trim().startsWith(it) } == true
            }) return null
        return Appointment.suggestions(excerpt).firstOrNull()
    }

    fun insert(cursor: Int, excerpt: String, slot: Appointment, repeat: Repeat = Repeat.NONE) =
        history.insertAppointment(draft.text.toString(), cursor, excerpt, slot, repeat)

    /** Takes over an inserted appointment into the draft and returns the new cursor position. */
    fun stage(entries: List<HistoryEntry>): Int {
        staged = entries
        savedState["staged"] = InventoryCodec.encodeHistory(entries).toString()
        val rendered = entries.commentText()
        draft.setTextAndPlaceCursorAtEnd(rendered)
        val line = requireNotNull(entries.last().lineIndex)
        return rendered.lineSequence().take(line + 1).joinToString("\n").length
    }

    fun save(entries: List<HistoryEntry>) = store.updateHistory(itemId, entries)
}
