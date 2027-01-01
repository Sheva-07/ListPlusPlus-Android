package de.myxes.listplusplus.ui.edit

import de.myxes.listplusplus.data.lists.ListRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class EditViewModel(private val lists: ListRepository) : EditViewModelApi() {
    override val state = lists.state

    private val _created = Channel<String>(Channel.BUFFERED)
    override val created = _created.receiveAsFlow()

    override fun itemName(id: String) = lists.item(id)?.name.orEmpty()

    override fun tagName(id: String) = lists.tag(id)?.name.orEmpty()

    override fun creationDate(id: String) = lists.item(id)?.creationDate?.replace('-', '.')

    override fun namesakeTags(name: String, exceptId: String?) = lists.namesakeTags(name, exceptId).orEmpty()

    override fun submitTag(id: String?, name: String): Boolean {
        if (name.isBlank() || !lists.isLoaded || lists.isTagNameTaken(name, id)) return false
        if (id == null) lists.createTag(name) else lists.renameTag(id, name)
        return true
    }

    override fun submitItem(id: String?, name: String, tagIds: Set<String>, allowNamesake: Boolean): Boolean {
        if (name.isBlank() || !lists.isLoaded) return false
        // Saving an entry under the name it already has is no new namesake.
        val unchanged = lists.item(id)?.name.equals(name, ignoreCase = true)
        if (!allowNamesake && !unchanged && lists.namesakeTags(name, id) != null) return false
        if (id == null) _created.trySend(lists.createItem(name, tagIds).id)
        else lists.renameItem(id, name)
        return true
    }

    override fun removeItem(id: String) = lists.removeItem(id)

    override fun removeTag(id: String) = lists.removeTag(id)

    override fun removeTagFromItem(itemId: String, tagId: String) = lists.removeTagFromItem(itemId, tagId)
}
