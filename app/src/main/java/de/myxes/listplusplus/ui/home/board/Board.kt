package de.myxes.listplusplus.ui.home.board

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import de.myxes.listplusplus.R
import de.myxes.listplusplus.domain.model.ListState
import de.myxes.listplusplus.ui.components.DialogButton
import de.myxes.listplusplus.ui.edit.EditDialog
import de.myxes.listplusplus.ui.edit.EditDialogState
import de.myxes.listplusplus.ui.home.HomeEvent
import de.myxes.listplusplus.ui.theme.ListColors
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

private val RowMargin = 2.dp
private val Frame = 1.5.dp
/** Per second, while a dragged entry is held outside of a column. */
private val ScrollSpeed = 280.dp

/** The tag column, the entry column and the lines between them. */
@Composable
internal fun Board(
    state: ListState,
    board: BoardState,
    openSwipes: OpenSwipes,
    showConnections: Boolean,
    onEvent: (HomeEvent) -> Unit,
    onOpenItem: (String) -> Unit,
    onPin: (String) -> Unit,
    dialogs: EditDialogState,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val currentOnEvent by rememberUpdatedState(onEvent)
    SideEffect { board.entries = state.items }
    val entries = board.preview ?: state.items
    val hasTags = state.tags.isNotEmpty()
    val hasEntries = state.items.isNotEmpty()
    val origin = remember { BoardOrigin() }
    val lineColors = rememberLineColors()
    val colors = remember(state.allTags) { lineColors.of(state.allTags) }
    AutoScroll(board)

    BoxWithConstraints(
        modifier.fillMaxSize()
            .onPlaced { origin.board = it }
            .boardGestures(board, haptics) { currentOnEvent(it) }
            .testTag("board")
    ) {
        val leftWidth = maxWidth * .41f
        val rightWidth = maxWidth * .45f
        // Only whole rows: leftover pixels are shared across one screen of rows.
        val space = maxHeight - 4.dp - Frame * 2
        val rows = (space / 56.dp).roundToInt().coerceAtMost((space / 52.dp).toInt())
        fun rowHeight(count: Int): Dp = if (rows > 0 && count >= rows) space / rows else 56.dp

        if (showConnections && hasTags && hasEntries) {
            ConnectionLines(board, state.tags, state.items, colors, Modifier.fillMaxSize())
        }

        val tagColumn = Modifier.padding(start = 12.dp, top = 4.dp).width(leftWidth)
        val entryColumn = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 4.dp).width(rightWidth)
        val tagsLabel = stringResource(R.string.tag_column)
        val entriesLabel = stringResource(R.string.entry_column)

        if (hasTags) {
            ColumnFrame(tagColumn) {
                LazyColumn(
                    state = board.tagList,
                    flingBehavior = rememberSnapFlingBehavior(board.tagList, SnapPosition.Start),
                    modifier = Modifier.heightIn(max = space)
                        .onGloballyPositioned { board.tagBounds = origin.boundsOf(it) }
                        .testTag("tagList").semantics { contentDescription = tagsLabel }
                ) {
                    items(state.tags, key = { it.id }) { tag ->
                        val row = RowRef(true, tag.id)
                        val focus = board.focused
                        val hovered = board.hoveredTag == tag.id
                        val linked = focus != null && !focus.isTag && focus.id in tag.itemIds
                        BoardRow(
                            name = tag.name,
                            count = tag.count,
                            height = rowHeight(state.tags.size),
                            selected = focus == row,
                            linked = linked || hovered || (tag.pinned && focus == null),
                            // The tag under the dragged entry lights up like the ones already connected.
                            dimmed = focus != null && focus != row && !linked && !hovered,
                            open = row in openSwipes,
                            onOpenChange = { openSwipes[row] = it },
                            onClick = { onEvent(HomeEvent.ToggleTag(tag.id)) },
                            onRename = { dialogs.current = EditDialog.Name(isTag = true, id = tag.id) },
                            onDelete = { dialogs.current = EditDialog.RemoveTag(tag.id) },
                            modifier = Modifier.scale(dropScale(hovered))
                        )
                    }
                }
            }
        } else {
            EmptyLabel(stringResource(R.string.empty_tags), tagColumn)
        }

        if (hasEntries) {
            ColumnFrame(entryColumn) {
                LazyColumn(
                    state = board.entryList,
                    flingBehavior = rememberSnapFlingBehavior(board.entryList, SnapPosition.Start),
                    modifier = Modifier.heightIn(max = space)
                        .onGloballyPositioned { board.entryBounds = origin.boundsOf(it) }
                        .testTag("entryList").semantics { contentDescription = entriesLabel }
                ) {
                    items(entries, key = { it.id }) { entry ->
                        val row = RowRef(false, entry.id)
                        val focus = board.focused
                        val linked = focus != null && focus.isTag &&
                            state.allTags.any { it.id == focus.id && entry.id in it.itemIds }
                        BoardRow(
                            name = entry.name,
                            count = null,
                            height = rowHeight(entries.size),
                            selected = focus == row,
                            linked = linked,
                            dimmed = focus != null && focus != row && !linked,
                            open = row in openSwipes,
                            onOpenChange = { openSwipes[row] = it },
                            onClick = { onOpenItem(entry.id) },
                            onRename = { dialogs.current = EditDialog.Name(isTag = false, id = entry.id) },
                            onDelete = { dialogs.current = EditDialog.RemoveItem(entry.id) },
                            modifier = Modifier
                                .animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = tween(145))
                                .alpha(if (board.drag?.itemId == entry.id) 0f else 1f)
                        )
                    }
                }
            }
        } else {
            // An empty filter explains itself and offers a way out instead of two blank columns.
            val newest = state.activeTags.lastOrNull()
            Column(entryColumn, horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyLabel(
                    when {
                        newest == null -> stringResource(R.string.empty_entries)
                        newest.itemIds.isEmpty() -> stringResource(R.string.empty_tag, newest.name)
                        else -> stringResource(R.string.empty_intersection)
                    }
                )
                if (newest != null) {
                    DialogButton(stringResource(R.string.empty_assign), { onPin(newest.id) }, primary = true)
                }
            }
        }

        DragGhost(board)
    }
}

@Composable
private fun ColumnFrame(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Box(modifier.border(Frame, ListColors.Frame, shape).padding(vertical = Frame).clip(RoundedCornerShape(11.5.dp))) {
        content()
    }
}

@Composable
private fun EmptyLabel(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 10.dp), Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun dropScale(hovered: Boolean): Float {
    val scale by animateFloatAsState(if (hovered) .93f else 1f, tween(120), label = "drop")
    return scale
}

@Composable
private fun BoardRow(
    name: String,
    count: Int?,
    height: Dp,
    selected: Boolean,
    linked: Boolean,
    dimmed: Boolean,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val content = if (selected) ListColors.OnBlue else ListColors.Ink
    SwipeRow(
        open = open,
        onOpenChange = onOpenChange,
        rename = SwipeAction(R.drawable.ic_swipe_rename, stringResource(R.string.rename_named, name), onRename),
        delete = SwipeAction(R.drawable.ic_swipe_delete, stringResource(R.string.delete_named, name), onDelete),
        modifier = modifier.fillMaxWidth().height(height).alpha(if (dimmed) .42f else 1f)
            .padding(horizontal = 5.dp, vertical = RowMargin)
    ) { revealed ->
        Row(
            Modifier.fillMaxSize()
                .clip(shape)
                .background(
                    when {
                        selected -> ListColors.Blue
                        linked -> ListColors.RowHighlight
                        else -> ListColors.Surface
                    }
                )
                .then(
                    if (selected || linked) Modifier.border(2.dp, ListColors.Frame, shape)
                    else Modifier.border(1.dp, ListColors.QuietOutline, shape)
                )
                // A tap on an open row only closes it.
                .clickable { if (open) onOpenChange(false) else onClick() }
                .padding(start = 12.dp, end = revealed),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                name,
                Modifier.weight(1f),
                color = content,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count != null && revealed == 0.dp) {
                Text(
                    count.toString(),
                    Modifier.padding(start = 4.dp, end = 10.dp),
                    color = content,
                    style = MaterialTheme.typography.labelMedium
                )
            } else if (revealed == 0.dp) {
                Box(Modifier.width(12.dp))
            }
        }
    }
}

/** The dragged entry under the finger. */
@Composable
private fun DragGhost(board: BoardState) {
    val drag = board.drag ?: return
    val density = LocalDensity.current
    Box(
        Modifier
            .offset { drag.topLeft.round() }
            .size(with(density) { drag.width.toDp() }, with(density) { drag.height.toDp() })
            .padding(horizontal = 5.dp, vertical = RowMargin)
            .alpha(.9f)
            .shadow(6.dp, RoundedCornerShape(8.dp))
            .background(ListColors.RowHighlight)
            .border(2.dp, ListColors.Frame, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp),
        Alignment.CenterStart
    ) {
        Text(drag.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Holding an entry above or below a column scrolls it. */
@Composable
private fun AutoScroll(board: BoardState) {
    val drag = board.drag ?: return
    val speed = with(LocalDensity.current) { ScrollSpeed.toPx() }
    LaunchedEffect(drag, speed) {
        snapshotFlow { board.edgeScroll }.collectLatest { edge ->
            if (edge == null) return@collectLatest
            var last = withFrameNanos { it }
            do {
                val now = withFrameNanos { it }
                val distance = edge.direction * speed * (now - last) / 1_000_000_000f
                last = now
                val scrolled = edge.list.scrollBy(distance)
                board.updateTarget()
            } while (scrolled != 0f || distance == 0f)
        }
    }
}

/** The coordinates of the board, so that the lists can report where they are inside it. */
private class BoardOrigin {
    var board: LayoutCoordinates? = null
    fun boundsOf(child: LayoutCoordinates): Rect = board?.localBoundingBoxOf(child, clipBounds = false) ?: Rect.Zero
}
