package de.myxes.listplusplus.domain.logic

import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Tag
import de.myxes.listplusplus.testing.reload
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TagFilterTest {
    /** A new entry gets the tags of the filter. */
    private fun TagFilter.create(name: String) = inventory.createItem(name, active)

    private fun TagFilter.toggle(id: String) = toggle(inventory.tags.single { it.id == id })

    @Test fun movingWithinAnIntersectionPreservesHiddenSlotsAndOtherOrdersAfterReload() {
        val inventory = Inventory()
        val a = inventory.createTag("A")
        val b = inventory.createTag("B")
        val items = (1..4).map { inventory.createItem(it.toString()) }
        items.forEachIndexed { index, item ->
            inventory.assign(item, if (index == 1) listOf(a) else listOf(a, b))
        }
        val filter = TagFilter(inventory)
        filter.toggle(a)
        filter.toggle(b)
        assertFalse(filter.moveVisible(items[0], items[1]))
        assertTrue(filter.moveVisible(items.first(), items.last()))
        val saved = reload(inventory)
        assertEquals(listOf("3", "2", "4", "1"), saved.tags.first().items.map { it.name })
        assertEquals(listOf("1", "3", "4"), saved.tags.last().items.map { it.name })
        assertEquals(listOf("1", "2", "3", "4"), saved.items.map { it.name })
    }

    @Test fun importedIdsAreOrdinaryTagsAndNewItemsInheritAllFilters() {
        val inventory = Inventory()
        val office = Tag("Firma", "000001").also(inventory::add)
        val trip = Tag("Urlaub", "000002").also(inventory::add)
        val clothes = Tag("Kleidung", "000002000").also(inventory::add)
        val filter = TagFilter(inventory)
        assertTrue(filter.active.isEmpty())
        filter.toggle(trip)
        filter.toggle(clothes)
        val item = filter.create("Shirt")
        assertEquals("", item.comment)
        assertEquals(listOf(item), filter.visible())
        val restored = TagFilter(reload(inventory))
        restored.toggle(trip.id)
        restored.toggle(clothes.id)
        assertEquals(listOf(trip.id, clothes.id), restored.active.map { it.id })
        assertEquals(item.id, restored.visible().single().id)
        assertEquals(office.id, restored.inventory.tags.first().id)
    }

    @Test fun pinnedEmptyTagStaysOnTopAsDropTargetUntilTheFilterChanges() {
        val inventory = Inventory()
        val gym = inventory.createTag("Fitnessstudio")
        val other = inventory.createTag("Packliste")
        val items = (1..3).map { inventory.createItem("Eintrag $it") }
        items.forEach { inventory.assign(it, listOf(gym, other)) }
        val yoga = inventory.createTag("Yoga")
        val filter = TagFilter(inventory)
        filter.toggle(gym)
        filter.toggle(yoga)
        assertTrue(filter.visible().isEmpty())

        filter.pin(yoga)
        assertEquals(listOf(gym), filter.active)
        assertEquals(items, filter.visible())
        assertEquals(yoga to 0, filter.suggestions(emptyMap()).entries.first().toPair())

        // Assigning does not move the pinned row, so the next drop lands on the same place.
        inventory.assign(items[0], listOf(gym, other, yoga))
        assertEquals(yoga to 1, filter.suggestions(emptyMap()).entries.first().toPair())

        filter.toggle(other)
        assertNull(filter.pinned)
    }

    @Test fun freshInventoryWithoutImportedAreasStillWorks() {
        val filter = TagFilter(Inventory())
        assertTrue(filter.active.isEmpty())
        val item = filter.create("Neu")
        assertEquals(listOf(item), filter.visible())
    }

    @Test fun suggestionsRespectUsageAndIntersections() {
        val inventory = Inventory()
        val tags = (1..10).map { inventory.createTag("Tag $it") }
        val filter = TagFilter(inventory)
        val uses = mapOf(tags[8].id to 12)
        val start = filter.suggestions(uses)
        assertEquals(10, start.size)
        assertEquals(listOf(tags[8], tags[0]), start.keys.take(2))
        inventory.createItem("Handtuch", tags.take(2))
        inventory.createItem("Schuhe", listOf(tags[0], tags[2]))
        assertEquals(tags[0], filter.suggestions(uses).keys.first())
        filter.toggle(tags[0])
        assertEquals(mapOf(tags[1] to 1, tags[2] to 1), filter.suggestions(uses))
        filter.toggle(tags[1])
        assertTrue(filter.suggestions(uses).isEmpty())
    }

    @Test fun rankBySharedItemsInsteadOfOverallPopularity() {
        val inventory = Inventory()
        val holiday = inventory.createTag("Urlaub")
        val gym = inventory.createTag("Fitness")
        val beach = inventory.createTag("Strand")
        val filter = TagFilter(inventory)
        inventory.createItem("Handtuch", listOf(holiday, gym, beach))
        inventory.createItem("Sonnenhut", listOf(holiday, beach))
        repeat(5) { inventory.createItem("Shirt $it", listOf(gym)) }
        filter.toggle(holiday)
        val ranked = filter.suggestions(mapOf(gym.id to 99))
        assertEquals(listOf(beach to 2, gym to 1), ranked.toList())
        filter.toggle(gym)
        assertEquals(mapOf(beach to 1), filter.suggestions(emptyMap()))
    }

    @Test fun filterIntersectionAndCreate() {
        val inventory = Inventory()
        val a = inventory.createTag("Fitness")
        val b = inventory.createTag("Strand")
        val filter = TagFilter(inventory)
        inventory.createItem("Nur A", listOf(a))
        inventory.createItem("Nur B", listOf(b))
        filter.toggle(a)
        filter.toggle(b)
        assertTrue(filter.visible().isEmpty())
        val towel = filter.create("Handtuch")
        assertEquals(listOf(towel), filter.visible())
        val saved = reload(inventory)
        val restored = TagFilter(saved)
        filter.active.forEach { restored.toggle(it.id) }
        assertEquals(towel.id, restored.visible().single().id)
        restored.select(restored.active.first())
        assertEquals(2, restored.visible().size)
    }
}
