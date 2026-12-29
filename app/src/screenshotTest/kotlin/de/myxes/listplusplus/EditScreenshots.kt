package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.ui.edit.EditDialog
import de.myxes.listplusplus.ui.edit.EditDialogState
import de.myxes.listplusplus.ui.edit.EditDialogs
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.preview.previewInventory
import org.koin.compose.koinInject
import org.koin.dsl.module

@PreviewTest
@Phone
@Composable
fun NewEntry() = EditSheet { EditDialog.Name(isTag = false) }

@PreviewTest
@Phone
@Composable
fun NewTag() = EditSheet { EditDialog.Name(isTag = true) }

@PreviewTest
@Phone
@Composable
fun RenameEntry() = EditSheet { EditDialog.Name(isTag = false, id = entryNamed("Handtuch")) }

@PreviewTest
@Phone
@Composable
fun EntryOptions() = EditSheet { EditDialog.ItemOptions(entryNamed("Handtuch")) }

@PreviewTest
@Phone
@Composable
fun TagOptions() = EditSheet { EditDialog.TagOptions(tagNamed("Urlaub")) }

@PreviewTest
@Phone
@Composable
fun DeleteEntry() = EditSheet { EditDialog.RemoveItem(entryNamed("Handtuch")) }

@PreviewTest
@Phone
@Composable
fun DeleteTag() = EditSheet { EditDialog.RemoveTag(tagNamed("Urlaub")) }

/** With a filter, because the sheets offer the most then. The renderer never shows the screen behind a sheet. */
@Composable
private fun EditSheet(dialog: InventoryRepository.() -> EditDialog) =
    ScreenPreview(module { single { previewInventory(filter = "Urlaub") } }) {
        val inventory = koinInject<InventoryRepository>()
        EditDialogs(remember { EditDialogState(inventory.dialog()) })
    }

internal fun InventoryRepository.entryNamed(name: String) = current.items.first { it.name == name }.id

private fun InventoryRepository.tagNamed(name: String) = current.tags.first { it.name == name }.id
