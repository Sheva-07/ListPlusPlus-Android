package de.myxes.listplusplus.ui.home.board

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import de.myxes.listplusplus.ui.home.HomeEvent

/**
 * Holding a row lights up its connections. Holding an entry and then moving drags it.
 * Taps, scrolling and swiping stay with the rows: this only takes over after a long press.
 */
internal fun Modifier.boardGestures(
    board: BoardState,
    haptics: HapticFeedback,
    onDrop: (HomeEvent) -> Unit
) = pointerInput(board) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val row = board.rowAt(down.position) ?: return@awaitEachGesture
        val tap = viewConfiguration.longPressTimeoutMillis.coerceAtMost(TAP_TIMEOUT)
        // The short delay keeps plain taps from flashing.
        if (withTimeoutOrNull(tap) { awaitEnd(down) } != null) return@awaitEachGesture
        board.focus(row)
        try {
            if (withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis - tap) { awaitEnd(down) } != null) {
                return@awaitEachGesture
            }
            if (!row.isTag) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                // Consumed, so that neither a click nor a scroll follows the long press.
                event.changes.forEach { it.consume() }
                if (change == null) break
                if (!change.pressed) {
                    board.finishDrag(commit = true)?.let(onDrop)
                    break
                }
                if (board.drag != null) board.dragTo(change.position)
                else if (!row.isTag && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    if (board.startDrag(row.id, down.position)) board.dragTo(change.position)
                }
            }
        } finally {
            board.finishDrag(commit = false)
            if (board.drag == null) board.focus(null)
        }
    }
}

private const val TAP_TIMEOUT = 100L

/** Returns once the finger is lifted or has moved, which means this is not a long press. */
private suspend fun AwaitPointerEventScope.awaitEnd(down: PointerInputChange) {
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
        if (change == null || !change.pressed) return
        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return
    }
}
