package de.myxes.listplusplus.ui.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.myxes.listplusplus.domain.logic.Period
import de.myxes.listplusplus.ui.agenda.AgendaViewModelApi
import de.myxes.listplusplus.ui.backup.BackupViewModelApi
import de.myxes.listplusplus.ui.comment.CommentViewModelApi
import de.myxes.listplusplus.ui.edit.EditViewModelApi
import de.myxes.listplusplus.ui.home.HomeViewModelApi
import de.myxes.listplusplus.ui.item.ItemViewModelApi
import de.myxes.listplusplus.ui.item.photos.PhotoViewModelApi
import de.myxes.listplusplus.ui.search.SearchViewModelApi
import de.myxes.listplusplus.ui.theme.ListTheme
import org.koin.compose.KoinApplicationPreview
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Binds an invented view model to every API. A new module each time, because modules keep their instances. */
private fun previewModule() = module {
    single { previewInventory() }
    viewModel<HomeViewModelApi> { PreviewHomeViewModel(get()) }
    viewModel<EditViewModelApi> { PreviewEditViewModel(get()) }
    viewModel<ItemViewModelApi> { PreviewItemViewModel(get()) }
    viewModel<PhotoViewModelApi> { PreviewPhotoViewModel(get()) }
    viewModel<CommentViewModelApi> { PreviewCommentViewModel(get()) }
    viewModel<AgendaViewModelApi> { PreviewAgendaViewModel(get(), Period.UPCOMING) }
    viewModel<SearchViewModelApi> { PreviewSearchViewModel(query = "Reise") }
    viewModel<BackupViewModelApi> { PreviewBackupViewModel() }
}

/**
 * Shows a screen the way the app does, but with a Koin of its own, so that it needs neither the running
 * app nor its files. Definitions in [replacements] take the place of those in the preview module.
 */
@Composable
internal fun ScreenPreview(replacements: Module = module {}, content: @Composable () -> Unit) {
    KoinApplicationPreview(application = { modules(previewModule(), replacements) }) {
        ListTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
        }
    }
}
