package de.myxes.listplusplus.ui.home

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import de.myxes.listplusplus.data.lists.ListRepository
import de.myxes.listplusplus.data.lists.SaveQueue
import de.myxes.listplusplus.domain.model.ListData
import de.myxes.listplusplus.testing.MemoryStorage
import de.myxes.listplusplus.ui.home.board.OpenSwipes
import de.myxes.listplusplus.ui.home.board.RowRef
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val stored = ListData()
    private val travel = stored.createTag("Urlaub")
    private val shirt = stored.createItem("Hemd", listOf(travel))
    private val towel = stored.createItem("Handtuch")
    private lateinit var lists: ListRepository

    private fun TestScope.model(): HomeViewModel {
        val saves = SaveQueue(MemoryStorage(stored), backgroundScope, UnconfinedTestDispatcher(testScheduler))
        lists = ListRepository(saves).apply { open(stored) }
        return HomeViewModel(lists, SavedStateHandle())
    }

    private val HomeViewModel.names get() = state.value!!.items.map { it.name }

    @Test fun onlyARealMoveOffersUndo() = runTest {
        val model = model()
        model.moved.test {
            model.onEvent(HomeEvent.MoveItem(shirt.id, shirt.id))
            expectNoEvents()
            model.onEvent(HomeEvent.MoveItem(towel.id, shirt.id))
            assertEquals(Unit, awaitItem())
            assertEquals(listOf("Handtuch", "Hemd"), model.names)
            model.onEvent(HomeEvent.UndoMove)
            assertEquals(listOf("Hemd", "Handtuch"), model.names)
        }
    }

    @Test fun hidingTheLinesDoesNotTouchTheLists() = runTest {
        val model = model()
        val before = model.state.value
        model.onEvent(HomeEvent.ToggleConnections)
        assertFalse(model.showConnections.value)
        assertSame(before, model.state.value)
        model.onEvent(HomeEvent.ToggleConnections)
        assertTrue(model.showConnections.value)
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
        model.onEvent(HomeEvent.ToggleTag(travel.id))
        swipes.keepShown(model.state.value!!)
        assertFalse(RowRef(false, towel.id) in swipes || RowRef(true, travel.id) in swipes)
        lists.removeItem(shirt.id)
        swipes.keepShown(model.state.value!!)
        assertFalse(swipes.any)
    }
}
