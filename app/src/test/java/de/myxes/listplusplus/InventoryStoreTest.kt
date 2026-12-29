package de.myxes.listplusplus

import app.cash.turbine.test
import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.data.InventorySession
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Item
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** The state the screens observe. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryStoreTest {
    private val root = Category.inventory()
    private val travel = Category("Urlaub", root)
    private val sport = Category("Fitness", root)
    private val shirt = Item("Hemd", root)
    private val towel = Item("Handtuch", root)

    private val repository = MemoryRepository(root)
    private val writes get() = repository.writes
    private val chosen = mutableListOf<String>()

    private fun TestScope.store() = InventoryStore(
        InventorySession(repository, backgroundScope, StandardTestDispatcher(testScheduler))
    ) { chosen.add(it) }.also {
        root.assign(shirt, listOf(travel))
        root.assign(towel, listOf(travel, sport))
        it.bind(root)
    }

    @Test fun filteringPublishesANewState() = runTest {
        val store = store()
        store.state.test {
            assertEquals(2, awaitItem()!!.items.size)
            store.toggle(sport.id)
            val filtered = awaitItem()!!
            assertEquals(listOf("Handtuch"), filtered.items.map { it.name })
            assertEquals(listOf("Fitness"), filtered.activeTags.map { it.name })
            assertEquals(2, filtered.totalCount)
        }
        assertEquals(listOf(sport.id), chosen)
    }

    @Test fun publishedStateDoesNotChangeAfterwards() = runTest {
        val store = store()
        val before = store.state.value!!
        store.renameItem(shirt.id, "Bluse")
        store.addTagToItem(shirt.id, sport.id)
        assertEquals("Hemd", before.items.first().name)
        assertEquals(setOf(towel.id), before.allTags.last().itemIds)
        assertEquals("Bluse", store.state.value!!.items.first().name)
        runCurrent()
        assertEquals(2, writes.size)
    }

    @Test fun newEntryGetsTheGivenTagsAndIsSaved() = runTest {
        val store = store()
        store.createItem("Seife", setOf(sport.id))
        assertEquals(listOf("Fitness"), store.root.memberships(store.root.allItems.last()).map { it.name })
        runCurrent()
        assertEquals(3, InventoryCodec.decode(JSONArray(writes.single())).allItems.size)
    }

    private val InventoryStore.names get() = state.value!!.items.map { it.name }

    @Test fun undoingAMoveRestoresTheOrderAsANewVersion() = runTest {
        val store = store()
        val soap = store.createItem("Seife", emptySet())
        assertTrue(store.moveItem(soap.id, shirt.id))
        assertEquals(listOf("Seife", "Hemd", "Handtuch"), store.names)
        store.undoMove()
        assertEquals(listOf("Hemd", "Handtuch", "Seife"), store.names)
        // Only the last move, and only once.
        store.undoMove()
        runCurrent()
        assertEquals(3, writes.size)
        assertEquals(listOf("Seife", "Hemd", "Handtuch"),
            InventoryCodec.decode(JSONArray(writes[1])).allItems.map { it.name })
        assertEquals(listOf("Hemd", "Handtuch", "Seife"),
            InventoryCodec.decode(JSONArray(writes[2])).allItems.map { it.name })
    }

    @Test fun undoingAMoveKeepsLaterChanges() = runTest {
        val store = store()
        store.moveItem(towel.id, shirt.id)
        store.createItem("Seife", emptySet())
        store.renameItem(shirt.id, "Bluse")
        store.undoMove()
        assertEquals(listOf("Bluse", "Handtuch", "Seife"), store.names)
        store.moveItem(towel.id, shirt.id)
        store.removeItem(shirt.id)
        store.undoMove()
        assertEquals(listOf("Handtuch", "Seife"), store.names)
        runCurrent()
        assertEquals(listOf("Handtuch", "Seife"),
            InventoryCodec.decode(JSONArray(writes.last())).allItems.map { it.name })
    }

    @Test fun undoingAMoveInsideATagLeavesTheOtherOrdersAlone() = runTest {
        val store = store()
        store.toggle(travel.id)
        store.moveItem(towel.id, shirt.id)
        assertEquals(listOf("Handtuch", "Hemd"), store.names)
        assertEquals(listOf("Hemd", "Handtuch"), store.root.allItems.map { it.name })
        store.undoMove()
        assertEquals(listOf("Hemd", "Handtuch"), store.names)
        // A move without effect offers nothing to undo.
        assertFalse(store.moveItem(shirt.id, shirt.id))
        // The reordered tag is gone: nothing is left to restore or to save.
        store.moveItem(towel.id, shirt.id)
        store.removeTag(travel.id)
        runCurrent()
        val saves = writes.size
        store.undoMove()
        runCurrent()
        assertEquals(saves, writes.size)
    }

    @Test fun takenNamesIgnoreCaseAndTheRenamedRowItself() = runTest {
        val store = store()
        assertNull(store.namesakeTags("hemd", shirt.id))
        assertEquals(listOf("Urlaub"), store.namesakeTags("hemd"))
        assertFalse(store.isTagNameTaken("URLAUB", travel.id))
        assertTrue(store.isTagNameTaken("URLAUB"))
    }

    @Test fun tagsOfAnEntryAreReplacedInOneVersion() = runTest {
        val store = store()
        store.assignTags(shirt.id, setOf(sport.id), setOf("urlaub", "Strand"))
        assertEquals(listOf("Urlaub", "Fitness", "Strand"), root.memberships(shirt).map { it.name })
        store.removeTagFromItem(shirt.id, travel.id)
        assertEquals(listOf("Fitness", "Strand"), root.memberships(shirt).map { it.name })
        // Nothing to remove, nothing to save.
        store.removeTagFromItem(shirt.id, travel.id)
        runCurrent()
        assertEquals(2, writes.size)
    }

    @Test fun newPhotosComeFirstInTheOrderTheyWereChosen() = runTest {
        val store = store()
        store.addPhotos(shirt.id, listOf("a.jpg"))
        store.addPhotos(shirt.id, listOf("b.jpg", "c.jpg"))
        assertEquals(listOf("b.jpg", "c.jpg", "a.jpg"), shirt.photoPathList)
        store.removePhoto(shirt.id, "c.jpg")
        store.removePhoto(shirt.id, "unbekannt.jpg")
        runCurrent()
        assertEquals(3, writes.size)
        assertEquals(listOf("b.jpg", "a.jpg"), repository.saved().allItems.first().photoPathList)
    }

    @Test fun anUnchangedCommentIsNotSavedAgain() = runTest {
        val store = store()
        val entries = listOf(HistoryEntry("Bügeln"))
        store.updateHistory(shirt.id, entries)
        store.updateHistory(shirt.id, entries.toList())
        runCurrent()
        assertEquals(1, writes.size)
        assertEquals("Bügeln", repository.saved().allItems.first().comment)
    }

    @Test fun tagsKeepTheirLineColorWhenTheOrderChanges() = runTest {
        val store = store()
        val colors = store.state.value!!.tags.associate { it.name to it.colorIndex }
        store.removeItem(towel.id)
        store.toggle(travel.id)
        store.state.value!!.allTags.forEach { assertEquals(colors[it.name], it.colorIndex) }
    }
}
