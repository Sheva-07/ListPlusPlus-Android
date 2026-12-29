package de.myxes.listplusplus.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.InventoryState
import de.myxes.listplusplus.ui.components.ConfirmDeletion
import de.myxes.listplusplus.ui.components.OptionsSheet
import de.myxes.listplusplus.ui.components.SheetOption

/** The dialog or sheet that is open above a screen. */
sealed interface InventoryDialog {
    /** One sheet for a new entry, a new tag and renaming either. [id] is null when creating. */
    data class Name(val isTag: Boolean, val id: String? = null) : InventoryDialog
    data class ItemOptions(val id: String) : InventoryDialog
    data class TagOptions(val id: String) : InventoryDialog
    data class RemoveItem(val id: String) : InventoryDialog
    data class RemoveTag(val id: String) : InventoryDialog
}

class DialogState(initial: InventoryDialog? = null) {
    var current by mutableStateOf(initial)
}

@Composable
fun rememberDialogState() = rememberSaveable(
    saver = listSaver(
        save = { state ->
            when (val dialog = state.current) {
                null -> emptyList()
                is InventoryDialog.Name -> listOf("name", dialog.id.orEmpty(), dialog.isTag.toString())
                is InventoryDialog.ItemOptions -> listOf("item", dialog.id)
                is InventoryDialog.TagOptions -> listOf("tag", dialog.id)
                is InventoryDialog.RemoveItem -> listOf("removeItem", dialog.id)
                is InventoryDialog.RemoveTag -> listOf("removeTag", dialog.id)
            }
        },
        restore = { saved ->
            DialogState(
                when (saved.firstOrNull()) {
                    "name" -> InventoryDialog.Name(saved[2].toBoolean(), saved[1].ifEmpty { null })
                    "item" -> InventoryDialog.ItemOptions(saved[1])
                    "tag" -> InventoryDialog.TagOptions(saved[1])
                    "removeItem" -> InventoryDialog.RemoveItem(saved[1])
                    "removeTag" -> InventoryDialog.RemoveTag(saved[1])
                    else -> null
                }
            )
        }
    )
) { DialogState() }

/**
 * [beforeItemLeaves] runs before an entry disappears from the current screen.
 */
@Composable
fun InventoryDialogs(
    dialogs: DialogState,
    inventory: InventoryViewModel,
    state: InventoryState,
    beforeItemLeaves: () -> Unit = {}
) {
    val dialog = dialogs.current ?: return
    val dismiss = { dialogs.current = null }
    // The filter an entry is shown under. Removing the entry from it hides it from this list.
    fun filterOf(itemId: String) = state.activeTags.lastOrNull()?.takeIf { itemId in it.itemIds }

    fun removeFromTag(itemId: String, tagId: String) {
        beforeItemLeaves()
        inventory.onEvent(InventoryEvent.RemoveItemTag(itemId, tagId))
    }

    fun removeEverywhere(itemId: String) {
        beforeItemLeaves()
        inventory.onEvent(InventoryEvent.RemoveItem(itemId))
    }

    when (dialog) {
        is InventoryDialog.Name -> NameSheet(dialog, inventory, state, dismiss)

        is InventoryDialog.TagOptions -> {
            val tag = state.allTags.firstOrNull { it.id == dialog.id } ?: return
            val count = tag.itemIds.size
            OptionsSheet(
                title = tag.name,
                subtitle = stringResource(R.string.tag_subtitle, pluralStringResource(R.plurals.entries, count, count)),
                options = listOf(
                    SheetOption(stringResource(R.string.rename), R.drawable.ic_action_rename) {
                        dialogs.current = InventoryDialog.Name(isTag = true, id = tag.id)
                    },
                    SheetOption(stringResource(R.string.delete_tag), R.drawable.ic_action_delete, danger = true) {
                        dialogs.current = InventoryDialog.RemoveTag(tag.id)
                    }
                ),
                onDismiss = { if (dialogs.current == dialog) dismiss() }
            )
        }

        is InventoryDialog.ItemOptions -> {
            val id = dialog.id
            val created = inventory.creationDate(id) ?: return
            val filter = filterOf(id)
            val options = buildList {
                add(SheetOption(stringResource(R.string.rename), R.drawable.ic_action_rename) {
                    dialogs.current = InventoryDialog.Name(isTag = false, id = id)
                })
                if (filter != null) {
                    add(SheetOption(stringResource(R.string.remove_from_tag, filter.name), R.drawable.ic_action_untag) {
                        removeFromTag(id, filter.id)
                    })
                }
                add(SheetOption(stringResource(R.string.delete), R.drawable.ic_action_delete, danger = true) {
                    dialogs.current = InventoryDialog.RemoveItem(id)
                })
            }
            OptionsSheet(
                title = inventory.itemName(id),
                // The date is a side note, so it is only shown here.
                subtitle = stringResource(R.string.created_on, created),
                options = options,
                onDismiss = { if (dialogs.current == dialog) dismiss() }
            )
        }

        is InventoryDialog.RemoveTag -> {
            val tag = state.allTags.firstOrNull { it.id == dialog.id } ?: return
            ConfirmDeletion(
                question = stringResource(R.string.delete_tag_question, tag.name),
                detail = stringResource(R.string.delete_tag_detail),
                onConfirm = { inventory.onEvent(InventoryEvent.RemoveTag(tag.id)) },
                onDismiss = dismiss
            )
        }

        // Deleting always removes the entry completely. Leaving one tag is offered elsewhere.
        is InventoryDialog.RemoveItem -> {
            val id = dialog.id
            val name = inventory.itemName(id).ifEmpty { return }
            val tags = state.membershipsOf(id).map { it.name }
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
