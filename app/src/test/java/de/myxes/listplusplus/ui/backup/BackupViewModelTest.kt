package de.myxes.listplusplus.ui.backup

import de.myxes.listplusplus.data.backup.BackupRepository
import de.myxes.listplusplus.data.backup.BackupSummary
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.inventory.SaveQueue
import de.myxes.listplusplus.data.settings.SettingsRepository
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.testing.MemoryPreferences
import de.myxes.listplusplus.testing.MemoryStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONArray
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class BackupViewModelTest {
    @TempDir lateinit var folder: File
    private val photos get() = folder.resolve("photos").apply { mkdirs() }

    private val storage = MemoryStorage()
    private val settings = SettingsRepository(MemoryPreferences())
    private lateinit var inventory: InventoryRepository
    private lateinit var backups: BackupRepository

    @BeforeEach fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.model(): BackupViewModel {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val saves = SaveQueue(storage, backgroundScope, dispatcher)
        inventory = InventoryRepository(saves).apply { open(Inventory()) }
        backups = BackupRepository(saves, folder.resolve("cache"), photos, folder.resolve("old"),
            openInput = { null }, openOutput = { null }, uriFor = { error("Not shared") }, io = dispatcher)
        return BackupViewModel(backups, inventory, settings)
    }

    private fun BackupViewModel.createBackup(): File {
        onEvent(BackupEvent.Create)
        return (state.value as BackupState.Ready).file
    }

    @Test fun loadingABackupReplacesTheInventoryAsANewVersion() = runTest {
        val model = model()
        val towel = inventory.createItem("Handtuch", emptySet())
        inventory.addPhotos(towel.id, listOf(photos.resolve("a.jpg").apply { writeText("Foto") }.path))
        val file = model.createBackup()
        assertEquals(BackupSummary(items = 1, tags = 0, photos = 1), backups.summarize(file))

        inventory.removeItem(towel.id)
        inventory.createItem("Seife", emptySet())
        val versions = storage.writes.size
        model.onEvent(BackupEvent.Restore(file))

        assertEquals(BackupState.Restored, model.state.value)
        assertEquals(listOf("Handtuch"), inventory.state.value!!.items.map { it.name })
        assertEquals(versions + 1, storage.writes.size)
        // The photo is a copy of its own, so that deleting the first one does not matter.
        val photo = File(storage.saved().items.single().photoPathList.single())
        assertEquals("Foto", photo.readText())
        assertNotEquals(photos, photo.parentFile)
    }

    @Test fun aFailedRestoreKeepsEverythingAndCanBeRetried() = runTest {
        val model = model()
        val towel = inventory.createItem("Handtuch", emptySet())
        inventory.addPhotos(towel.id, listOf(photos.resolve("a.jpg").apply { writeText("Foto") }.path))
        val file = model.createBackup()
        inventory.renameItem(towel.id, "Badetuch")

        storage.fail = true
        model.onEvent(BackupEvent.Restore(file))
        assertEquals(BackupState.RestoreFailed(file), model.state.value)
        assertEquals(listOf("Badetuch"), inventory.state.value!!.items.map { it.name })
        assertEquals(listOf("a.jpg"), photos.list()!!.toList())

        storage.fail = false
        model.onEvent(BackupEvent.Restore(file))
        assertEquals(BackupState.Restored, model.state.value)
        assertEquals(listOf("Handtuch"), inventory.state.value!!.items.map { it.name })
    }

    @Test fun aMissingPhotoIsReportedAndLeavesNoFile() = runTest {
        val model = model()
        inventory.addPhotos(inventory.createItem("Handtuch", emptySet()).id, listOf(photos.resolve("weg.jpg").path))
        model.onEvent(BackupEvent.Create)
        assertEquals(BackupState.Failed(missingPhoto = true), model.state.value)
        assertTrue(folder.resolve("cache/shared-backups").list()!!.isEmpty())
        model.onEvent(BackupEvent.Consumed)
        assertEquals(BackupState.Idle, model.state.value)
    }

    @Test fun sharingCountsAsABackup() = runTest {
        val model = model()
        assertNull(settings.lastBackup.first())
        model.onEvent(BackupEvent.Shared)
        assertEquals(LocalDate.now(), settings.lastBackup.first())
    }

    /** A legacy folder document: restoring it must migrate it, not reject it. */
    @Test fun backupsOfOldVersionsAreMigrated() = runTest {
        val model = model()
        val legacy = JSONArray("""[{"categories":[{"id":"000","name":"Main","itemids":[]},
            {"id":"000000","name":"Einkauf","itemids":["000","001"]},
            {"id":"000001","name":"Urlaub","itemids":["001"]}]},
            {"items":[{"id":"000","name":"Milch","comment":"2 Liter","creationDate":"01-01-2026","photoPathList":[]},
            {"id":"001","name":"Sonnencreme","comment":"","creationDate":"01-01-2026","photoPathList":[]}]}]""")
        val file = backups.create(legacy.toString())
        assertEquals(BackupSummary(items = 2, tags = 2, photos = 0), backups.summarize(file))
        model.onEvent(BackupEvent.Restore(file))
        val restored = storage.saved()
        assertEquals(listOf("Milch", "Sonnencreme"), restored.items.map { it.name })
        assertEquals(listOf("Einkauf", "Urlaub"), restored.tags.map { it.name })
        assertEquals(listOf("Sonnencreme"), restored.tags[1].items.map { it.name })
        assertEquals("2 Liter", restored.items.first().comment)
    }
}
