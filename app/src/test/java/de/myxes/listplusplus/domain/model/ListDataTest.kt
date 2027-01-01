package de.myxes.listplusplus.domain.model

import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.testing.reload
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class ListDataTest {
    @Test fun untaggedItemsSurviveAndLastTagCanBeRemoved() {
        val lists = ListData()
        val item = lists.createItem("Ohne")
        val tag = lists.createTag("A")
        lists.assign(item, listOf(tag))
        lists.assign(item, emptyList())
        val saved = reload(lists)
        assertTrue(saved.tagsOf(saved.items.single()).isEmpty())
        assertEquals("Ohne", saved.items.single().name)
    }

    @Test fun deletingATagKeepsItsItemsAndTheOtherTags() {
        val lists = ListData()
        val tag = lists.createTag("A")
        val other = lists.createTag("B")
        lists.createItem("Bleibt", listOf(tag))
        lists.remove(tag)
        val saved = reload(lists)
        assertEquals(other.id, saved.tags.single().id)
        assertEquals("Bleibt", saved.items.single().name)
        saved.remove(saved.items.single())
        assertTrue(reload(saved).items.isEmpty())
    }

    @Test fun idsOfDeletedItemsAreNotReused() {
        val lists = ListData()
        lists.createItem("A")
        val removed = lists.createItem("B")
        lists.remove(removed)
        assertNotEquals(removed.id, reload(lists).createItem("C").id)
    }

    @Test fun sharedEditsAndIndependentOrderSurviveReload() {
        val lists = ListData()
        val beach = lists.createTag("Strand")
        val sport = lists.createTag("Sport")
        val towel = lists.createItem("Handtuch", listOf(beach, sport))
        val bottle = lists.createItem("Flasche", listOf(beach, sport))
        sport.restoreOrder(listOf(bottle.id, towel.id))
        val saved = reload(lists)
        val (first, second) = saved.tags.map { it.items }
        assertEquals(2, saved.items.size)
        assertSame(first[0], second[1])
        second[1].comment = "Test"
        assertEquals("Test", first[0].comment)
        assertEquals("000", saved.items.first().id)
        assertEquals("001", second.first().id)
    }

    @Test fun onlyKnownItemsAndTagsCanBeAssigned() {
        val lists = ListData()
        val tag = lists.createTag("Sport")
        val item = lists.createItem("Ball", listOf(tag))
        assertThrows(IllegalArgumentException::class.java) { lists.assign(item, listOf(Tag("Fremd"))) }
        assertThrows(IllegalArgumentException::class.java) { lists.assign(Item("7", "Fremd"), listOf(tag)) }
        assertSame(item, tag.items.single())
    }

    @Test fun sameNameDifferentTagsSurviveRepeatedSave() {
        val lists = ListData()
        val sport = lists.createTag("Sport")
        val beach = lists.createTag("Strand")
        val first = lists.createItem("Handtuch", listOf(sport, beach))
        val second = lists.createItem("Handtuch", listOf(beach))
        val saved = reload(reload(lists))
        assertEquals(setOf(first.id, second.id), saved.items.map { it.id }.toSet())
        assertEquals(2, saved.tagsOf(saved.items.single { it.id == first.id }).size)
    }

    @ParameterizedTest
    @ValueSource(ints = [1, 2, 3, 7, 8, 25, 101])
    fun sharedItemsRetainIdentityOrderAndPacking(count: Int) {
        val lists = ListData()
        val sport = lists.createTag("Sport")
        val beach = lists.createTag("Strand")
        val items = List(count) { lists.createItem("Handtuch $it", listOf(sport, beach)) }
        val packed = items.filterIndexed { i, _ -> i % 2 == 0 }.map { it.id }
        sport.packing = Packing(enabled = true, packed)
        val saved = reload(lists)
        val (a, b) = saved.tags
        assertEquals(count, saved.items.size)
        assertEquals(items.map { it.id }, a.items.map { it.id })
        a.items.zip(b.items).forEach { (one, other) -> assertSame(one, other) }
        assertEquals(Packing(enabled = true, packed), a.packing)
        assertNull(b.packing)
    }

    @Test fun packingOfADisabledModeIsKeptAndRemovedItemsArePruned() {
        val lists = ListData()
        val tag = lists.createTag("Fach")
        val item = lists.createItem("A", listOf(tag))
        lists.packing = Packing(enabled = false, listOf(item.id))
        tag.packing = Packing(enabled = true, listOf(item.id))
        lists.assign(item, emptyList())
        val saved = reload(lists)
        assertEquals(Packing(enabled = false, listOf(item.id)), saved.packing)
        assertEquals(Packing(enabled = true, emptyList()), saved.tags.single().packing)
    }
}
