package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.ui.comment.AppointmentDialog
import de.myxes.listplusplus.ui.comment.CommentPreview
import de.myxes.listplusplus.ui.comment.CommentScreen
import de.myxes.listplusplus.ui.comment.CommentViewModelApi
import de.myxes.listplusplus.ui.comment.PhoneSheet
import de.myxes.listplusplus.ui.comment.UnsavedCommentSheet
import de.myxes.listplusplus.ui.preview.PREVIEW_ENTRY
import de.myxes.listplusplus.ui.preview.PreviewCommentViewModel
import de.myxes.listplusplus.ui.preview.ScreenPreview
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

@PreviewTest
@Phone
@Composable
fun Comment() = CommentPreview()

@PreviewTest
@Phone
@Composable
fun CommentEmpty() = ScreenPreview(
    module { viewModel<CommentViewModelApi> { PreviewCommentViewModel(get(), entry = "Hemd") } }
) { CommentScreen(onClose = {}) }

@PreviewTest
@Phone
@Composable
fun CommentAddMenu() = ScreenPreview { CommentScreen(onClose = {}, menuOpen = true) }

@PreviewTest
@Phone
@Composable
fun CommentPhone() = ScreenPreview { PhoneSheet(onInsert = {}, onDismiss = {}) }

@PreviewTest
@Phone
@Composable
fun CommentAppointment() = ScreenPreview {
    CommentScreen(onClose = {})
    AppointmentDialog(initial = null, onInsert = { _, _ -> }, onDismiss = {})
}

@PreviewTest
@Phone
@Composable
fun CommentUnsaved() = ScreenPreview {
    UnsavedCommentSheet(PREVIEW_ENTRY, onSave = {}, onDiscard = {}, onDismiss = {})
}
