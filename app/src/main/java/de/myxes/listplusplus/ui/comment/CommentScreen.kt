package de.myxes.listplusplus.ui.comment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.ui.components.AddAction
import de.myxes.listplusplus.ui.components.AddMenu
import de.myxes.listplusplus.ui.components.ConfirmDeletion
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.components.ListIconButton
import de.myxes.listplusplus.ui.components.ListSheet
import de.myxes.listplusplus.ui.components.appointmentRanges
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.theme.ListColors
import org.koin.compose.viewmodel.koinViewModel

/** Lines that become appointments are marked while typing. */
private val MarkAppointments = OutputTransformation {
    for (range in appointmentRanges(asCharSequence().toString())) {
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
    }
}

/** A pending change that would delete an appointment and therefore needs confirmation. */
private class Pending(val accept: () -> Unit)

/** [menuOpen] is how the menu of the plus button starts, for the previews. */
@Composable
fun CommentScreen(
    onClose: () -> Unit,
    model: CommentViewModelApi = koinViewModel(),
    menuOpen: Boolean = false
) {
    var menu by rememberSaveable { mutableStateOf(menuOpen) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var phone by rememberSaveable { mutableStateOf(false) }
    var appointment by rememberSaveable { mutableStateOf<AppointmentRequest?>(null) }
    var pending by remember { mutableStateOf<Pending?>(null) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val draft = model.draft

    fun close() {
        keyboard?.hide()
        onClose()
    }

    fun apply(entries: List<HistoryEntry>, added: Int, accept: () -> Unit) {
        if (model.removesAppointment(entries, added)) pending = Pending(accept) else accept()
    }

    fun done() {
        val entries = model.edit()
        apply(entries, 0) {
            model.save(entries)
            close()
        }
    }

    // Unsaved changes are never dropped without asking.
    fun leave() {
        if (model.changed) {
            // The sheet starts at the bottom edge, not above a keyboard that is just closing.
            keyboard?.hide()
            leaving = true
        } else close()
    }

    fun resumeWriting(cursor: Int) {
        draft.edit { selection = TextRange(cursor.coerceIn(0, length)) }
        focus.requestFocus()
        keyboard?.show()
    }

    BackHandler { leave() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(bottom = 64.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ListIconButton(R.drawable.ic_close, stringResource(R.string.close), ::leave)
                Text(
                    model.title,
                    Modifier.weight(1f).padding(start = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                DialogButton(stringResource(R.string.save), ::done, primary = true)
            }
            val frame = RoundedCornerShape(13.dp)
            BasicTextField(
                state = draft,
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .border(1.5.dp, ListColors.Frame, frame)
                    .padding(14.dp)
                    .focusRequester(focus)
                    .testTag("draft"),
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = ListColors.Ink),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                outputTransformation = MarkAppointments,
                decorator = { field ->
                    Box {
                        if (draft.text.isEmpty()) {
                            Text(stringResource(R.string.write_comment), style = MaterialTheme.typography.bodyLarge)
                        }
                        field()
                    }
                }
            )
        }
        AddMenu(
            expanded = menu,
            onExpandedChange = { menu = it },
            actions = listOf(
                AddAction(stringResource(R.string.phone), R.drawable.ic_phone) { phone = true },
                AddAction(stringResource(R.string.appointment), R.drawable.ic_menu_calendar) {
                    keyboard?.hide()
                    val text = draft.text.toString()
                    val start = draft.selection.min
                    val end = draft.selection.max
                    val excerpt = if (start != end) text.substring(start, end)
                    else text.take(start).substringAfterLast('\n') + text.drop(start).substringBefore('\n')
                    appointment = AppointmentRequest(end, excerpt)
                }
            )
        )
    }

    LaunchedEffect(Unit) { focus.requestFocus() }

    if (phone) {
        PhoneSheet(
            onInsert = { number ->
                val text = draft.text.toString()
                val cursor = draft.selection.max
                val end = text.indexOf('\n', cursor).takeIf { it >= 0 } ?: text.length
                val prefix = if (end == 0 || text[end - 1] == '\n') "" else "\n"
                val line = prefix + "Tel. " + number
                draft.edit { replace(end, end, line) }
                resumeWriting(end + line.length)
            },
            onDismiss = { phone = false }
        )
    }

    appointment?.let { request ->
        AppointmentDialog(
            initial = remember(request) { model.suggestion(request.excerpt) },
            onInsert = { slot, repeat ->
                val entries = model.insert(request.cursor, request.excerpt, slot, repeat)
                apply(entries, 1) { resumeWriting(model.stage(entries)) }
            },
            onDismiss = { appointment = null }
        )
    }

    pending?.let { change ->
        ConfirmDeletion(
            question = stringResource(R.string.delete_appointment_question),
            onConfirm = change.accept,
            onDismiss = { pending = null }
        )
    }

    if (leaving) {
        UnsavedCommentSheet(model.title, onSave = ::done, onDiscard = ::close, onDismiss = { leaving = false })
    }
}

/** The question before unsaved changes are dropped. Closing the sheet any other way keeps writing. */
@Composable
internal fun UnsavedCommentSheet(title: String, onSave: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    ListSheet(onDismiss) { then ->
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.save_comment_question),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                stringResource(R.string.comment_changed, title),
                Modifier.padding(bottom = 4.dp),
                style = MaterialTheme.typography.labelMedium
            )
            val wide = Modifier.fillMaxWidth()
            DialogButton(stringResource(R.string.save), { then(onSave) }, wide, primary = true)
            DialogButton(stringResource(R.string.keep_writing), { then {} }, wide)
            DialogButton(stringResource(R.string.discard_changes), { then(onDiscard) }, wide, danger = true)
        }
    }
}

@Preview
@Composable
internal fun CommentPreview() = ScreenPreview {
    CommentScreen(onClose = {})
}
