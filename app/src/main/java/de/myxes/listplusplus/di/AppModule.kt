package de.myxes.listplusplus.di

import de.myxes.listplusplus.data.AppStorage
import de.myxes.listplusplus.data.BackupRepository
import de.myxes.listplusplus.data.InventoryRepository
import de.myxes.listplusplus.data.InventorySession
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.data.LegacyInventory
import de.myxes.listplusplus.data.PhotoStorage
import de.myxes.listplusplus.data.PrivateInventory
import de.myxes.listplusplus.data.SettingsRepository
import de.myxes.listplusplus.ui.agenda.AgendaViewModel
import de.myxes.listplusplus.ui.backup.BackupViewModel
import de.myxes.listplusplus.ui.comment.CommentViewModel
import de.myxes.listplusplus.ui.home.InventoryViewModel
import de.myxes.listplusplus.ui.item.ItemViewModel
import de.myxes.listplusplus.ui.item.PhotoViewModel
import de.myxes.listplusplus.ui.search.SearchViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val appModule = module {
    // Lives as long as the app, so that closing a screen never cancels a save.
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

    single<InventoryRepository> {
        PrivateInventory(AppStorage.inventory(androidContext()), LegacyInventory(androidContext()))
    }
    single { InventorySession(get(), get()) }
    single { SettingsRepository.create(androidContext(), get()) }
    single { BackupRepository(androidContext(), get()) }
    single { PhotoStorage(androidContext()) }
    // The one in-memory inventory all view models work on.
    single {
        val settings = get<SettingsRepository>()
        val scope = get<CoroutineScope>()
        InventoryStore(get()) { id -> scope.launch { settings.recordTagUse(id) } }
    }

    viewModelOf(::InventoryViewModel)
    viewModelOf(::ItemViewModel)
    viewModelOf(::PhotoViewModel)
    viewModelOf(::CommentViewModel)
    viewModelOf(::AgendaViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::BackupViewModel)
}
