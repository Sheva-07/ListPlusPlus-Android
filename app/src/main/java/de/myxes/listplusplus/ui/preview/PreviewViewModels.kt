package de.myxes.listplusplus.ui.preview

import android.net.Uri
import androidx.compose.foundation.text.input.TextFieldState
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.domain.logic.Period
import de.myxes.listplusplus.domain.logic.appointments
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Repeat
import de.myxes.listplusplus.ui.agenda.AgendaUiState
import de.myxes.listplusplus.ui.agenda.AgendaViewModelApi
import de.myxes.listplusplus.ui.app.AppViewModelApi
import de.myxes.listplusplus.ui.backup.BackupEvent
import de.myxes.listplusplus.ui.backup.BackupState
import de.myxes.listplusplus.ui.backup.BackupViewModelApi
import de.myxes.listplusplus.ui.comment.CommentViewModelApi
import de.myxes.listplusplus.ui.edit.EditViewModelApi
import de.myxes.listplusplus.ui.home.HomeEvent
import de.myxes.listplusplus.ui.home.HomeViewModelApi
import de.myxes.listplusplus.ui.item.ItemEvent
import de.myxes.listplusplus.ui.item.ItemPage
import de.myxes.listplusplus.ui.item.ItemUiState
import de.myxes.listplusplus.ui.item.ItemViewModelApi
import de.myxes.listplusplus.ui.item.photos.PhotoResult
import de.myxes.listplusplus.ui.item.photos.PhotoViewModelApi
import de.myxes.listplusplus.ui.search.SearchHit
import de.myxes.listplusplus.ui.search.SearchUiState
import de.myxes.listplusplus.ui.search.SearchViewModelApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

// The view models of the previews. They show invented data and only react to what changes the
// view, so that the interactive mode can be used. Nothing is ever created, changed or deleted.

internal class PreviewHomeViewModel(private val inventory: InventoryRepository) : HomeViewModelApi() {
    override val state = inventory.state
    override val moved = emptyFlow<Unit>()

    override fun onEvent(event: HomeEvent) = when (event) {
        is HomeEvent.ToggleTag -> inventory.toggle(event.id)
        is HomeEvent.PinTag -> inventory.pin(event.id)
        HomeEvent.ToggleConnections -> inventory.toggleConnections()
        else -> Unit
    }
}

internal class PreviewEditViewModel(private val inventory: InventoryRepository) : EditViewModelApi() {
    override val state = inventory.state
    override val created = emptyFlow<String>()

    override fun itemName(id: String) = inventory.item(id)?.name.orEmpty()
    override fun tagName(id: String) = inventory.tag(id)?.name.orEmpty()
    override fun creationDate(id: String) = "31.12.2026"
    override fun namesakeTags(name: String, exceptId: String?) = emptyList<String>()
    override fun submitTag(id: String?, name: String) = true
    override fun submitItem(id: String?, name: String, tagIds: Set<String>, allowNamesake: Boolean) = true
    override fun removeItem(id: String) = Unit
    override fun removeTag(id: String) = Unit
    override fun removeTagFromItem(itemId: String, tagId: String) = Unit
}

/** Opens the entry called [selected]. [photos] are the photos of every entry, their paths do not have to exist. */
internal class PreviewItemViewModel(
    inventory: InventoryRepository,
    selected: String = PREVIEW_ENTRY,
    photos: List<String> = emptyList()
) : ItemViewModelApi() {
    override val uiState = MutableStateFlow<ItemUiState?>(null)

    init {
        val tags = inventory.state.value?.allTags.orEmpty()
        val pages = inventory.current.items.map { item ->
            ItemPage(
                id = item.id,
                name = item.name,
                comment = item.comment,
                photos = photos,
                tags = tags.filter { item.id in it.itemIds },
                next = appointments(listOf(item), Period.UPCOMING, LocalDateTime.now(PreviewClock)).firstOrNull()
            )
        }
        uiState.value = ItemUiState(pages, pages.indexOfFirst { it.name == selected }, tags)
    }

    override fun onEvent(event: ItemEvent) {
        val state = uiState.value ?: return
        if (event is ItemEvent.Select) {
            uiState.value = state.copy(selected = state.pages.indexOfFirst { it.id == event.id })
        }
    }
}

internal class PreviewPhotoViewModel(private val inventory: InventoryRepository) : PhotoViewModelApi() {
    override val results = emptyFlow<PhotoResult>()

    override fun itemName(id: String) = inventory.item(id)?.name.orEmpty()
    override fun select(itemId: String) = Unit
    override fun cameraTarget(): Uri = Uri.EMPTY
    override fun captured(success: Boolean) = Unit
    override suspend fun readable(paths: List<String>) = paths.map(::File).withIndex().toList()
    override fun import(uris: List<Uri>) = Unit
}

internal class PreviewCommentViewModel(inventory: InventoryRepository, entry: String = PREVIEW_ENTRY) : CommentViewModelApi() {
    private val item = inventory.current.items.first { it.name == entry }

    override val title = item.name
    override val draft = TextFieldState(item.comment)
    override val changed get() = draft.text.toString() != item.comment

    override fun edit(): List<HistoryEntry> = item.history
    override fun removesAppointment(updated: List<HistoryEntry>, added: Int) = false
    override fun suggestion(excerpt: String): Appointment? = null
    override fun insert(cursor: Int, excerpt: String, slot: Appointment, repeat: Repeat) = edit()
    override fun stage(entries: List<HistoryEntry>) = draft.text.length
    override fun save(entries: List<HistoryEntry>) = Unit
}

internal class PreviewAgendaViewModel(private val inventory: InventoryRepository, period: Period) : AgendaViewModelApi() {
    override val uiState = MutableStateFlow(AgendaUiState(period, inventory.agenda(period)))

    override fun show(value: Period) {
        uiState.value = AgendaUiState(value, inventory.agenda(value))
    }
}

/** Always shows the same hits, or none without [hits], whatever is typed. */
internal class PreviewSearchViewModel(query: String, hits: Boolean = true) : SearchViewModelApi() {
    override val uiState = MutableStateFlow(
        if (!hits) SearchUiState(query) else SearchUiState(
            query = query,
            entries = listOf(
                SearchHit("1", "Reisepass", "Firmenreise · Urlaub", excerpt = "Vor der Reise das Ablaufdatum prüfen"),
                SearchHit("2", "Reiseadapter", "Urlaub")
            ),
            tags = listOf(SearchHit("3", "Firmenreise", detail = null, count = 3)),
            comments = listOf(SearchHit("4", "Zugfahrt", "Fahrkarte über das Reiseportal buchen"))
        )
    )
    override val recent = MutableStateFlow(listOf("Reise", "Ladekabel", "Zahnarzt"))

    override fun search(value: String) {
        uiState.value = uiState.value.copy(query = value)
    }

    override fun rememberQuery() = Unit
}

internal class PreviewBackupViewModel(state: BackupState = BackupState.Idle) : BackupViewModelApi() {
    override val state = MutableStateFlow(state)
    override val lastBackup = MutableStateFlow<LocalDate?>(LocalDate.now(PreviewClock))

    override fun shareableUri(file: File): Uri = Uri.EMPTY
    override fun onEvent(event: BackupEvent) = Unit
}

internal class PreviewAppViewModel(loadFailed: Boolean = false, unsaved: Boolean = false) : AppViewModelApi() {
    override val loaded = MutableStateFlow(!loadFailed)
    override val loadFailed = MutableStateFlow(loadFailed)
    override val unsaved = MutableStateFlow(unsaved)

    override fun load() = Unit
    override fun retrySave() = Unit
    override fun selectTag(id: String) = Unit
}
