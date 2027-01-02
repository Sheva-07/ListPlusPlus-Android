package de.myxes.listplusplus.ui.app

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import de.myxes.listplusplus.data.lists.ListRepository
import de.myxes.listplusplus.data.lists.SaveQueue
import de.myxes.listplusplus.data.settings.SettingsRepository
import de.myxes.listplusplus.domain.model.ListData
import de.myxes.listplusplus.testing.MemoryPreferences
import de.myxes.listplusplus.testing.MemoryStorage
import de.myxes.listplusplus.ui.edit.EditViewModel
import de.myxes.listplusplus.ui.home.HomeEvent
import de.myxes.listplusplus.ui.home.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    private val stored = ListData()
    private val travel = stored.createTag("Urlaub")
    private val shirt = stored.createItem("Hemd", listOf(travel))
    private val towel = stored.createItem("Handtuch")
    private val storage = MemoryStorage(stored)
    private lateinit var lists: ListRepository

    @BeforeEach fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.model(): AppViewModel {
        lists = ListRepository(SaveQueue(storage, backgroundScope, UnconfinedTestDispatcher(testScheduler)))
        return AppViewModel(lists, SettingsRepository(MemoryPreferences()))
    }

    @Test fun failedLoadingCanBeRetried() = runTest {
        storage.fail = true
        val model = model()
        assertTrue(model.loadFailed.value)
        assertFalse(model.loaded.value)
        // Nothing may be created or saved before the real lists are there.
        val edit = EditViewModel(lists)
        assertFalse(edit.submitItem(null, "Seife", emptySet(), allowNamesake = false))
        assertFalse(edit.submitTag(null, "Sport"))
        edit.removeItem(shirt.id)
        edit.removeTag(travel.id)
        val home = HomeViewModel(lists, SavedStateHandle())
        home.onEvent(HomeEvent.ToggleConnections)
        home.onEvent(HomeEvent.PinTag(travel.id))
        home.onEvent(HomeEvent.UndoMove)
        model.selectTag(travel.id)
        storage.fail = false
        assertTrue(storage.writes.isEmpty())
        model.load()
        assertFalse(model.loadFailed.value)
        assertTrue(model.loaded.value)
        assertEquals(listOf("Hemd", "Handtuch"), home.state.value!!.items.map { it.name })
    }

    @Test fun failedSavingCanBeRetried() = runTest {
        val model = model()
        storage.fail = true
        lists.renameItem(towel.id, "Badetuch")
        assertTrue(model.unsaved.value)
        storage.fail = false
        model.retrySave()
        assertFalse(model.unsaved.value)
        assertEquals(listOf("Hemd", "Badetuch"), storage.saved().items.map { it.name })
    }

    @Test fun closingTheAppForgetsTheLists() = runTest {
        val app = ViewModelStore()
        app.put("app", model())
        assertTrue(lists.isLoaded)
        app.clear()
        assertFalse(lists.isLoaded)
        assertNull(lists.state.value)
    }

    /** Android may close the old activity only after the new one has started. */
    @Test fun reopeningTheAppSurvivesTheLateEndOfThePreviousOne() = runTest {
        val previous = ViewModelStore()
        previous.put("app", model())
        val model = AppViewModel(lists, SettingsRepository(MemoryPreferences()))
        previous.clear()
        assertTrue(model.loaded.value)
        assertEquals(listOf("Hemd", "Handtuch"), lists.state.value!!.items.map { it.name })
    }
}
