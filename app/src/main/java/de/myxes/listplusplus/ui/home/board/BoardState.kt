package de.myxes.listplusplus.ui.home.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import de.myxes.listplusplus.domain.model.EntrySummary
import de.myxes.listplusplus.ui.home.HomeEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A row of one of the two columns. */
data class RowRef(val isTag: Boolean, val id: String)

/** An entry that is being dragged. [grab] is where on the row the finger took hold. */
@Stable
class Drag(
    val itemId: String,
    val name: String,
    start: Offset,
    private val grab: Offset,
    val width: Float,
    val height: Float
) {
    /**
     * Where the finger is. It changes with every touch event, so it is only read while placing
     * and drawing. Read in a composable, it would recompose the whole board each time.
     */
    var pointer by mutableStateOf(start)

    /** Where the dragged card is shown. */
    val topLeft get() = pointer - grab
}

/** A column that scrolls because the dragged entry is held above (-1) or below (1) it. */
data class EdgeScroll(val list: LazyListState, val direction: Int)

/**
 * What the board shows on top of the inventory state: the row whose connections are lit up
 * and the entry being dragged. None of it changes the inventory before the drop.
 */
@Stable
class BoardState(
    val tagList: LazyListState,
    val entryList: LazyListState,
    private val scope: CoroutineScope
) {
    /** Bounds of the two scrolling lists inside the board. */
    var tagBounds by mutableStateOf(Rect.Zero)
    var entryBounds by mutableStateOf(Rect.Zero)

    var focused by mutableStateOf<RowRef?>(null)
        private set

    /**
     * The last focused row, still drawn while the highlight fades out. It has to be snapshot state:
     * the lines are redrawn only for changes to state that the previous drawing has read.
     */
    var shownFocus by mutableStateOf<RowRef?>(null)
        private set
    val focusLevel = Animatable(0f)
    private var fade: Job? = null
    private var release: Job? = null

    var drag by mutableStateOf<Drag?>(null)
        private set
    /** The order of the entries while dragging, with the gap where the dragged one would go. */
    var preview by mutableStateOf<List<EntrySummary>?>(null)
        private set
    var hoveredTag by mutableStateOf<String?>(null)
        private set
    private var original = emptyList<EntrySummary>()

    /** The entries currently displayed, set by the screen. */
    var entries = emptyList<EntrySummary>()

    fun focus(row: RowRef?) {
        release?.cancel()
        focused = row
        if (row != null) shownFocus = row
        fade?.cancel()
        fade = scope.launch {
            focusLevel.animateTo(if (row == null) 0f else 1f, tween(if (row == null) 240 else 140))
            if (row == null) shownFocus = null
        }
    }

    /** Briefly highlight [row], e.g. right after it was created or pinned. */
    fun pulse(row: RowRef) {
        focus(row)
        release = scope.launch {
            delay(1800)
            release = null
            focus(null)
        }
    }

    /** Rows are fully shown as long as their text is inside the list. */
    fun rowAt(position: Offset): RowRef? {
        hit(tagList, tagBounds, position)?.let { return RowRef(true, it) }
        hit(entryList, entryBounds, position)?.let { return RowRef(false, it) }
        return null
    }

    private fun hit(list: LazyListState, bounds: Rect, position: Offset): String? {
        if (!bounds.contains(position)) return null
        val y = position.y - bounds.top
        return list.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }?.key as? String
    }

    fun startDrag(itemId: String, at: Offset): Boolean {
        val info = entryList.layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemId } ?: return false
        val entry = entries.firstOrNull { it.id == itemId } ?: return false
        original = entries
        preview = entries
        drag = Drag(
            itemId, entry.name, start = at,
            grab = Offset(at.x - entryBounds.left, at.y - entryBounds.top - info.offset),
            width = entryBounds.width, height = info.size.toFloat()
        )
        if (focused != RowRef(false, itemId)) focus(RowRef(false, itemId))
        return true
    }

    fun dragTo(pointer: Offset) {
        drag?.pointer = pointer
        updateTarget()
    }

    /** Set while the finger is above or below of the column it is in. */
    val edgeScroll: EdgeScroll?
        get() {
            val pointer = drag?.pointer ?: return null
            val overTags = pointer.x < tagBounds.right
            val bounds = if (overTags) tagBounds else entryBounds
            val direction = when {
                pointer.y < bounds.top -> -1
                pointer.y > bounds.bottom -> 1
                else -> return null
            }
            return EdgeScroll(if (overTags) tagList else entryList, direction)
        }

    /** Finds out what a drop would do now. Also needed when a list scrolled under a resting finger. */
    fun updateTarget() {
        val order = preview ?: return
        val drag = drag ?: return
        val id = drag.itemId
        val pointer = drag.pointer
        val overEntries = pointer.x >= entryBounds.left && pointer.x <= entryBounds.right
        hoveredTag = if (overEntries) null else hit(tagList, tagBounds, pointer)
        if (!overEntries) {
            // Outside of its column the entry returns to where it was.
            move(order, order.indexOfFirst { it.id == id }, original.indexOfFirst { it.id == id })
            return
        }
        val gap = order.indexOfFirst { it.id == id }
        val y = pointer.y - entryBounds.top
        var target = gap
        for (info in entryList.layoutInfo.visibleItemsInfo) {
            val middle = info.offset + info.size / 2f
            if (info.index > gap && y >= middle) target = maxOf(target, info.index)
            if (info.index < gap && y <= middle) target = minOf(target, info.index)
        }
        move(order, gap, target)
    }

    private fun move(order: List<EntrySummary>, from: Int, to: Int) {
        if (from == to || from !in order.indices || to !in order.indices) return
        // The list otherwise follows a moved first row and scrolls.
        val first = entryList.firstVisibleItemIndex
        if (first in minOf(from, to)..maxOf(from, to)) {
            entryList.requestScrollToItem(first, entryList.firstVisibleItemScrollOffset)
        }
        preview = order.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Ends the drag and returns the change to make, if any. */
    fun finishDrag(commit: Boolean): HomeEvent? {
        val drag = drag ?: return null
        val order = preview.orEmpty()
        val tag = hoveredTag
        val index = order.indexOfFirst { it.id == drag.itemId }
        val target = original.getOrNull(index)?.id
        this.drag = null
        preview = null
        hoveredTag = null
        focus(null)
        return when {
            !commit -> null
            tag != null -> HomeEvent.AddTagToItem(drag.itemId, tag)
            target != null && target != drag.itemId -> HomeEvent.MoveItem(drag.itemId, target)
            else -> null
        }
    }
}
