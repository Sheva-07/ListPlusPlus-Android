package de.myxes.listplusplus

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import app.cash.turbine.test
import de.myxes.listplusplus.data.InventorySession
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.data.SettingsRepository
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Item
import de.myxes.listplusplus.ui.search.SearchViewModel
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

    private fun TestScope.store(root: Category) = InventoryStore(
        InventorySession(MemoryRepository(root), backgroundScope, UnconfinedTestDispatcher(testScheduler))
    ).also { it.bind(root) }

    private fun TestScope.model(store: InventoryStore) = SearchViewModel(
        store, settings, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), SavedStateHandle()
    )

    @Test fun everyEntryIsListedOnceAndNamesStartingWithTheQueryComeFirst() = runTest {
        val root = Category.inventory()
        Item("Mineralwasser", root)
        Item("Wasser", root).history.add(HistoryEntry("Wasser ohne Kohlensäure"))
        val lab = Item("Labor", root)
        lab.history.add(HistoryEntry("Nur Wasser"))
        lab.history.add(HistoryEntry("Viel Wasser trinken"))
        val model = model(store(root))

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
        val root = Category.inventory()
        Item("Ladekabel", root)
        val store = store(root)
        val model = model(store)

        model.uiState.test {
            assertTrue(awaitItem().entries.isEmpty())
            model.search("kabel")
            assertEquals(listOf("Ladekabel"), awaitItem().entries.map { it.title })
            store.createItem("Netzkabel", emptySet())
            assertEquals(listOf("Ladekabel", "Netzkabel"), awaitItem().entries.map { it.title })
        }
    }

    @Test fun aTermIsRememberedOnceTheUserIsDoneWithIt() = runTest {
        val model = model(store(Category.inventory()))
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
        val model = model(store(Category.inventory())).also { screen.put("search", it) }
        model.search("Handtuch")
        assertEquals(emptyList<String>(), settings.recentSearches.first())
        screen.clear()
        assertEquals(listOf("Handtuch"), settings.recentSearches.first())
    }
}
