package de.myxes.listplusplus

import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.domain.Appointment
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Item
import de.myxes.listplusplus.domain.TagFilter
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.LocalDate

class FlatTagsTest {
    private fun reload(root: Category) = InventoryCodec.loadTags(JSONArray(InventoryCodec.encode(root)))

    /** A new entry gets the tags of the filter. */
    private fun TagFilter.create(name: String) = Item(name, root).also { root.assign(it, active) }

    private fun TagFilter.toggle(id: String) = toggle(root.subcategory.single { it.id == id })

    @Test fun movingWithinAnIntersectionPreservesHiddenSlotsAndOtherOrdersAfterReload() {
        val root = Category.inventory()
        val a = Category("A", root)
        val b = Category("B", root)
        val items = (1..4).map { Item(it.toString(), root) }
        items.forEachIndexed { index, item ->
            root.assign(item, if (index == 1) listOf(a) else listOf(a, b))
        }
        val filter = TagFilter(root)
        filter.toggle(a)
        filter.toggle(b)
        assertFalse(filter.moveVisible(items[0], items[1]))
        assertTrue(filter.moveVisible(items.first(), items.last()))
        val saved = reload(root)
        assertEquals(listOf("3", "2", "4", "1"), saved.subcategory.first().allItems.map { it.name })
        assertEquals(listOf("1", "3", "4"), saved.subcategory.last().allItems.map { it.name })
        assertEquals(listOf("1", "2", "3", "4"), saved.allItems.map { it.name })
    }

    @Test fun importedIdsAreOrdinaryTagsAndNewItemsInheritAllFilters() {
        val root = Category.inventory()
        val office = Category("Firma", root).apply { id = "000001" }
        val trip = Category("Urlaub", root).apply { id = "000002" }
        val clothes = Category("Kleidung", root).apply { id = "000002000" }
        val filter = TagFilter(root)
        assertTrue(filter.active.isEmpty())
        filter.toggle(trip)
        filter.toggle(clothes)
        val item = filter.create("Shirt")
        assertEquals("", item.comment)
        assertEquals(listOf(item), filter.visible())
        val restored = TagFilter(reload(root))
        restored.toggle(trip.id)
        restored.toggle(clothes.id)
        assertEquals(listOf(trip.id, clothes.id), restored.active.map { it.id })
        assertEquals(item.id, restored.visible().single().id)
        assertEquals(office.id, restored.root.subcategory.first().id)
    }

    @Test fun pinnedEmptyTagStaysOnTopAsDropTargetUntilTheFilterChanges() {
        val root = Category.inventory()
        val gym = Category("Fitnessstudio", root)
        val other = Category("Packliste", root)
        val items = (1..3).map { Item("Eintrag $it", root) }
        items.forEach { root.assign(it, listOf(gym, other)) }
        val yoga = Category("Yoga", root)
        val filter = TagFilter(root)
        filter.toggle(gym)
        filter.toggle(yoga)
        assertTrue(filter.visible().isEmpty())

        filter.pin(yoga)
        assertEquals(listOf(gym), filter.active)
        assertEquals(items, filter.visible())
        assertEquals(yoga to 0, filter.suggestions(emptySet(), emptyMap()).entries.first().toPair())

        // Assigning does not move the pinned row, so the next drop lands on the same place.
        root.assign(items[0], listOf(gym, other, yoga))
        assertEquals(yoga to 1, filter.suggestions(emptySet(), emptyMap()).entries.first().toPair())

        filter.toggle(other)
        assertNull(filter.pinned)
    }

    @Test fun freshInventoryWithoutImportedAreasStillWorks() {
        val filter = TagFilter(Category.inventory())
        assertTrue(filter.active.isEmpty())
        val item = filter.create("Neu")
        assertEquals(listOf(item), filter.visible())
    }

    @Test fun suggestionsRespectFavoritesUsageAndIntersections() {
        val root = Category.inventory()
        val tags = (1..10).map { Category("Tag $it", root) }
        val filter = TagFilter(root)
        val favorites = setOf(tags.last().id)
        val uses = mapOf(tags[8].id to 12)
        val start = filter.suggestions(favorites, uses)
        assertEquals(10, start.size)
        assertEquals(listOf(tags.last(), tags[8]), start.keys.take(2))
        root.assign(Item("Handtuch", root), tags.take(2))
        root.assign(Item("Schuhe", root), listOf(tags[0], tags[2]))
        assertEquals(tags[0], filter.suggestions(favorites, uses).keys.first())
        filter.toggle(tags[0])
        assertEquals(mapOf(tags[1] to 1, tags[2] to 1), filter.suggestions(favorites, uses))
        filter.toggle(tags[1])
        assertTrue(filter.suggestions(favorites, uses).isEmpty())
    }

    @Test fun rankBySharedItemsInsteadOfOverallPopularity() {
        val root = Category.inventory()
        val holiday = Category("Urlaub", root)
        val gym = Category("Fitness", root)
        val beach = Category("Strand", root)
        val filter = TagFilter(root)
        root.assign(Item("Handtuch", root), listOf(holiday, gym, beach))
        root.assign(Item("Sonnenhut", root), listOf(holiday, beach))
        repeat(5) { root.assign(Item("Shirt $it", root), listOf(gym)) }
        filter.toggle(holiday)
        val ranked = filter.suggestions(setOf(gym.id), mapOf(gym.id to 99))
        assertEquals(listOf(beach to 2, gym to 1), ranked.toList())
        filter.toggle(gym)
        assertEquals(mapOf(beach to 1), filter.suggestions(emptySet(), emptyMap()))
    }

    @Test fun deepFoldersBecomeTagsOnce() {
        val old = Category()
        val names = listOf("Reise", "Sport", "Fitness", "Dusche")
        val leaf = names.fold(old) { parent, name -> Category(name, parent) }
        val id = Item("Handtuch", leaf).id
        val saved = reload(reload(old))
        assertEquals(names.toSet(), saved.subcategory.map { it.name }.toSet())
        assertEquals(names.size, saved.subcategory.size)
        assertEquals(id, saved.allItems.single().id)
        saved.subcategory.forEach {
            assertTrue(it.subcategory.isEmpty())
            assertSame(saved.allItems.single(), it.allItems.single())
        }
    }

    @Test fun legacyFoldersBecomeIndependentTags() {
        val old = Category()
        val sport = Category("Sport", old)
        val gym = Category("Fitness", sport)
        val beach = Category("Strand", old)
        val towel = Item("Handtuch", gym)
        beach.addItem(towel)
        val shoes = Item("Schuhe", sport)
        val note = HistoryEntry("Probe", appointment = Appointment(LocalDate.of(2030, 1, 1)))
        towel.history.add(note)
        towel.photoPathList.add("test.jpg")
        sport.isPackingEnabled = true
        sport.restorePacked(listOf(towel.id))
        sport.restoreOrder(listOf(shoes.id, towel.id))
        old.reserveIds(80)
        val flat = reload(old)
        val json = JSONArray(InventoryCodec.encode(flat)).getJSONObject(0)
        assertFalse(json.has("categories"))
        assertEquals(3, json.getJSONArray("tags").length())
        val saved = reload(flat)
        val item = saved.allItems.single { it.id == towel.id }
        assertEquals(setOf("Sport", "Fitness", "Strand"), saved.memberships(item).map { it.name }.toSet())
        assertTrue(saved.subcategory.all { it.subcategory.isEmpty() })
        val tag = saved.subcategory.single { it.name == "Sport" }
        assertEquals(listOf(shoes.id, towel.id), tag.allItems.map { it.id })
        assertEquals(listOf(item.id), tag.packedIds)
        assertEquals(listOf(note), item.history)
        assertEquals(listOf("test.jpg"), item.photoPathList)
        assertEquals("080", Item("Neu", saved).id)
    }

    @Test fun untaggedItemsSurviveAndLastTagCanBeRemoved() {
        val old = Category()
        Item("Ohne", old)
        val root = reload(old)
        val item = root.allItems.single()
        val tag = Category("A", root)
        root.assign(item, listOf(tag))
        root.assign(item, emptyList())
        val saved = reload(root)
        assertTrue(saved.memberships(saved.allItems.single()).isEmpty())
        assertEquals("Ohne", TagFilter(saved).visible().single().name)
    }

    @Test fun filterIntersectionAndCreate() {
        val root = Category.inventory()
        val a = Category("Fitness", root)
        val b = Category("Strand", root)
        val filter = TagFilter(root)
        Item("Nur A", a)
        Item("Nur B", b)
        filter.toggle(a)
        filter.toggle(b)
        assertTrue(filter.visible().isEmpty())
        val towel = filter.create("Handtuch")
        assertEquals(listOf(towel), filter.visible())
        val saved = reload(root)
        val restored = TagFilter(saved)
        filter.active.forEach { restored.toggle(it.id) }
        assertEquals(towel.id, restored.visible().single().id)
        restored.select(restored.active.first())
        assertEquals(2, restored.visible().size)
    }

    @Test fun deleteTagRetainsItemAndStableIds() {
        val root = Category.inventory()
        val tag = Category("A", root)
        val other = Category("B", root)
        Item("Bleibt", tag)
        val filter = TagFilter(root)
        filter.toggle(tag)
        filter.forget(tag)
        val saved = reload(root)
        assertEquals(other.id, saved.subcategory.single().id)
        assertEquals("Bleibt", saved.allItems.single().name)
        saved.deleteItem(saved.allItems.single())
        assertTrue(reload(saved).allItems.isEmpty())
    }

    @Test fun mergeDuplicateNames() {
        val old = Category()
        Item("A", Category("Tasche", Category("Reise", old)))
        Item("B", Category("Tasche", Category("Sport", old)))
        val root = reload(old)
        assertEquals(3, root.subcategory.size)
        assertEquals(2, root.subcategory.single { it.name == "Tasche" }.allItems.size)
        assertEquals(2, root.allItems.size)
    }

    @Test fun existingPathTagsBecomeCombinableOnce() {
        val old = Category.inventory()
        fun tag(name: String, key: String) = Category(name, old).apply { id = key }
        val office = tag("Firma", "000000")
        val vacation = tag("Urlaub", "000001")
        val a = tag("Firma · Packliste", "000000000")
        val b = tag("Urlaub · Packliste", "000001000")
        val shirt = tag("Firma · Packliste · Klamotten", "000000000000")
        val shorts = tag("Urlaub · Packliste · Klamotten", "000001000000")
        Category("Privat · Original", old)
        val x = Item("Hemd", old)
        val y = Item("Shorts", old)
        old.assign(x, listOf(office, a, shirt))
        old.assign(y, listOf(vacation, b, shorts))
        shorts.isPackingEnabled = true
        shorts.restorePacked(listOf(y.id))
        val data = JSONArray(InventoryCodec.encode(old))
        data.getJSONObject(0).put("version", 2)
        assertTrue(InventoryCodec.needsMigration(data))
        val root = reload(InventoryCodec.loadTags(data))
        assertFalse(InventoryCodec.needsMigration(JSONArray(InventoryCodec.encode(root))))
        val tags = root.subcategory.associateBy { it.name }
        assertEquals(setOf("Firma", "Urlaub", "Packliste", "Klamotten", "Privat · Original"), tags.keys)
        val clothes = tags.getValue("Klamotten")
        assertEquals(2, clothes.allItems.size)
        assertEquals(listOf(y.id), clothes.packedIds)
        val filter = TagFilter(root)
        filter.toggle(clothes)
        filter.toggle(tags.getValue("Packliste"))
        filter.toggle(tags.getValue("Firma"))
        assertEquals(x.id, filter.visible().single().id)
        filter.toggle(tags.getValue("Firma"))
        filter.toggle(tags.getValue("Urlaub"))
        assertEquals(y.id, filter.visible().single().id)
    }

    @Test fun rejectDanglingReferences() {
        val root = Category.inventory()
        Item("Test", Category("Tag", root))
        val data = JSONArray(InventoryCodec.encode(root))
        data.getJSONObject(0).getJSONArray("tags").getJSONObject(0).getJSONArray("itemids").put("404")
        assertThrows(IllegalArgumentException::class.java) { InventoryCodec.loadTags(data) }
    }
}
