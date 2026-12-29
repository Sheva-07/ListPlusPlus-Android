package de.myxes.listplusplus.ui.item.photos

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.photos.PhotoStorage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File

class PhotoViewModel(
    private val photos: PhotoStorage,
    private val inventory: InventoryRepository,
    /** Survives process death while the camera app is in front. */
    private val savedState: SavedStateHandle
) : PhotoViewModelApi() {
    private val _results = Channel<PhotoResult>(Channel.BUFFERED)
    override val results = _results.receiveAsFlow()

    override fun itemName(id: String) = inventory.item(id)?.name.orEmpty()

    override fun select(itemId: String) {
        savedState[ITEM] = itemId
    }

    override fun cameraTarget(): Uri {
        val file = photos.createCameraFile()
        savedState[CAMERA] = file.absolutePath
        return photos.shareableUri(file)
    }

    override fun captured(success: Boolean) {
        val file = savedState.remove<String>(CAMERA)?.let(::File) ?: return
        if (success) import(listOf(file.toUri()), temporary = file) else file.delete()
    }

    override suspend fun readable(paths: List<String>) = photos.readable(paths)

    override fun import(uris: List<Uri>) = import(uris, temporary = null)

    private fun import(uris: List<Uri>, temporary: File?) {
        val id = savedState.get<String>(ITEM) ?: return
        viewModelScope.launch {
            val paths = try {
                photos.import(uris)
            } finally {
                temporary?.delete()
            }
            if (paths.isNotEmpty()) inventory.addPhotos(id, paths)
            _results.send(PhotoResult(added = paths.size, failed = uris.size - paths.size))
        }
    }

    private companion object {
        const val ITEM = "photoItem"
        const val CAMERA = "cameraFile"
    }
}
