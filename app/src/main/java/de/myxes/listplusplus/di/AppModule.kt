package de.myxes.listplusplus.di

import de.myxes.listplusplus.data.AppFolders
import de.myxes.listplusplus.data.backup.BackupRepository
import de.myxes.listplusplus.data.inventory.InventoryFiles
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.inventory.InventoryStorage
import de.myxes.listplusplus.data.inventory.SaveQueue
import de.myxes.listplusplus.data.legacy.LegacyFolder
import de.myxes.listplusplus.data.legacy.LegacyImport
import de.myxes.listplusplus.data.legacy.legacySettings
import de.myxes.listplusplus.data.photos.PhotoStorage
import de.myxes.listplusplus.data.settings.SettingsRepository
import de.myxes.listplusplus.ui.agenda.AgendaViewModel
import de.myxes.listplusplus.ui.agenda.AgendaViewModelApi
import de.myxes.listplusplus.ui.app.AppViewModel
import de.myxes.listplusplus.ui.app.AppViewModelApi
import de.myxes.listplusplus.ui.backup.BackupViewModel
import de.myxes.listplusplus.ui.backup.BackupViewModelApi
import de.myxes.listplusplus.ui.comment.CommentViewModel
import de.myxes.listplusplus.ui.comment.CommentViewModelApi
import de.myxes.listplusplus.ui.edit.EditViewModel
import de.myxes.listplusplus.ui.edit.EditViewModelApi
import de.myxes.listplusplus.ui.home.HomeViewModel
import de.myxes.listplusplus.ui.home.HomeViewModelApi
import de.myxes.listplusplus.ui.item.ItemViewModel
import de.myxes.listplusplus.ui.item.ItemViewModelApi
import de.myxes.listplusplus.ui.item.photos.PhotoViewModel
import de.myxes.listplusplus.ui.item.photos.PhotoViewModelApi
import de.myxes.listplusplus.ui.search.SearchViewModel
import de.myxes.listplusplus.ui.search.SearchViewModelApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val appModule = module {
    // Lives as long as the app, so that closing a screen never cancels a save.
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    single<InventoryStorage> {
        val import = LegacyImport(LegacyFolder(androidContext()), AppFolders.photos(androidContext()))
        InventoryFiles(AppFolders.inventory(androidContext()), firstDocument = import::document)
    }
    single { SaveQueue(get(), get()) }
    single {
        val settings = get<SettingsRepository>()
        val scope = get<CoroutineScope>()
        InventoryRepository(get()) { id -> scope.launch { settings.recordTagUse(id) } }
    }
    single { SettingsRepository.create(androidContext(), get(), migrations = legacySettings(androidContext())) }
    single { BackupRepository(androidContext(), get()) }
    single { PhotoStorage(androidContext()) }

    // The screens ask for the API, so that the previews can bind invented view models to it.
    viewModelOf(::AppViewModel) bind AppViewModelApi::class
    viewModelOf(::HomeViewModel) bind HomeViewModelApi::class
    viewModelOf(::EditViewModel) bind EditViewModelApi::class
    viewModelOf(::ItemViewModel) bind ItemViewModelApi::class
    viewModelOf(::PhotoViewModel) bind PhotoViewModelApi::class
    viewModelOf(::CommentViewModel) bind CommentViewModelApi::class
    viewModelOf(::AgendaViewModel) bind AgendaViewModelApi::class
    viewModelOf(::SearchViewModel) bind SearchViewModelApi::class
    viewModelOf(::BackupViewModel) bind BackupViewModelApi::class
}
