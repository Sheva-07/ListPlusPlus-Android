package de.myxes.listplusplus.ui.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.components.ConfirmDeletion
import de.myxes.listplusplus.ui.components.OptionsSheet
import de.myxes.listplusplus.ui.components.SheetOption
import org.koin.compose.viewmodel.koinViewModel

/** The dialog or sheet that is open above a screen. */
sealed interface EditDialog {
    /** One sheet for a new entry, a new tag and renaming either. [id] is null when creating. */
    data class Name(val isTag: Boolean, val id: String? = null) : EditDialog
    data class ItemOptions(val id: String) : EditDialog
    data class TagOptions(val id: String) : EditDialog
    data class RemoveItem(val id: String) : EditDialog
    data class RemoveTag(val id: String) : EditDialog
}

class EditDialogState(initial: EditDialog? = null) {
    var current by mutableStateOf(initial)
}

@Composable
fun rememberEditDialogState() = rememberSaveable(
    saver = listSaver(
        save = { state ->
            when (val dialog = state.current) {
                null -> emptyList()
                is EditDialog.Name -> listOf("name", dialog.id.orEmpty(), dialog.isTag.toString())
                is EditDialog.ItemOptions -> listOf("item", dialog.id)
                is EditDialog.TagOptions -> listOf("tag", dialog.id)
                is EditDialog.RemoveItem -> listOf("removeItem", dialog.id)
                is EditDialog.RemoveTag -> listOf("removeTag", dialog.id)
            }
        },
        restore = { saved ->
            EditDialogState(
                when (saved.firstOrNull()) {
                    "name" -> EditDialog.Name(saved[2].toBoolean(), saved[1].ifEmpty { null })
                    "item" -> EditDialog.ItemOptions(saved[1])
                    "tag" -> EditDialog.TagOptions(saved[1])
                    "removeItem" -> EditDialog.RemoveItem(saved[1])
                    "removeTag" -> EditDialog.RemoveTag(saved[1])
                    else -> null
                }
            )
        }
    )
) { EditDialogState() }

/**
 * Creating, renaming and deleting entries and tags, for every screen that offers it.
 * [beforeItemLeaves] runs before an entry disappears from the current screen.
 */
@Composable
fun EditDialogs(
    dialogs: EditDialogState,
    beforeItemLeaves: () -> Unit = {},
    model: EditViewModelApi = koinViewModel()
) {
    val state = model.state.collectAsStateWithLifecycle().value ?: return
    val dialog = dialogs.current ?: return
    val dismiss = { dialogs.current = null }
    // The filter an entry is shown under. Removing the entry from it hides it from this list.
    fun filterOf(itemId: String) = state.activeTags.lastOrNull()?.takeIf { itemId in it.itemIds }

    fun removeFromTag(itemId: String, tagId: String) {
        beforeItemLeaves()
        model.removeTagFromItem(itemId, tagId)
    }

    fun removeEverywhere(itemId: String) {
        beforeItemLeaves()
        model.removeItem(itemId)
    }

    when (dialog) {
        is EditDialog.Name -> NameSheet(dialog, model, state, dismiss)

        is EditDialog.TagOptions -> {
            val tag = state.allTags.firstOrNull { it.id == dialog.id } ?: return
            val count = tag.itemIds.size
            OptionsSheet(
                title = tag.name,
                subtitle = stringResource(R.string.tag_subtitle, pluralStringResource(R.plurals.entries, count, count)),
                options = listOf(
                    SheetOption(stringResource(R.string.rename), R.drawable.ic_action_rename) {
                        dialogs.current = EditDialog.Name(isTag = true, id = tag.id)
                    },
                    SheetOption(stringResource(R.string.delete_tag), R.drawable.ic_action_delete, danger = true) {
                        dialogs.current = EditDialog.RemoveTag(tag.id)
                    }
                ),
                onDismiss = { if (dialogs.current == dialog) dismiss() }
            )
        }

        is EditDialog.ItemOptions -> {
            val id = dialog.id
            val created = model.creationDate(id) ?: return
            val filter = filterOf(id)
            val options = buildList {
                add(SheetOption(stringResource(R.string.rename), R.drawable.ic_action_rename) {
                    dialogs.current = EditDialog.Name(isTag = false, id = id)
                })
                if (filter != null) {
                    add(SheetOption(stringResource(R.string.remove_from_tag, filter.name), R.drawable.ic_action_untag) {
                        removeFromTag(id, filter.id)
                    })
                }
                add(SheetOption(stringResource(R.string.delete), R.drawable.ic_action_delete, danger = true) {
                    dialogs.current = EditDialog.RemoveItem(id)
                })
            }
            OptionsSheet(
                title = model.itemName(id),
                // The date is a side note, so it is only shown here.
                subtitle = stringResource(R.string.created_on, created),
                options = options,
                onDismiss = { if (dialogs.current == dialog) dismiss() }
            )
        }

        is EditDialog.RemoveTag -> {
            val tag = state.allTags.firstOrNull { it.id == dialog.id } ?: return
            ConfirmDeletion(
                question = stringResource(R.string.delete_tag_question, tag.name),
                detail = stringResource(R.string.delete_tag_detail),
                onConfirm = { model.removeTag(tag.id) },
                onDismiss = dismiss
            )
        }

        // Deleting always removes the entry completely. Leaving one tag is offered elsewhere.
        is EditDialog.RemoveItem -> {
            val id = dialog.id
            val name = model.itemName(id).ifEmpty { return }
            val tags = state.tagsOf(id).map { it.name }
            val places = if (tags.size < 2) tags.firstOrNull()
            else stringResource(R.string.and, tags.dropLast(1).joinToString(", "), tags.last())
            ConfirmDeletion(
                question = stringResource(R.string.delete_question, name),
                detail = places?.let { stringResource(R.string.disappears_from, it) },
                onConfirm = { removeEverywhere(id) },
                onDismiss = dismiss
            )
        }
    }
}
