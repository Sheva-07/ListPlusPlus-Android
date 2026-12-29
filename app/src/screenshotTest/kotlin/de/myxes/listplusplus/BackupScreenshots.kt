package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.data.backup.BackupSummary
import de.myxes.listplusplus.ui.backup.BackupState
import de.myxes.listplusplus.ui.backup.BackupViewModelApi
import de.myxes.listplusplus.ui.preview.PreviewBackupViewModel
import de.myxes.listplusplus.ui.preview.ScreenPreview
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import java.io.File

private val file = File("backup.zip")

@PreviewTest
@Phone
@Composable
fun BackupWorking() = HomeWithBackup(BackupState.Working)

@PreviewTest
@Phone
@Composable
fun BackupReady() = HomeWithBackup(BackupState.Ready(file))

@PreviewTest
@Phone
@Composable
fun BackupLoad() = HomeWithBackup(BackupState.Preview(file, BackupSummary(12, 4, 7), replacedItems = 9))

@PreviewTest
@Phone
@Composable
fun BackupExportFailed() = HomeWithBackup(BackupState.ExportFailed(file))

@PreviewTest
@Phone
@Composable
fun BackupUnreadable() = HomeWithBackup(BackupState.RestoreFailed())

@Composable
private fun HomeWithBackup(state: BackupState) =
    ScreenPreview(module { viewModel<BackupViewModelApi> { PreviewBackupViewModel(state) } }) { HomeWith() }
