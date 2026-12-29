package de.myxes.listplusplus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.InventorySession
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.data.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface InventoryEvent {
    data object Load : InventoryEvent
    data object RetrySave : InventoryEvent
    data object ToggleConnections : InventoryEvent
    data class SelectTag(val id: String) : InventoryEvent
    data class ToggleTag(val id: String) : InventoryEvent
    data class PinTag(val id: String) : InventoryEvent
    data class MoveItem(val sourceId: String, val targetId: String) : InventoryEvent
    data object UndoMove : InventoryEvent
    data class AddTagToItem(val itemId: String, val tagId: String) : InventoryEvent
    data class RemoveItem(val id: String) : InventoryEvent
    data class RemoveTag(val id: String) : InventoryEvent
    data class RemoveItemTag(val itemId: String, val tagId: String) : InventoryEvent
}

/** Things that happen once and must not be repeated when the screen is recreated. */
sealed interface InventoryEffect {
    /** Scroll to a new entry and briefly light up its connections. */
    data class Reveal(val id: String) : InventoryEffect
    /** An entry was reordered, which can be undone for a moment. */
    data object Moved : InventoryEffect
}

/** Shared by all screens of the activity. */
class InventoryViewModel(
    private val session: InventorySession,
    private val settings: SettingsRepository,
    private val store: InventoryStore
) : ViewModel() {
    val state = store.state
    val unsaved = session.unsaved

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed = _loadFailed.asStateFlow()

    private val _effects = Channel<InventoryEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var loading: Job? = null

    init {
        settings.tagUsage.onEach(store::updateUsage).launchIn(viewModelScope)
        load()
    }

    private fun load() {
        if (loading?.isActive == true || store.isLoaded) return
        loading = viewModelScope.launch {
            _loadFailed.value = false
            try {
                // Read first, so that the tag column does not reorder right after it appears.
                store.updateUsage(settings.tagUsage.first())
                store.bind(session.load())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _loadFailed.value = true
            }
        }
    }

    fun onEvent(event: InventoryEvent) {
        when (event) {
            InventoryEvent.Load -> load()
            InventoryEvent.RetrySave -> session.retry()
            InventoryEvent.ToggleConnections -> store.toggleConnections()
            is InventoryEvent.SelectTag -> store.select(event.id)
            is InventoryEvent.ToggleTag -> store.toggle(event.id)
            is InventoryEvent.PinTag -> store.pin(event.id)
            is InventoryEvent.MoveItem ->
                if (store.moveItem(event.sourceId, event.targetId)) _effects.trySend(InventoryEffect.Moved)
            InventoryEvent.UndoMove -> store.undoMove()
            is InventoryEvent.AddTagToItem -> store.addTagToItem(event.itemId, event.tagId)
            is InventoryEvent.RemoveItem -> store.removeItem(event.id)
            is InventoryEvent.RemoveTag -> store.removeTag(event.id)
            is InventoryEvent.RemoveItemTag -> store.removeTagFromItem(event.itemId, event.tagId)
        }
    }

    override fun onCleared() = store.clear()

    fun itemName(id: String) = store.item(id)?.name.orEmpty()

    fun tagName(id: String) = store.tag(id)?.name.orEmpty()

    /** The day an entry was created, as "31.12.2026". Null if there is no such entry. */
    fun creationDate(id: String) = store.item(id)?.creationDate?.replace('-', '.')

    /** The tags of the other entries called [name]. */
    fun namesakeTags(name: String, exceptId: String?) = store.namesakeTags(name, exceptId).orEmpty()

    /** Creates a tag, or renames the one with this [id]. Tag names are unique: returns false for a taken one. */
    fun submitTag(id: String?, name: String): Boolean {
        if (name.isBlank() || !store.isLoaded || store.isTagNameTaken(name, id)) return false
        if (id == null) store.createTag(name) else store.renameTag(id, name)
        return true
    }

    /**
     * Creates an entry with the given tags, or renames the one with this [id]. Returns false if
     * another entry has that name already, unless the user has confirmed that with [allowNamesake].
     */
    fun submitItem(id: String?, name: String, tagIds: Set<String>, allowNamesake: Boolean): Boolean {
        if (name.isBlank() || !store.isLoaded) return false
        // Saving an entry under the name it already has is no new namesake.
        val unchanged = store.item(id)?.name.equals(name, ignoreCase = true)
        if (!allowNamesake && !unchanged && store.namesakeTags(name, id) != null) return false
        if (id == null) _effects.trySend(InventoryEffect.Reveal(store.createItem(name, tagIds).id))
        else store.renameItem(id, name)
        return true
    }
}
