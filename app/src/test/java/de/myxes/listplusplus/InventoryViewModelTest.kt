package de.myxes.listplusplus

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.cash.turbine.test
import de.myxes.listplusplus.data.InventorySession
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.data.SettingsRepository
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.Item
import de.myxes.listplusplus.ui.home.InventoryEffect
import de.myxes.listplusplus.ui.home.InventoryEvent
import de.myxes.listplusplus.ui.home.InventoryViewModel
import de.myxes.listplusplus.ui.home.OpenSwipes
import de.myxes.listplusplus.ui.home.RowRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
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
class InventoryViewModelTest {
    private val root = Category.inventory()
    private val travel = Category("Urlaub", root)
    private val shirt = Item("Hemd", travel)
    private val towel = Item("Handtuch", root)
    private val repository = MemoryRepository(root)
    private lateinit var store: InventoryStore

    @BeforeEach fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.model(): InventoryViewModel {
        val settings = SettingsRepository(object : DataStore<Preferences> {
            override val data = flowOf(emptyPreferences())
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = emptyPreferences()
        })
        val session = InventorySession(repository, backgroundScope, UnconfinedTestDispatcher(testScheduler))
        store = InventoryStore(session)
        return InventoryViewModel(session, settings, store)
    }

    private val InventoryViewModel.names get() = state.value!!.items.map { it.name }

    @Test fun failedLoadingCanBeRetried() = runTest {
        repository.fail = true
        val model = model()
        assertTrue(model.loadFailed.value)
        assertNull(model.state.value)
        // Nothing may be created or saved before the real inventory is there.
        assertFalse(model.submitItem(null, "Seife", emptySet(), allowNamesake = false))
        assertFalse(model.submitTag(null, "Sport"))
        model.onEvent(InventoryEvent.ToggleConnections)
        model.onEvent(InventoryEvent.RemoveItem(shirt.id))
        model.onEvent(InventoryEvent.RemoveTag(travel.id))
        model.onEvent(InventoryEvent.SelectTag(travel.id))
        model.onEvent(InventoryEvent.PinTag(travel.id))
        model.onEvent(InventoryEvent.UndoMove)
        repository.fail = false
        assertTrue(repository.writes.isEmpty())
        model.onEvent(InventoryEvent.Load)
        assertFalse(model.loadFailed.value)
        assertEquals(listOf("Hemd", "Handtuch"), model.names)
    }

    @Test fun tagNamesAreUnique() = runTest {
        val model = model()
        assertFalse(model.submitTag(null, "URLAUB"))
        assertFalse(model.submitTag(null, " "))
        assertTrue(model.submitTag(travel.id, "urlaub"))
        assertTrue(model.submitTag(null, "Sport"))
        assertEquals(listOf("urlaub", "Sport"), repository.saved().subcategory.map { it.name })
    }

    @Test fun aNamesakeNeedsAConfirmation() = runTest {
        val model = model()
        model.effects.test {
            assertFalse(model.submitItem(null, "hemd", emptySet(), allowNamesake = false))
            assertEquals(listOf("Urlaub"), model.namesakeTags("hemd", exceptId = null))
            assertFalse(model.submitItem(towel.id, "Hemd", emptySet(), allowNamesake = false))
            assertTrue(model.submitItem(shirt.id, "hemd", emptySet(), allowNamesake = false))
            expectNoEvents()
            assertTrue(model.submitItem(null, "Hemd", setOf(travel.id), allowNamesake = true))
            assertEquals(InventoryEffect.Reveal(root.allItems.last().id), awaitItem())
        }
        assertEquals(2, repository.saved().subcategory.single().allItems.size)
    }

    @Test fun onlyARealMoveOffersUndo() = runTest {
        val model = model()
        model.effects.test {
            model.onEvent(InventoryEvent.MoveItem(shirt.id, shirt.id))
            expectNoEvents()
            model.onEvent(InventoryEvent.MoveItem(towel.id, shirt.id))
            assertEquals(InventoryEffect.Moved, awaitItem())
            assertEquals(listOf("Handtuch", "Hemd"), model.names)
            model.onEvent(InventoryEvent.UndoMove)
            assertEquals(listOf("Hemd", "Handtuch"), model.names)
        }
    }

    @Test fun removingAnEntryFromATagKeepsTheEntry() = runTest {
        val model = model()
        model.onEvent(InventoryEvent.RemoveItemTag(shirt.id, travel.id))
        assertEquals(listOf("Hemd", "Handtuch"), model.names)
        assertTrue(repository.saved().subcategory.single().allItems.isEmpty())
    }

    @Test fun hiddenRowsAreNoLongerSwipedOpen() = runTest {
        val model = model()
        val swipes = OpenSwipes()
        swipes[RowRef(false, shirt.id)] = true
        swipes[RowRef(false, towel.id)] = true
        swipes[RowRef(true, travel.id)] = true
        swipes.keepShown(model.state.value!!)
        assertTrue(RowRef(false, towel.id) in swipes && RowRef(true, travel.id) in swipes)
        // The active filter leaves the tag column and hides the towel.
        model.onEvent(InventoryEvent.ToggleTag(travel.id))
        swipes.keepShown(model.state.value!!)
        assertFalse(RowRef(false, towel.id) in swipes || RowRef(true, travel.id) in swipes)
        model.onEvent(InventoryEvent.RemoveItem(shirt.id))
        swipes.keepShown(model.state.value!!)
        assertFalse(swipes.any)
    }
}
