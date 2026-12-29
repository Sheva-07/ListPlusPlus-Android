package de.myxes.listplusplus.ui.item.photos

import android.net.Uri
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.Flow
import java.io.File

/** How many photos were added to the entry and how many could not be read. */
data class PhotoResult(val added: Int, val failed: Int)

/** What [rememberAddPhoto] and [StoredPhoto] use. The app binds [PhotoViewModel] to it, the previews an invented one. */
abstract class PhotoViewModelApi : ViewModel() {
    abstract val results: Flow<PhotoResult>

    abstract fun itemName(id: String): String

    /** The entry that the next photos belong to. */
    abstract fun select(itemId: String)

    /** A new temporary file for the camera app to write into. */
    abstract fun cameraTarget(): Uri

    abstract fun captured(success: Boolean)

    /** The existing files of [paths] with the position of the path they belong to. */
    abstract suspend fun readable(paths: List<String>): List<IndexedValue<File>>

    abstract fun import(uris: List<Uri>)
}
