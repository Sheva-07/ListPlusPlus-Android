package de.myxes.listplusplus.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.data.SettingsRepository
import de.myxes.listplusplus.domain.InventorySearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchHit(
    val id: String,
    val title: String,
    val detail: String?,
    /** The matching part of the comment of an entry that was found by its name. */
    val excerpt: String? = null,
    /** The number of entries of a tag. */
    val count: Int? = null
)

data class SearchUiState(
    val query: String = "",
    val entries: List<SearchHit> = emptyList(),
    val tags: List<SearchHit> = emptyList(),
    val comments: List<SearchHit> = emptyList()
)

/** [appScope] outlives the screen, so that its last search term is still stored after it was closed. */
class SearchViewModel(
    private val store: InventoryStore,
    private val settings: SettingsRepository,
    private val appScope: CoroutineScope,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val query = savedState.getStateFlow("query", "")

    /** The last search terms, shown until something is typed. */
    val recent = settings.recentSearches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // The index is rebuilt only when the inventory changes, not on every key press.
    private val index = store.state.map { state -> state?.let { InventorySearch(store.root) } }

    val uiState = combine(index, query) { index, query ->
        val results = index?.find(query) ?: return@combine SearchUiState(query)
        // Every entry is listed once, with its newest matching note.
        val notes = results.comments.distinctBy { it.item }.associateBy { it.item }
        val named = results.items.toHashSet()
        // Only the first few are shown, so names that start like the query come first.
        val first = query.trim().substringBefore(' ')
        fun List<SearchHit>.ranked() = sortedByDescending { it.title.startsWith(first, ignoreCase = true) }
        SearchUiState(
            query = query,
            entries = results.items.map { item ->
                val origin = store.root.memberships(item).joinToString(" · ") { it.name }
                SearchHit(item.id, item.name, origin.ifEmpty { null }, notes[item]?.excerpt)
            }.ranked(),
            tags = results.tags.map { tag ->
                val count = tag.currentItems.size
                SearchHit(tag.id, tag.name, detail = null, count = count)
            }.ranked(),
            comments = notes.values.filter { it.item !in named }
                .map { SearchHit(it.item.id, it.item.name, it.excerpt) }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState(query.value))

    fun search(value: String) {
        savedState["query"] = value
    }

    /** The search runs while typing, so a term only counts once the user is done with it. */
    fun rememberQuery() {
        val term = query.value
        appScope.launch { settings.recordSearch(term) }
    }

    // Opening a hit and every way back close the search for good. Rotating the screen does not.
    override fun onCleared() = rememberQuery()
}
