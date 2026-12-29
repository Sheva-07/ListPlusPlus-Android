package de.myxes.listplusplus.ui.item

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.InventoryStore
import de.myxes.listplusplus.data.PhotoStorage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File

/** How many photos were added to the entry and how many could not be read. */
data class PhotoResult(val added: Int, val failed: Int)

class PhotoViewModel(
    private val photos: PhotoStorage,
    private val store: InventoryStore,
    /** Survives process death while the camera app is in front. */
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val _results = Channel<PhotoResult>(Channel.BUFFERED)
    val results = _results.receiveAsFlow()

    fun itemName(id: String) = store.item(id)?.name.orEmpty()

    /** The entry that the next photos belong to. */
    fun select(itemId: String) {
        savedState[ITEM] = itemId
    }

    /** A new temporary file for the camera app to write into. */
    fun cameraTarget(): Uri {
        val file = photos.createCameraFile()
        savedState[CAMERA] = file.absolutePath
        return photos.shareableUri(file)
    }

    fun captured(success: Boolean) {
        val file = savedState.remove<String>(CAMERA)?.let(::File) ?: return
        if (success) import(listOf(file.toUri()), temporary = file) else file.delete()
    }

    fun import(uris: List<Uri>, temporary: File? = null) {
        val id = savedState.get<String>(ITEM) ?: return
        viewModelScope.launch {
            val paths = try {
                photos.import(uris)
            } finally {
                temporary?.delete()
            }
            if (paths.isNotEmpty()) store.addPhotos(id, paths)
            _results.send(PhotoResult(added = paths.size, failed = uris.size - paths.size))
        }
    }

    private companion object {
        const val ITEM = "photoItem"
        const val CAMERA = "cameraFile"
    }
}
