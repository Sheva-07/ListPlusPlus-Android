package de.myxes.listplusplus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.tools.screenshot.PreviewTest
import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.ui.item.ItemPreview
import de.myxes.listplusplus.ui.item.ItemScreen
import de.myxes.listplusplus.ui.item.ItemViewModelApi
import de.myxes.listplusplus.ui.item.TagSheet
import de.myxes.listplusplus.ui.item.WideItemPreview
import de.myxes.listplusplus.ui.item.photos.Gallery
import de.myxes.listplusplus.ui.item.photos.rememberAddPhoto
import de.myxes.listplusplus.ui.preview.PREVIEW_ENTRY
import de.myxes.listplusplus.ui.preview.PreviewItemViewModel
import de.myxes.listplusplus.ui.preview.ScreenPreview
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

private val photos = listOf("1.jpg", "2.jpg")

@PreviewTest
@Phone
@Composable
fun Item() = ItemPreview()

@PreviewTest
@Preview(widthDp = 800, heightDp = 400, locale = "de")
@Composable
fun ItemWide() = WideItemPreview()

@PreviewTest
@Phone
@Composable
fun ItemWithPhotos() = ScreenPreview(
    module { viewModel<ItemViewModelApi> { PreviewItemViewModel(get(), photos = photos) } }
) { ItemAlone() }

@PreviewTest
@Phone
@Composable
fun ItemWithoutComment() = ScreenPreview(
    module { viewModel<ItemViewModelApi> { PreviewItemViewModel(get(), selected = "Hemd") } }
) { ItemAlone() }

@PreviewTest
@Phone
@Composable
fun ItemTags() = ScreenPreview { Tags() }

@PreviewTest
@Phone
@Composable
fun ItemTagSearch() = ScreenPreview { Tags(initialQuery = "Fi") }

@PreviewTest
@Phone
@Composable
fun ItemAddPhoto() = ScreenPreview {
    ItemAlone()
    val add = rememberAddPhoto(koinViewModel())
    val id = koinInject<InventoryRepository>().entryNamed(PREVIEW_ENTRY)
    LaunchedEffect(Unit) { add(id) }
}

@PreviewTest
@Phone
@Composable
fun ItemGallery() = ScreenPreview {
    Gallery(photos, initial = 0, koinViewModel(), onRemove = {}, onAdd = {}, onDismiss = {})
}

@Composable
private fun ItemAlone() = ItemScreen(onBack = {}, onEditComment = {}, onOpenTag = {})

@Composable
private fun Tags(initialQuery: String? = null) {
    val state = koinViewModel<ItemViewModelApi>().uiState.collectAsStateWithLifecycle().value ?: return
    val assigned = state.pages[state.selected].tags.mapTo(hashSetOf()) { it.id }
    TagSheet(assigned, state.tags, onSave = { _, _ -> }, onDismiss = {}, initialQuery = initialQuery)
}
