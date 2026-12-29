package de.myxes.listplusplus.ui.edit

import de.myxes.listplusplus.data.inventory.InventoryRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class EditViewModel(private val inventory: InventoryRepository) : EditViewModelApi() {
    override val state = inventory.state

    private val _created = Channel<String>(Channel.BUFFERED)
    override val created = _created.receiveAsFlow()

    override fun itemName(id: String) = inventory.item(id)?.name.orEmpty()

    override fun tagName(id: String) = inventory.tag(id)?.name.orEmpty()

    override fun creationDate(id: String) = inventory.item(id)?.creationDate?.replace('-', '.')

    override fun namesakeTags(name: String, exceptId: String?) = inventory.namesakeTags(name, exceptId).orEmpty()

    override fun submitTag(id: String?, name: String): Boolean {
        if (name.isBlank() || !inventory.isLoaded || inventory.isTagNameTaken(name, id)) return false
        if (id == null) inventory.createTag(name) else inventory.renameTag(id, name)
        return true
    }

    override fun submitItem(id: String?, name: String, tagIds: Set<String>, allowNamesake: Boolean): Boolean {
        if (name.isBlank() || !inventory.isLoaded) return false
        // Saving an entry under the name it already has is no new namesake.
        val unchanged = inventory.item(id)?.name.equals(name, ignoreCase = true)
        if (!allowNamesake && !unchanged && inventory.namesakeTags(name, id) != null) return false
        if (id == null) _created.trySend(inventory.createItem(name, tagIds).id)
        else inventory.renameItem(id, name)
        return true
    }

    override fun removeItem(id: String) = inventory.removeItem(id)

    override fun removeTag(id: String) = inventory.removeTag(id)

    override fun removeTagFromItem(itemId: String, tagId: String) = inventory.removeTagFromItem(itemId, tagId)
}
