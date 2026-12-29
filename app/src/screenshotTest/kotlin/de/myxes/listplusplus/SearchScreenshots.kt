package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.ui.preview.PreviewSearchViewModel
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.search.RecentSearchesPreview
import de.myxes.listplusplus.ui.search.SearchPreview
import de.myxes.listplusplus.ui.search.SearchScreen
import de.myxes.listplusplus.ui.search.SearchViewModelApi
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

@PreviewTest
@Phone
@Composable
fun Search() = SearchPreview()

@PreviewTest
@Phone
@Composable
fun SearchRecent() = RecentSearchesPreview()

@PreviewTest
@Phone
@Composable
fun SearchWithoutHits() = ScreenPreview(
    module { viewModel<SearchViewModelApi> { PreviewSearchViewModel(query = "Zelt", hits = false) } }
) {
    SearchScreen(onClose = {}, onOpenItem = {}, onOpenComment = {}, onSelectTag = {})
}
