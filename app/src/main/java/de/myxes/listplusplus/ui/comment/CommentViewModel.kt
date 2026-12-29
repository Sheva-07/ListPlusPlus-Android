package de.myxes.listplusplus.ui.comment

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.logic.commentText
import de.myxes.listplusplus.domain.logic.editedComment
import de.myxes.listplusplus.domain.logic.insertAppointment
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Repeat
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.json.JSONArray

/**
 * Keeps the draft of one entry's comment. Appointments inserted through the dialog are
 * staged together with it and only stored when the editor is closed with "Speichern".
 */
class CommentViewModel(
    private val inventory: InventoryRepository,
    private val savedState: SavedStateHandle
) : CommentViewModelApi() {
    private val itemId: String = checkNotNull(savedState["id"])
    private val item get() = inventory.item(itemId)

    override val title = item?.name.orEmpty()
    private val initial = item?.comment.orEmpty()
    override val draft = TextFieldState(savedState["draft"] ?: initial)

    private var staged: List<HistoryEntry>? =
        savedState.get<String>("staged")?.let { InventoryJson.readHistory(JSONArray(it)) }
    private val history get() = staged ?: item?.history?.toList().orEmpty()

    override val changed get() = draft.text.toString() != initial

    init {
        snapshotFlow { draft.text.toString() }
            .onEach { savedState["draft"] = it }
            .launchIn(viewModelScope)
    }

    override fun edit() = history.editedComment(draft.text.toString())

    override fun removesAppointment(updated: List<HistoryEntry>, added: Int) =
        updated.count { it.appointment != null } - added < history.count { it.appointment != null }

    override fun suggestion(excerpt: String): Appointment? {
        if (history.any { entry ->
                entry.appointment?.inlineDate()?.let { excerpt.trim().startsWith(it) } == true
            }) return null
        return Appointment.suggestions(excerpt).firstOrNull()
    }

    override fun insert(cursor: Int, excerpt: String, slot: Appointment, repeat: Repeat) =
        history.insertAppointment(draft.text.toString(), cursor, excerpt, slot, repeat)

    override fun stage(entries: List<HistoryEntry>): Int {
        staged = entries
        savedState["staged"] = InventoryJson.writeHistory(entries).toString()
        val rendered = entries.commentText()
        draft.setTextAndPlaceCursorAtEnd(rendered)
        val line = requireNotNull(entries.last().lineIndex)
        return rendered.lineSequence().take(line + 1).joinToString("\n").length
    }

    override fun save(entries: List<HistoryEntry>) = inventory.updateHistory(itemId, entries)
}
