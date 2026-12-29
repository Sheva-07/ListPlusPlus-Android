package de.myxes.listplusplus.di

import android.content.ContextWrapper
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import de.myxes.listplusplus.data.backup.BackupRepository
import de.myxes.listplusplus.data.inventory.InventoryStorage
import de.myxes.listplusplus.data.photos.PhotoStorage
import de.myxes.listplusplus.data.settings.SettingsRepository
import de.myxes.listplusplus.testing.MemoryPreferences
import de.myxes.listplusplus.testing.MemoryStorage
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.koin.core.Koin
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class AppModuleTest {
    @TempDir lateinit var folder: File

    @BeforeEach fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterEach fun tearDown() = Dispatchers.resetMain()

    /** Replaces only what needs a device. */
    private val replacements = module {
        single<InventoryStorage> { MemoryStorage() }
        single { SettingsRepository(MemoryPreferences()) }
        single { PhotoStorage(ContextWrapper(null)) }
        single {
            BackupRepository(
                get(), folder, folder, folder,
                openInput = { null }, openOutput = { null }, uriFor = { error("Not shared") }
            )
        }
    }

    private inline fun <reified Api : ViewModel, reified Model : Api> Koin.assertProvides() {
        val state = SavedStateHandle(mapOf("id" to "000"))
        assertInstanceOf(Model::class.java, get<Api> { parametersOf(state) })
    }

    @Test fun everyApiIsProvidedByItsViewModel() {
        val app = koinApplication { modules(appModule, replacements) }
        with(app.koin) {
            assertProvides<AppViewModelApi, AppViewModel>()
            assertProvides<HomeViewModelApi, HomeViewModel>()
            assertProvides<EditViewModelApi, EditViewModel>()
            assertProvides<ItemViewModelApi, ItemViewModel>()
            assertProvides<PhotoViewModelApi, PhotoViewModel>()
            assertProvides<CommentViewModelApi, CommentViewModel>()
            assertProvides<AgendaViewModelApi, AgendaViewModel>()
            assertProvides<SearchViewModelApi, SearchViewModel>()
            assertProvides<BackupViewModelApi, BackupViewModel>()
        }
        app.close()
    }
}
