package de.myxes.listplusplus.domain.model

import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.testing.reload
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class InventoryTest {
    @Test fun untaggedItemsSurviveAndLastTagCanBeRemoved() {
        val inventory = Inventory()
        val item = inventory.createItem("Ohne")
        val tag = inventory.createTag("A")
        inventory.assign(item, listOf(tag))
        inventory.assign(item, emptyList())
        val saved = reload(inventory)
        assertTrue(saved.tagsOf(saved.items.single()).isEmpty())
        assertEquals("Ohne", saved.items.single().name)
    }

    @Test fun deletingATagKeepsItsItemsAndTheOtherTags() {
        val inventory = Inventory()
        val tag = inventory.createTag("A")
        val other = inventory.createTag("B")
        inventory.createItem("Bleibt", listOf(tag))
        inventory.remove(tag)
        val saved = reload(inventory)
        assertEquals(other.id, saved.tags.single().id)
        assertEquals("Bleibt", saved.items.single().name)
        saved.remove(saved.items.single())
        assertTrue(reload(saved).items.isEmpty())
    }

    @Test fun idsOfDeletedItemsAreNotReused() {
        val inventory = Inventory()
        inventory.createItem("A")
        val removed = inventory.createItem("B")
        inventory.remove(removed)
        assertNotEquals(removed.id, reload(inventory).createItem("C").id)
    }

    @Test fun sharedEditsAndIndependentOrderSurviveReload() {
        val inventory = Inventory()
        val beach = inventory.createTag("Strand")
        val sport = inventory.createTag("Sport")
        val towel = inventory.createItem("Handtuch", listOf(beach, sport))
        val bottle = inventory.createItem("Flasche", listOf(beach, sport))
        sport.restoreOrder(listOf(bottle.id, towel.id))
        val saved = reload(inventory)
        val (first, second) = saved.tags.map { it.items }
        assertEquals(2, saved.items.size)
        assertSame(first[0], second[1])
        second[1].comment = "Test"
        assertEquals("Test", first[0].comment)
        assertEquals("000", saved.items.first().id)
        assertEquals("001", second.first().id)
    }

    @Test fun onlyKnownItemsAndTagsCanBeAssigned() {
        val inventory = Inventory()
        val tag = inventory.createTag("Sport")
        val item = inventory.createItem("Ball", listOf(tag))
        assertThrows(IllegalArgumentException::class.java) { inventory.assign(item, listOf(Tag("Fremd"))) }
        assertThrows(IllegalArgumentException::class.java) { inventory.assign(Item("7", "Fremd"), listOf(tag)) }
        assertSame(item, tag.items.single())
    }

    @Test fun sameNameDifferentTagsSurviveRepeatedSave() {
        val inventory = Inventory()
        val sport = inventory.createTag("Sport")
        val beach = inventory.createTag("Strand")
        val first = inventory.createItem("Handtuch", listOf(sport, beach))
        val second = inventory.createItem("Handtuch", listOf(beach))
        val saved = reload(reload(inventory))
        assertEquals(setOf(first.id, second.id), saved.items.map { it.id }.toSet())
        assertEquals(2, saved.tagsOf(saved.items.single { it.id == first.id }).size)
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 7, 8, 25, 101])
    fun sharedItemsRetainIdentityOrderAndPacking(count: Int) {
        val inventory = Inventory()
        val sport = inventory.createTag("Sport")
        val beach = inventory.createTag("Strand")
        val items = List(count) { inventory.createItem("Handtuch $it", listOf(sport, beach)) }
        val packed = items.filterIndexed { i, _ -> i % 2 == 0 }.map { it.id }
        sport.packing = Packing(enabled = true, packed)
        val saved = reload(inventory)
        val (a, b) = saved.tags
        assertEquals(count, saved.items.size)
        assertEquals(items.map { it.id }, a.items.map { it.id })
        a.items.zip(b.items).forEach { (one, other) -> assertSame(one, other) }
        assertEquals(Packing(enabled = true, packed), a.packing)
        assertNull(b.packing)
    }

    @Test fun packingOfADisabledModeIsKeptAndRemovedItemsArePruned() {
        val inventory = Inventory()
        val tag = inventory.createTag("Fach")
        val item = inventory.createItem("A", listOf(tag))
        inventory.packing = Packing(enabled = false, listOf(item.id))
        tag.packing = Packing(enabled = true, listOf(item.id))
        inventory.assign(item, emptyList())
        val saved = reload(inventory)
        assertEquals(Packing(enabled = false, listOf(item.id)), saved.packing)
        assertEquals(Packing(enabled = true, emptyList()), saved.tags.single().packing)
    }
}
