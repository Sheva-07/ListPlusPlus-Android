package de.myxes.listplusplus.data.inventory

import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.testing.MemoryStorage
import de.myxes.listplusplus.testing.read
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SaveQueueTest {
    private fun TestScope.queue(storage: MemoryStorage) =
        SaveQueue(storage, backgroundScope, StandardTestDispatcher(testScheduler))

    private fun inventory(name: String): String {
        val inventory = Inventory()
        inventory.createItem(name)
        return InventoryJson.write(inventory)
    }

    @Test fun cancelledLoadDoesNotCancelPendingWrites() = runTest {
        val storage = MemoryStorage()
        val queue = queue(storage)
        queue.save(inventory("Hemd"))
        val load = launch { queue.load() }
        load.cancelAndJoin()
        runCurrent()
        assertEquals(1, storage.writes.size)
    }

    @Test fun retryReportsFailureAndNeverOverwritesNewerData() = runTest {
        val storage = MemoryStorage()
        val queue = queue(storage)
        storage.fail = true
        queue.save(inventory("Alt"))
        queue.retry()
        runCurrent()
        assertTrue(queue.unsaved.value)

        storage.fail = false
        val latest = inventory("Neu")
        queue.save(latest)
        queue.retry()
        runCurrent()
        assertEquals(listOf(latest), storage.writes)
        assertFalse(queue.unsaved.value)
    }

    @Test fun earlierSaveCannotConfirmAFailedRestore() = runTest {
        val storage = MemoryStorage()
        val queue = queue(storage)
        val original = inventory("Original")
        queue.save(original)
        runCurrent()
        storage.fail = true
        val restore = runCatching { queue.restore(inventory("Sicherung")) }
        assertTrue(restore.exceptionOrNull() is IllegalStateException)
        assertFalse(queue.unsaved.value)
        assertEquals(listOf(original), storage.writes)
    }

    @Test fun rejectedBackupPreservesUnsavedEditsForRetry() = runTest {
        val storage = MemoryStorage().apply { fail = true }
        val queue = queue(storage)
        val edit = inventory("Bearbeitet")
        queue.save(edit)
        assertTrue(runCatching { queue.restore(inventory("Sicherung")) }.isFailure)
        assertTrue(queue.unsaved.value)
        storage.fail = false
        queue.retry()
        runCurrent()
        assertEquals(listOf(edit), storage.writes)
    }

    @Test fun restoreCommitsOnceAndSupersedesPendingEdits() = runTest {
        val storage = MemoryStorage().apply { fail = true }
        val queue = queue(storage)
        queue.save(inventory("Fehlgeschlagene Änderung"))
        runCurrent()
        storage.fail = false
        // Undispatched, so that the restore is queued before the retry.
        val restored = async(start = CoroutineStart.UNDISPATCHED) { queue.restore(inventory("Sicherung")) }
        queue.retry()
        assertEquals("Sicherung", restored.await().items.single().name)
        runCurrent()
        assertEquals(1, storage.writes.size)
        assertFalse(queue.unsaved.value)
    }

    @Test fun queuedUpdatesAreWrittenAndReadInOrder() = runTest {
        val storage = MemoryStorage()
        val queue = queue(storage)
        val inventory = Inventory()
        repeat(8) {
            inventory.createItem("Artikel $it")
            queue.save(InventoryJson.write(inventory))
        }
        assertEquals(8, queue.load().items.size)
        assertEquals((1..8).toList(), storage.writes.map { read(it).items.size })
    }
}
