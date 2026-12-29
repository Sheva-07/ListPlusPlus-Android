package de.myxes.listplusplus.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.inventory.SaveQueue
import de.myxes.listplusplus.data.settings.SettingsRepository
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.testing.MemoryPreferences
import de.myxes.listplusplus.testing.MemoryStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class SearchViewModelTest {
    private val settings = SettingsRepository(MemoryPreferences())

    @BeforeEach fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.repository(inventory: Inventory) = InventoryRepository(
        SaveQueue(MemoryStorage(inventory), backgroundScope, UnconfinedTestDispatcher(testScheduler))
    ).also { it.open(inventory) }

    private fun TestScope.model(repository: InventoryRepository) = SearchViewModel(
        repository, settings, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), SavedStateHandle()
    )

    @Test fun everyEntryIsListedOnceAndNamesStartingWithTheQueryComeFirst() = runTest {
        val inventory = Inventory()
        inventory.createItem("Mineralwasser")
        inventory.createItem("Wasser").history.add(HistoryEntry("Wasser ohne Kohlensäure"))
        val lab = inventory.createItem("Labor")
        lab.history.add(HistoryEntry("Nur Wasser"))
        lab.history.add(HistoryEntry("Viel Wasser trinken"))
        val model = model(repository(inventory))

        model.uiState.test {
            awaitItem()
            model.search("wasser")
            val state = awaitItem()
            assertEquals(listOf("Wasser", "Mineralwasser"), state.entries.map { it.title })
            assertEquals("Wasser ohne Kohlensäure", state.entries.first().excerpt)
            assertEquals(listOf("Labor"), state.comments.map { it.title })
        }
    }

    @Test fun resultsFollowTheQueryAndTheInventory() = runTest {
        val inventory = Inventory()
        inventory.createItem("Ladekabel")
        val repository = repository(inventory)
        val model = model(repository)

        model.uiState.test {
            assertTrue(awaitItem().entries.isEmpty())
            model.search("kabel")
            assertEquals(listOf("Ladekabel"), awaitItem().entries.map { it.title })
            repository.createItem("Netzkabel", emptySet())
            assertEquals(listOf("Ladekabel", "Netzkabel"), awaitItem().entries.map { it.title })
        }
    }

    @Test fun aTermIsRememberedOnceTheUserIsDoneWithIt() = runTest {
        val model = model(repository(Inventory()))
        model.recent.test {
            assertEquals(emptyList<String>(), awaitItem())
            for (typed in listOf("A", "Ak", "Akk", "Akku")) model.search(typed)
            expectNoEvents()
            model.rememberQuery()
            assertEquals(listOf("Akku"), awaitItem())
        }
    }

    @Test fun closingTheSearchRemembersItsTerm() = runTest {
        val screen = ViewModelStore()
        val model = model(repository(Inventory())).also { screen.put("search", it) }
        model.search("Handtuch")
        assertEquals(emptyList<String>(), settings.recentSearches.first())
        screen.clear()
        assertEquals(listOf("Handtuch"), settings.recentSearches.first())
    }
}
