package de.myxes.listplusplus.ui.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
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
import de.myxes.listplusplus.ui.theme.LocalClock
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
 * app nor its files, and with a fixed date. Definitions in [replacements] take the place of those in the
 * preview module. Every photo is the same painted landscape.
 */
@OptIn(ExperimentalCoilApi::class)
@Composable
internal fun ScreenPreview(replacements: Module = module {}, content: @Composable () -> Unit) {
    KoinApplicationPreview(application = { modules(previewModule(), replacements) }) {
        CompositionLocalProvider(
            LocalClock provides PreviewClock,
            LocalAsyncImagePreviewHandler provides AsyncImagePreviewHandler { previewPhoto().asImage() }
        ) {
            ListTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
            }
        }
    }
}
