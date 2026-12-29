package de.myxes.listplusplus

import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.data.InventorySession
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.Item
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InventorySessionTest {
    private fun TestScope.session(store: MemoryRepository) =
        InventorySession(store, backgroundScope, StandardTestDispatcher(testScheduler))

    private fun inventory(name: String): String {
        val root = Category.inventory()
        Item(name, root)
        return InventoryCodec.encode(root)
    }

    @Test fun cancelledLoadDoesNotCancelPendingWrites() = runTest {
        val store = MemoryRepository()
        val session = session(store)
        session.save(inventory("Hemd"))
        val load = launch { session.load() }
        load.cancelAndJoin()
        runCurrent()
        assertEquals(1, store.writes.size)
    }

    @Test fun retryReportsFailureAndNeverOverwritesNewerData() = runTest {
        val store = MemoryRepository()
        val session = session(store)
        store.fail = true
        session.save(inventory("Alt"))
        session.retry()
        runCurrent()
        assertTrue(session.unsaved.value)

        store.fail = false
        val latest = inventory("Neu")
        session.save(latest)
        session.retry()
        runCurrent()
        assertEquals(listOf(latest), store.writes)
        assertFalse(session.unsaved.value)
    }

    @Test fun earlierSaveCannotConfirmAFailedRestore() = runTest {
        val store = MemoryRepository()
        val session = session(store)
        val original = inventory("Original")
        session.save(original)
        runCurrent()
        store.fail = true
        val restore = runCatching { session.restore(inventory("Sicherung")) }
        assertTrue(restore.exceptionOrNull() is IllegalStateException)
        assertFalse(session.unsaved.value)
        assertEquals(listOf(original), store.writes)
    }

    @Test fun rejectedBackupPreservesUnsavedEditsForRetry() = runTest {
        val store = MemoryRepository().apply { fail = true }
        val session = session(store)
        val edit = inventory("Bearbeitet")
        session.save(edit)
        assertTrue(runCatching { session.restore(inventory("Sicherung")) }.isFailure)
        assertTrue(session.unsaved.value)
        store.fail = false
        session.retry()
        runCurrent()
        assertEquals(listOf(edit), store.writes)
    }

    @Test fun restoreCommitsOnceAndSupersedesPendingEdits() = runTest {
        val store = MemoryRepository().apply { fail = true }
        val session = session(store)
        session.save(inventory("Fehlgeschlagene Änderung"))
        runCurrent()
        store.fail = false
        // Undispatched, so that the restore is queued before the retry.
        val restored = async(start = CoroutineStart.UNDISPATCHED) { session.restore(inventory("Sicherung")) }
        session.retry()
        assertEquals("Sicherung", restored.await().allItems.single().name)
        runCurrent()
        assertEquals(1, store.writes.size)
        assertFalse(session.unsaved.value)
    }

    @Test fun queuedUpdatesAreWrittenAndReadInOrder() = runTest {
        val store = MemoryRepository()
        val session = session(store)
        val root = Category.inventory()
        repeat(8) {
            Item("Artikel $it", root)
            session.save(InventoryCodec.encode(root))
        }
        assertEquals(8, session.load().allItems.size)
        assertEquals((1..8).toList(), store.writes.map { InventoryCodec.decode(JSONArray(it)).allItems.size })
    }
}
