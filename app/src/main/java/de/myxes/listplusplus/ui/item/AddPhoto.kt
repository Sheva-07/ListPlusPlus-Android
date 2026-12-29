package de.myxes.listplusplus.ui.item

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.components.OptionRow
import de.myxes.listplusplus.ui.components.SheetOption
import org.koin.compose.viewmodel.koinViewModel
import java.io.IOException

/**
 * Lets a screen add a photo to an entry, from the camera or the Android photo picker, which
 * needs no permission. Returns the function that opens the choice.
 */
@Composable
fun rememberAddPhoto(): (itemId: String) -> Unit {
    val photos: PhotoViewModel = koinViewModel()
    val context = LocalContext.current
    val resources = LocalResources.current
    var choosingFor by rememberSaveable { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.photo_failed)
    val noApp = stringResource(R.string.no_app_found)
    val noAccess = stringResource(R.string.no_photo_access)
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) photos.import(uris)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture(), photos::captured)

    LaunchedEffect(photos) {
        photos.results.collect { result ->
            val count = result.added
            if (count > 0) message(resources.getQuantityString(R.plurals.photos_added, count, count))
            if (result.failed > 0) message(failed)
        }
    }

    fun open(action: () -> Unit): Boolean {
        try {
            action()
            return true
        } catch (_: ActivityNotFoundException) {
            message(noApp)
        } catch (_: SecurityException) {
            message(noAccess)
        } catch (_: IOException) {
            message(failed)
        }
        return false
    }

    choosingFor?.let { id ->
        val dismiss = { choosingFor = null }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(R.string.photo_for, photos.itemName(id))) },
            text = {
                Column {
                    val take = SheetOption(stringResource(R.string.take_photo), R.drawable.ic_action_photo) {}
                    OptionRow(take) {
                        dismiss()
                        if (!open { camera.launch(photos.cameraTarget()) }) photos.captured(false)
                    }
                    val choose = SheetOption(stringResource(R.string.choose_photo), R.drawable.ic_action_photo) {}
                    OptionRow(choose) {
                        dismiss()
                        open { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { DialogButton(stringResource(R.string.cancel), dismiss) }
        )
    }

    return remember(photos) {
        { id: String ->
            photos.select(id)
            choosingFor = id
        }
    }
}
