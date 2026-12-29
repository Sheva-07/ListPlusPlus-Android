package de.myxes.listplusplus

import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.Item
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** The app has no packing mode any more, but the values stored by earlier versions must stay. */
class PackingTest {
    @Test fun valuesAreKeptForEachTagOnItsOwn() {
        val root = Category()
        val a = Category("Sport", root)
        val b = Category("Strand", root)
        val towel = Item("Handtuch", a)
        b.addItem(towel)
        a.isPackingEnabled = true
        a.restorePacked(listOf(towel.id))
        val (first, second) = reload(root).subcategory
        assertTrue(first.isPackingEnabled)
        assertEquals(listOf(towel.id), first.packedIds)
        assertFalse(second.isPackingEnabled)
        assertTrue(second.packedIds.isEmpty())
    }

    @Test fun valuesOfADisabledModeAreKept() {
        val root = Category()
        val item = Item("A", root)
        root.restorePacked(listOf(item.id))
        val copy = reload(root)
        assertFalse(copy.isPackingEnabled)
        assertEquals(listOf(item.id), copy.packedIds)
    }

    @Test fun removedItemsArePruned() {
        val root = Category()
        val child = Category("Fach", root)
        val item = Item("A", child)
        child.isPackingEnabled = true
        child.restorePacked(listOf(item.id))
        root.assign(item, listOf(root))
        val copy = reload(root).subcategory.single()
        assertTrue(copy.isPackingEnabled)
        assertTrue(copy.packedIds.isEmpty())
    }
}
