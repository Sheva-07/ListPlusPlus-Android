package de.myxes.listplusplus.ui.backup

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.components.OptionsSheet
import de.myxes.listplusplus.ui.components.SheetOption
import de.myxes.listplusplus.ui.theme.LocalClock
import org.koin.compose.viewmodel.koinViewModel
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** [lastBackup] is the day of the last saved or shared backup, "12.12." or with year if older. */
class BackupActions(val lastBackup: String?, val create: () -> Unit, val load: () -> Unit)

/** The dialogs and file choosers of creating and loading a backup. */
@Composable
fun rememberBackupActions(model: BackupViewModelApi = koinViewModel()): BackupActions {
    val state by model.state.collectAsStateWithLifecycle()
    val lastBackup by model.lastBackup.collectAsStateWithLifecycle()
    // The backup waiting for a place chosen by the user.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }

    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.onEvent(BackupEvent.Inspect(uri))
    }
    val saveAs = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val file = pending?.let(::File)
        pending = null
        if (uri != null && file != null) model.onEvent(BackupEvent.SaveTo(file, uri))
    }

    fun chooseDestination(file: File) {
        pending = file.absolutePath
        // Drop the random suffix from the temporary archive name.
        saveAs.launch(file.name.substringBeforeLast('_') + ".zip")
    }

    BackupDialogs(state, model, ::chooseDestination)

    val pattern = if (lastBackup?.year == LocalDate.now(LocalClock.current).year) "dd.MM." else "dd.MM.yyyy"
    return BackupActions(
        lastBackup = lastBackup?.format(DateTimeFormatter.ofPattern(pattern)),
        create = { model.onEvent(BackupEvent.Create) },
        load = { chooser.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }
    )
}

@Composable
private fun BackupDialogs(state: BackupState, model: BackupViewModelApi, chooseDestination: (File) -> Unit) {
    val context = LocalContext.current
    val done = { model.onEvent(BackupEvent.Consumed) }
    val saved = stringResource(R.string.backup_saved)
    val restored = stringResource(R.string.restored)
    val missingPhoto = stringResource(R.string.backup_missing_photo)
    val failed = stringResource(R.string.backup_failed)
    val shareTitle = stringResource(R.string.share_backup)

    // Outcomes that only need a short note.
    LaunchedEffect(state) {
        val message = when (state) {
            BackupState.Saved -> saved
            is BackupState.Failed -> if (state.missingPhoto) missingPhoto else failed
            BackupState.Restored -> restored
            else -> return@LaunchedEffect
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        done()
    }

    when (state) {
        BackupState.Working -> AlertDialog(
            onDismissRequest = {},
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.backup_working))
                }
            },
            confirmButton = {}
        )

        // Two equal ways to keep the file, so they are offered like every other set of options.
        is BackupState.Ready -> OptionsSheet(
            title = stringResource(R.string.backup_ready_title),
            subtitle = stringResource(R.string.backup_ready_detail),
            options = listOf(
                SheetOption(stringResource(R.string.save_as), R.drawable.ic_menu_restore) {
                    chooseDestination(state.file)
                },
                SheetOption(stringResource(R.string.share), R.drawable.ic_menu_backup) {
                    share(context, model.shareableUri(state.file), shareTitle)
                    model.onEvent(BackupEvent.Shared)
                }
            ),
            onDismiss = done
        )

        is BackupState.ExportFailed -> AlertDialog(
            onDismissRequest = done,
            title = { Text(stringResource(R.string.export_failed_title)) },
            text = { Text(stringResource(R.string.export_failed_detail)) },
            dismissButton = { DialogButton(stringResource(R.string.cancel), done) },
            confirmButton = {
                DialogButton(stringResource(R.string.other_place), primary = true, onClick = {
                    done()
                    chooseDestination(state.file)
                })
            }
        )

        is BackupState.Preview -> {
            val (items, tags, photos) = state.summary
            AlertDialog(
                onDismissRequest = done,
                title = { Text(stringResource(R.string.load_backup_question)) },
                text = { Text(stringResource(R.string.load_backup_detail, items, tags, photos, state.replacedItems)) },
                dismissButton = { DialogButton(stringResource(R.string.cancel), done) },
                confirmButton = {
                    DialogButton(stringResource(R.string.load), { model.onEvent(BackupEvent.Restore(state.file)) }, primary = true)
                }
            )
        }

        is BackupState.RestoreFailed -> {
            val retry = state.retry
            AlertDialog(
                onDismissRequest = done,
                title = { Text(stringResource(R.string.restore_failed_title)) },
                text = {
                    Text(stringResource(if (retry == null) R.string.restore_unreadable else R.string.restore_write_failed))
                },
                dismissButton = { DialogButton(stringResource(R.string.close), done) },
                confirmButton = {
                    if (retry != null) {
                        DialogButton(stringResource(R.string.retry), { model.onEvent(BackupEvent.Restore(retry)) }, primary = true)
                    }
                }
            )
        }

        BackupState.Idle, BackupState.Saved, BackupState.Restored, is BackupState.Failed -> Unit
    }
}

private fun share(context: Context, uri: Uri, title: String) {
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("Backup", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(share, title))
}
