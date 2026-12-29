package de.myxes.listplusplus.ui.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import de.myxes.listplusplus.data.backup.BackupSummary
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.time.LocalDate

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

/** What [rememberBackupActions] uses. The app binds [BackupViewModel] to it, the previews an invented one. */
abstract class BackupViewModelApi : ViewModel() {
    abstract val state: StateFlow<BackupState>

    /** The day of the last saved or shared backup. */
    abstract val lastBackup: StateFlow<LocalDate?>

    /** Lets the app chosen for sharing read [file]. */
    abstract fun shareableUri(file: File): Uri

    abstract fun onEvent(event: BackupEvent)
}
