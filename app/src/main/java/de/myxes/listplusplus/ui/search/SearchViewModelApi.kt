package de.myxes.listplusplus.ui.search

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow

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

/** What [SearchScreen] uses. The app binds [SearchViewModel] to it, the previews an invented one. */
abstract class SearchViewModelApi : ViewModel() {
    abstract val uiState: StateFlow<SearchUiState>

    /** The last search terms, shown until something is typed. */
    abstract val recent: StateFlow<List<String>>

    abstract fun search(value: String)

    /** The search runs while typing, so a term only counts once the user is done with it. */
    abstract fun rememberQuery()
}
