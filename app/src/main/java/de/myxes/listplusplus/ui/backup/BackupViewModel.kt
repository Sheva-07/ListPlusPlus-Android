package de.myxes.listplusplus.ui.backup

import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.backup.BackupArchive
import de.myxes.listplusplus.data.backup.BackupRepository
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class BackupViewModel(
    private val backups: BackupRepository,
    private val inventory: InventoryRepository,
    private val settings: SettingsRepository
) : BackupViewModelApi() {
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    override val state = _state.asStateFlow()

    override val lastBackup = settings.lastBackup.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    override fun onEvent(event: BackupEvent) {
        when (event) {
            BackupEvent.Create -> run(failed = { BackupState.Failed(it is BackupArchive.MissingPhoto) }) {
                BackupState.Ready(backups.create(inventory.snapshot()))
            }
            is BackupEvent.Inspect -> run(failed = { BackupState.RestoreFailed() }) {
                val file = backups.receive(event.uri)
                BackupState.Preview(file, backups.summarize(file), inventory.state.value?.totalCount ?: 0)
            }
            is BackupEvent.Restore -> run(failed = { BackupState.RestoreFailed(event.file) }) {
                inventory.open(backups.restore(event.file))
                BackupState.Restored
            }
            is BackupEvent.SaveTo -> run(failed = { BackupState.ExportFailed(event.file) }) {
                backups.export(event.file, event.uri)
                settings.recordBackup()
                BackupState.Saved
            }
            BackupEvent.Shared -> viewModelScope.launch { settings.recordBackup() }
            BackupEvent.Consumed -> _state.value = BackupState.Idle
        }
    }

    override fun shareableUri(file: File) = backups.shareableUri(file)

    /** Runs one task at a time and publishes its outcome. */
    private fun run(failed: (Exception) -> BackupState, work: suspend () -> BackupState) {
        if (_state.value == BackupState.Working) return
        _state.value = BackupState.Working
        viewModelScope.launch {
            _state.value = try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(e)
            }
        }
    }
}
