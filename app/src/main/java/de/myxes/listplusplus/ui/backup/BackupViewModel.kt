package de.myxes.listplusplus.ui.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.BackupArchive
import de.myxes.listplusplus.data.BackupRepository
import de.myxes.listplusplus.data.BackupSummary
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.data.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface BackupState {
    data object Idle : BackupState
    data object Working : BackupState
    data class Ready(val file: File) : BackupState
    data object Saved : BackupState
    data class ExportFailed(val file: File) : BackupState
    data class Failed(val missingPhoto: Boolean) : BackupState
    /** [replacedItems] is the number of entries that loading the backup would replace. */
    data class Preview(val file: File, val summary: BackupSummary, val replacedItems: Int) : BackupState
    data object Restored : BackupState
    /** [retry] is set if the file itself was fine and only writing it failed. */
    data class RestoreFailed(val retry: File? = null) : BackupState
}

sealed interface BackupEvent {
    data object Create : BackupEvent
    data class Inspect(val uri: Uri) : BackupEvent
    data class Restore(val file: File) : BackupEvent
    data class SaveTo(val file: File, val uri: Uri) : BackupEvent
    data object Shared : BackupEvent
    data object Consumed : BackupEvent
}

class BackupViewModel(
    private val backups: BackupRepository,
    private val store: InventoryStore,
    private val settings: SettingsRepository
) : ViewModel() {
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state = _state.asStateFlow()

    val lastBackup = settings.lastBackup.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onEvent(event: BackupEvent) {
        when (event) {
            BackupEvent.Create -> run(failed = { BackupState.Failed(it is BackupArchive.MissingPhoto) }) {
                BackupState.Ready(backups.create(store.snapshot()))
            }
            is BackupEvent.Inspect -> run(failed = { BackupState.RestoreFailed() }) {
                val file = backups.receive(event.uri)
                BackupState.Preview(file, backups.summarize(file), store.state.value?.totalCount ?: 0)
            }
            is BackupEvent.Restore -> run(failed = { BackupState.RestoreFailed(event.file) }) {
                store.bind(backups.restore(event.file))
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
