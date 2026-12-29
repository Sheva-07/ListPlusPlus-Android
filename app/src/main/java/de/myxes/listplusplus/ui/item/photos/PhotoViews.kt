package de.myxes.listplusplus.ui.item.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import de.myxes.listplusplus.R
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.theme.ListColors
import java.io.File

/** Shows the first photo of [paths] that can be decoded and reports which one that is. */
@Composable
fun StoredPhoto(
    paths: List<String>,
    photos: PhotoViewModelApi,
    description: String?,
    modifier: Modifier = Modifier,
    onShown: (Int) -> Unit = {}
) {
    var files by remember(paths) { mutableStateOf<List<IndexedValue<File>>?>(null) }
    var attempt by remember(paths) { mutableIntStateOf(0) }
    LaunchedEffect(paths) { files = photos.readable(paths) }

    val candidates = files ?: return Box(modifier)
    val current = candidates.getOrNull(attempt)
    AsyncImage(
        model = current?.value ?: R.drawable.no_picture,
        contentDescription = description,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        fallback = painterResource(R.drawable.no_picture),
        // A missing or corrupt entry must not hide later photos.
        onError = { attempt++ },
        onSuccess = { current?.let { onShown(it.index) } }
    )
}

/** All photos of one entry on a full screen, to swipe through and zoom. */
@Composable
fun Gallery(
    paths: List<String>,
    initial: Int,
    photos: PhotoViewModelApi,
    onRemove: (path: String) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initial.coerceIn(0, paths.lastIndex)) { paths.size }
        Column(Modifier.fillMaxSize().background(ListColors.Surface).safeDrawingPadding()) {
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                ZoomablePhoto(paths[page], photos)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DialogButton(stringResource(R.string.remove), { onRemove(paths[pager.currentPage]) }, danger = true)
                Box(Modifier.weight(1f))
                DialogButton(stringResource(R.string.more_photos), onAdd, primary = true)
                DialogButton(stringResource(R.string.close), onDismiss)
            }
        }
    }
}

@Composable
private fun ZoomablePhoto(path: String, photos: PhotoViewModelApi) {
    var scale by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    val paths = remember(path) { listOf(path) }
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    // One finger on an unzoomed photo stays with the pager.
                    if (scale > 1f || event.changes.size > 1) {
                        scale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                        val maxX = size.width * (scale - 1f) / 2f
                        val maxY = size.height * (scale - 1f) / 2f
                        val moved = shift + event.calculatePan() * scale
                        shift = Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
            }
        }
    ) {
        StoredPhoto(
            paths, photos, null,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = shift.x
                translationY = shift.y
            }
        )
    }
}
