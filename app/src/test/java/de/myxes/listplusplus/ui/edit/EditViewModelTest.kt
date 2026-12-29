package de.myxes.listplusplus.ui.edit

import app.cash.turbine.test
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.inventory.SaveQueue
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.testing.MemoryStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EditViewModelTest {
    private val stored = Inventory()
    private val travel = stored.createTag("Urlaub")
    private val shirt = stored.createItem("Hemd", listOf(travel))
    private val towel = stored.createItem("Handtuch")
    private val storage = MemoryStorage(stored)

    private fun TestScope.model(): EditViewModel {
        val saves = SaveQueue(storage, backgroundScope, UnconfinedTestDispatcher(testScheduler))
        return EditViewModel(InventoryRepository(saves).apply { open(stored) })
    }

    @Test fun tagNamesAreUnique() = runTest {
        val model = model()
        assertFalse(model.submitTag(null, "URLAUB"))
        assertFalse(model.submitTag(null, " "))
        assertTrue(model.submitTag(travel.id, "urlaub"))
        assertTrue(model.submitTag(null, "Sport"))
        assertEquals(listOf("urlaub", "Sport"), storage.saved().tags.map { it.name })
    }

    @Test fun aNamesakeNeedsAConfirmation() = runTest {
        val model = model()
        model.created.test {
            assertFalse(model.submitItem(null, "hemd", emptySet(), allowNamesake = false))
            assertEquals(listOf("Urlaub"), model.namesakeTags("hemd", exceptId = null))
            assertFalse(model.submitItem(towel.id, "Hemd", emptySet(), allowNamesake = false))
            assertTrue(model.submitItem(shirt.id, "hemd", emptySet(), allowNamesake = false))
            expectNoEvents()
            assertTrue(model.submitItem(null, "Hemd", setOf(travel.id), allowNamesake = true))
            assertEquals(stored.items.last().id, awaitItem())
        }
        assertEquals(2, storage.saved().tags.single().items.size)
    }

    @Test fun removingAnEntryFromATagKeepsTheEntry() = runTest {
        model().removeTagFromItem(shirt.id, travel.id)
        assertEquals(listOf("Hemd", "Handtuch"), storage.saved().items.map { it.name })
        assertTrue(storage.saved().tags.single().items.isEmpty())
    }
}
