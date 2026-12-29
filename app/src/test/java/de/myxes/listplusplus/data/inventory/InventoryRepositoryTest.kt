package de.myxes.listplusplus.data.inventory

import app.cash.turbine.test
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.testing.MemoryStorage
import de.myxes.listplusplus.testing.read
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** The state the screens observe. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryRepositoryTest {
    private val inventory = Inventory()
    private val travel = inventory.createTag("Urlaub")
    private val sport = inventory.createTag("Fitness")
    private val shirt = inventory.createItem("Hemd", listOf(travel))
    private val towel = inventory.createItem("Handtuch", listOf(travel, sport))

    private val storage = MemoryStorage(inventory)
    private val writes get() = storage.writes
    private val chosen = mutableListOf<String>()

    private fun TestScope.repository() = InventoryRepository(
        SaveQueue(storage, backgroundScope, StandardTestDispatcher(testScheduler))
    ) { chosen.add(it) }.also { it.open(inventory) }

    @Test fun filteringPublishesANewState() = runTest {
        val repository = repository()
        repository.state.test {
            assertEquals(2, awaitItem()!!.items.size)
            repository.toggle(sport.id)
            val filtered = awaitItem()!!
            assertEquals(listOf("Handtuch"), filtered.items.map { it.name })
            assertEquals(listOf("Fitness"), filtered.activeTags.map { it.name })
            assertEquals(2, filtered.totalCount)
        }
        assertEquals(listOf(sport.id), chosen)
    }

    @Test fun publishedStateDoesNotChangeAfterwards() = runTest {
        val repository = repository()
        val before = repository.state.value!!
        repository.renameItem(shirt.id, "Bluse")
        repository.addTagToItem(shirt.id, sport.id)
        assertEquals("Hemd", before.items.first().name)
        assertEquals(setOf(towel.id), before.allTags.last().itemIds)
        assertEquals("Bluse", repository.state.value!!.items.first().name)
        runCurrent()
        assertEquals(2, writes.size)
    }

    @Test fun newEntryGetsTheGivenTagsAndIsSaved() = runTest {
        val repository = repository()
        repository.createItem("Seife", setOf(sport.id))
        assertEquals(listOf("Fitness"), repository.current.tagsOf(repository.current.items.last()).map { it.name })
        runCurrent()
        assertEquals(3, read(writes.single()).items.size)
    }

    private val InventoryRepository.names get() = state.value!!.items.map { it.name }

    @Test fun undoingAMoveRestoresTheOrderAsANewVersion() = runTest {
        val repository = repository()
        val soap = repository.createItem("Seife", emptySet())
        assertTrue(repository.moveItem(soap.id, shirt.id))
        assertEquals(listOf("Seife", "Hemd", "Handtuch"), repository.names)
        repository.undoMove()
        assertEquals(listOf("Hemd", "Handtuch", "Seife"), repository.names)
        // Only the last move, and only once.
        repository.undoMove()
        runCurrent()
        assertEquals(3, writes.size)
        assertEquals(listOf("Seife", "Hemd", "Handtuch"),
            read(writes[1]).items.map { it.name })
        assertEquals(listOf("Hemd", "Handtuch", "Seife"),
            read(writes[2]).items.map { it.name })
    }

    @Test fun undoingAMoveKeepsLaterChanges() = runTest {
        val repository = repository()
        repository.moveItem(towel.id, shirt.id)
        repository.createItem("Seife", emptySet())
        repository.renameItem(shirt.id, "Bluse")
        repository.undoMove()
        assertEquals(listOf("Bluse", "Handtuch", "Seife"), repository.names)
        repository.moveItem(towel.id, shirt.id)
        repository.removeItem(shirt.id)
        repository.undoMove()
        assertEquals(listOf("Handtuch", "Seife"), repository.names)
        runCurrent()
        assertEquals(listOf("Handtuch", "Seife"),
            read(writes.last()).items.map { it.name })
    }

    @Test fun undoingAMoveInsideATagLeavesTheOtherOrdersAlone() = runTest {
        val repository = repository()
        repository.toggle(travel.id)
        repository.moveItem(towel.id, shirt.id)
        assertEquals(listOf("Handtuch", "Hemd"), repository.names)
        assertEquals(listOf("Hemd", "Handtuch"), repository.current.items.map { it.name })
        repository.undoMove()
        assertEquals(listOf("Hemd", "Handtuch"), repository.names)
        // A move without effect offers nothing to undo.
        assertFalse(repository.moveItem(shirt.id, shirt.id))
        // The reordered tag is gone: nothing is left to restore or to save.
        repository.moveItem(towel.id, shirt.id)
        repository.removeTag(travel.id)
        runCurrent()
        val saves = writes.size
        repository.undoMove()
        runCurrent()
        assertEquals(saves, writes.size)
    }

    @Test fun takenNamesIgnoreCaseAndTheRenamedRowItself() = runTest {
        val repository = repository()
        assertNull(repository.namesakeTags("hemd", shirt.id))
        assertEquals(listOf("Urlaub"), repository.namesakeTags("hemd"))
        assertFalse(repository.isTagNameTaken("URLAUB", travel.id))
        assertTrue(repository.isTagNameTaken("URLAUB"))
    }

    @Test fun tagsOfAnEntryAreReplacedInOneVersion() = runTest {
        val repository = repository()
        repository.assignTags(shirt.id, setOf(sport.id), setOf("urlaub", "Strand"))
        assertEquals(listOf("Urlaub", "Fitness", "Strand"), inventory.tagsOf(shirt).map { it.name })
        repository.removeTagFromItem(shirt.id, travel.id)
        assertEquals(listOf("Fitness", "Strand"), inventory.tagsOf(shirt).map { it.name })
        // Nothing to remove, nothing to save.
        repository.removeTagFromItem(shirt.id, travel.id)
        runCurrent()
        assertEquals(2, writes.size)
    }

    @Test fun newPhotosComeFirstInTheOrderTheyWereChosen() = runTest {
        val repository = repository()
        repository.addPhotos(shirt.id, listOf("a.jpg"))
        repository.addPhotos(shirt.id, listOf("b.jpg", "c.jpg"))
        assertEquals(listOf("b.jpg", "c.jpg", "a.jpg"), shirt.photoPathList)
        repository.removePhoto(shirt.id, "c.jpg")
        repository.removePhoto(shirt.id, "unbekannt.jpg")
        runCurrent()
        assertEquals(3, writes.size)
        assertEquals(listOf("b.jpg", "a.jpg"), storage.saved().items.first().photoPathList)
    }

    @Test fun anUnchangedCommentIsNotSavedAgain() = runTest {
        val repository = repository()
        val entries = listOf(HistoryEntry("Bügeln"))
        repository.updateHistory(shirt.id, entries)
        repository.updateHistory(shirt.id, entries.toList())
        runCurrent()
        assertEquals(1, writes.size)
        assertEquals("Bügeln", storage.saved().items.first().comment)
    }

    @Test fun tagsKeepTheirLineColorWhenTheOrderChanges() = runTest {
        val repository = repository()
        val colors = repository.state.value!!.tags.associate { it.name to it.colorIndex }
        repository.removeItem(towel.id)
        repository.toggle(travel.id)
        repository.state.value!!.allTags.forEach { assertEquals(colors[it.name], it.colorIndex) }
    }
}
