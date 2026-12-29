package de.myxes.listplusplus.ui.edit

import androidx.lifecycle.ViewModel
import de.myxes.listplusplus.domain.model.InventoryState
import de.myxes.listplusplus.domain.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** What [EditDialogs] uses. The app binds [EditViewModel] to it, the previews an invented one. */
abstract class EditViewModelApi : ViewModel() {
    /** Null until an inventory is loaded. */
    abstract val state: StateFlow<InventoryState?>

    /** Emits the ID of every new entry once. */
    abstract val created: Flow<String>

    abstract fun itemName(id: String): String

    abstract fun tagName(id: String): String

    /** The day an entry was created, as "31.12.2026". Null if there is no such entry. */
    abstract fun creationDate(id: String): String?

    /** The tags of the other entries called [name]. */
    abstract fun namesakeTags(name: String, exceptId: String?): List<String>

    /** Creates a tag, or renames the one with this [id]. Tag names are unique: returns false for a taken one. */
    abstract fun submitTag(id: String?, name: String): Boolean

    /**
     * Creates an entry with the given tags, or renames the one with this [id]. Returns false if
     * another entry has that name already, unless the user has confirmed that with [allowNamesake].
     */
    abstract fun submitItem(id: String?, name: String, tagIds: Set<String>, allowNamesake: Boolean): Boolean

    abstract fun removeItem(id: String)

    /** The entries of the tag stay. */
    abstract fun removeTag(id: String)

    abstract fun removeTagFromItem(itemId: String, tagId: String)
}
