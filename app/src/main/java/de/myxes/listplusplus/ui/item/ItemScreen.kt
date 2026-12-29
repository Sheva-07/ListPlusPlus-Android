package de.myxes.listplusplus.ui.item

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.logic.AppointmentRow
import de.myxes.listplusplus.ui.components.ConfirmDeletion
import de.myxes.listplusplus.ui.components.GradientChip
import de.myxes.listplusplus.ui.components.ListIconButton
import de.myxes.listplusplus.ui.components.styledComment
import de.myxes.listplusplus.ui.edit.EditDialog
import de.myxes.listplusplus.ui.edit.EditDialogs
import de.myxes.listplusplus.ui.edit.rememberEditDialogState
import de.myxes.listplusplus.ui.item.photos.Gallery
import de.myxes.listplusplus.ui.item.photos.PhotoViewModelApi
import de.myxes.listplusplus.ui.item.photos.StoredPhoto
import de.myxes.listplusplus.ui.item.photos.rememberAddPhoto
import de.myxes.listplusplus.ui.preview.ScreenPreview
import de.myxes.listplusplus.ui.theme.ListColors
import de.myxes.listplusplus.ui.theme.LocalClock
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun ItemScreen(
    onBack: () -> Unit,
    onEditComment: (String) -> Unit,
    onOpenTag: (String) -> Unit,
    model: ItemViewModelApi = koinViewModel(),
    photos: PhotoViewModelApi = koinViewModel()
) {
    val state = model.uiState.collectAsStateWithLifecycle().value ?: return
    val page = state.pages.getOrNull(state.selected) ?: return
    val dialogs = rememberEditDialogState()
    var editingTags by rememberSaveable { mutableStateOf<String?>(null) }
    var gallery by rememberSaveable { mutableStateOf<Int?>(null) }
    var removePhoto by rememberSaveable { mutableStateOf<String?>(null) }
    val addPhoto = rememberAddPhoto(photos)

    val pager = rememberPagerState(state.selected) { state.pages.size }
    val pages by rememberUpdatedState(state.pages)
    val scope = rememberCoroutineScope()
    // Swiping selects the entry. The first value is only the page the pager starts on.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { index ->
            pages.getOrNull(index)?.let { model.onEvent(ItemEvent.Select(it.id)) }
        }
    }
    // The list of pages can change while the same entry stays selected.
    LaunchedEffect(state.selected, state.pages.size) {
        if (!pager.isScrollInProgress && pager.currentPage != state.selected) pager.scrollToPage(state.selected)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ListIconButton(R.drawable.ic_back, stringResource(R.string.back), onBack)
            val renameHint = stringResource(R.string.rename_hint, page.name)
            // The name opens the rename sheet.
            Text(
                page.name,
                Modifier.weight(1f)
                    .clickable { dialogs.current = EditDialog.Name(isTag = false, id = page.id) }
                    .heightIn(min = 48.dp)
                    .wrapContentHeight()
                    .padding(horizontal = 8.dp)
                    .semantics { contentDescription = renameHint }
                    .testTag("itemName"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            ListIconButton(R.drawable.ic_more, stringResource(R.string.more_options), {
                dialogs.current = EditDialog.ItemOptions(page.id)
            })
        }

        TagBar(page, onOpenTag, onEdit = { editingTags = page.id })

        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), key = { state.pages.getOrNull(it)?.id ?: it }) { index ->
            val shown = state.pages.getOrNull(index) ?: return@HorizontalPager
            Page(
                shown,
                photos,
                onEditComment = { onEditComment(shown.id) },
                onAddPhoto = { addPhoto(shown.id) },
                onOpenPhotos = { gallery = it }
            )
        }

        PageNavigation(state) { index -> scope.launch { pager.animateScrollToPage(index) } }
    }

    EditDialogs(dialogs, beforeItemLeaves = onBack)

    editingTags?.let { id ->
        val tags = state.pages.firstOrNull { it.id == id }?.tags ?: return@let
        TagSheet(
            assigned = tags.mapTo(hashSetOf()) { it.id },
            all = state.tags,
            onSave = { ids, names -> model.onEvent(ItemEvent.Assign(id, ids, names)) },
            onDismiss = { editingTags = null }
        )
    }

    gallery?.let { initial ->
        if (page.photos.isEmpty()) return@let
        Gallery(
            page.photos, initial, photos,
            onRemove = {
                gallery = null
                removePhoto = it
            },
            onAdd = {
                gallery = null
                addPhoto(page.id)
            },
            onDismiss = { gallery = null }
        )
    }

    removePhoto?.let { path ->
        ConfirmDeletion(
            question = stringResource(R.string.remove_photo_question),
            detail = stringResource(R.string.remove_photo_detail),
            confirm = stringResource(R.string.remove),
            onConfirm = { model.onEvent(ItemEvent.RemovePhoto(page.id, path)) },
            onDismiss = { removePhoto = null }
        )
    }
}

/** Tags of the entry as chips. A tap opens that tag's list, "+" changes the tags. */
@Composable
private fun TagBar(page: ItemPage, onOpenTag: (String) -> Unit, onEdit: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (tag in page.tags) {
            GradientChip(
                tag.name,
                active = tag.active,
                description = stringResource(R.string.open_list, tag.name),
                onClick = { onOpenTag(tag.id) }
            )
        }
        GradientChip(
            stringResource(if (page.tags.isEmpty()) R.string.first_tag else R.string.more_tags),
            description = stringResource(R.string.tags_change),
            onClick = onEdit
        )
    }
}

@Composable
private fun Page(
    page: ItemPage,
    photos: PhotoViewModelApi,
    onEditComment: () -> Unit,
    onAddPhoto: () -> Unit,
    onOpenPhotos: (Int) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
        if (maxWidth >= 600.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.width(280.dp).verticalScroll(rememberScrollState())) {
                    Summary(page, photos, onEditComment, onAddPhoto, onOpenPhotos)
                }
                Comment(page, onEditComment, Modifier.weight(1f).fillMaxSize())
            }
        } else {
            val height = maxHeight
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Summary(page, photos, onEditComment, onAddPhoto, onOpenPhotos)
                Comment(page, onEditComment, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = height))
            }
        }
    }
}

@Composable
private fun Summary(
    page: ItemPage,
    photos: PhotoViewModelApi,
    onEditComment: () -> Unit,
    onAddPhoto: () -> Unit,
    onOpenPhotos: (Int) -> Unit
) {
    var shownPhoto by remember(page.photos) { mutableIntStateOf(0) }
    val frame = RoundedCornerShape(13.dp)
    Column {
        val description = stringResource(if (page.photos.isEmpty()) R.string.add_photo else R.string.open_photos)
        Box(
            Modifier.size(88.dp)
                .clip(frame)
                .border(1.5.dp, ListColors.Frame, frame)
                .clickable { if (page.photos.isEmpty()) onAddPhoto() else onOpenPhotos(shownPhoto) }
                .semantics { contentDescription = description }
                .padding(2.dp),
            Alignment.Center
        ) {
            if (page.photos.isEmpty()) {
                Icon(painterResource(R.drawable.ic_photo_add), null, tint = ListColors.Ink)
            } else {
                StoredPhoto(page.photos, photos, null, Modifier.fillMaxSize()) { shownPhoto = it }
            }
        }
        if (page.photos.isNotEmpty()) {
            val count = page.photos.size
            Text(
                pluralStringResource(R.plurals.photos, count, count),
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
    page.next?.let { NextAppointment(it, page.name, onEditComment) }
}

@Composable
private fun NextAppointment(upcoming: AppointmentRow, name: String, onClick: () -> Unit) {
    val frame = RoundedCornerShape(13.dp)
    Column(
        Modifier.padding(top = 14.dp).fillMaxWidth()
            .clip(frame)
            .border(1.5.dp, ListColors.Frame, frame)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            stringResource(R.string.next_appointment, distance(upcoming.slot.date)),
            style = MaterialTheme.typography.labelMedium
        )
        val time = upcoming.slot.time?.let { " · " + it.format(DateTimeFormatter.ofPattern("HH:mm")) }.orEmpty()
        Text(upcoming.slot.date.format(cardDate) + time, style = MaterialTheme.typography.titleMedium)
        val text = upcoming.entry.text
        if (text.isNotBlank() && text != name) Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

private val cardDate = DateTimeFormatter.ofPattern("EEE, d. MMMM", Locale.GERMANY)

@Composable
private fun distance(day: LocalDate): String {
    val days = ChronoUnit.DAYS.between(LocalDate.now(LocalClock.current), day).toInt()
    return when {
        days <= 0 -> stringResource(R.string.today)
        days == 1 -> stringResource(R.string.tomorrow)
        days < 14 -> pluralStringResource(R.plurals.in_days, days, days)
        days < 61 -> pluralStringResource(R.plurals.in_weeks, days / 7, days / 7)
        else -> pluralStringResource(R.plurals.in_months, days / 30, days / 30)
    }
}

/** A tap on a phone number dials it. Any other tap edits the comment. */
@Composable
private fun Comment(page: ItemPage, onEdit: () -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val frame = RoundedCornerShape(13.dp)
    Box(
        modifier.clip(frame)
            .border(1.5.dp, ListColors.Frame, frame)
            .clickable(onClick = onEdit)
            .testTag("comment")
    ) {
        val text = remember(page.comment, context) { styledComment(page.comment, context) }
        Box(Modifier.verticalScroll(rememberScrollState()).padding(14.dp)) {
            if (page.comment.isEmpty()) {
                Text(stringResource(R.string.add_comment_hint), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** "‹ previous   4 / 8   next ›" */
@Composable
private fun PageNavigation(state: ItemUiState, onSelect: (Int) -> Unit) {
    val index = state.selected
    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        @Composable
        fun Neighbour(position: Int, align: TextAlign) {
            val item = state.pages.getOrNull(position)
            val description = item?.let {
                stringResource(if (position < index) R.string.previous_entry else R.string.next_entry, it.name)
            }
            val label = when {
                item == null -> ""
                position < index -> "‹ " + item.name
                else -> item.name + " ›"
            }
            Text(
                label,
                Modifier.weight(1f)
                    .clickable(enabled = item != null) { onSelect(position) }
                    .height(48.dp)
                    .wrapContentHeight()
                    .padding(horizontal = 8.dp)
                    .semantics { if (description != null) contentDescription = description },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Neighbour(index - 1, TextAlign.Start)
        val pageDescription = stringResource(R.string.page_position, index + 1, state.pages.size)
        Text(
            "${index + 1} / ${state.pages.size}",
            Modifier.padding(horizontal = 8.dp).semantics { contentDescription = pageDescription },
            style = MaterialTheme.typography.labelMedium
        )
        Neighbour(index + 1, TextAlign.End)
    }
}

@Preview
@Composable
internal fun ItemPreview() = ScreenPreview {
    ItemScreen(onBack = {}, onEditComment = {}, onOpenTag = {})
}

/** From 600 dp on, the comment is next to the photo instead of below it. */
@Preview(widthDp = 800, heightDp = 400)
@Composable
internal fun WideItemPreview() = ItemPreview()
