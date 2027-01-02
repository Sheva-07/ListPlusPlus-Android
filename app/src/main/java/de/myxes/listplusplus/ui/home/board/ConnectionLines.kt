package de.myxes.listplusplus.ui.home.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.myxes.listplusplus.domain.model.EntrySummary
import de.myxes.listplusplus.domain.model.TagSummary
import de.myxes.listplusplus.ui.theme.ListColors

private const val THIN = 1.15f

/** A row that is currently readable, in board coordinates. [x] is where its lines end, if not at its column. */
private class Visible(val index: Int, val id: String, val center: Float, val x: Float? = null)

private fun rows(list: LazyListState, bounds: Rect, textHalf: Float): List<Visible> =
    list.layoutInfo.visibleItemsInfo.mapNotNull { info ->
        val center = info.offset + info.size / 2f
        // Lines only connect rows whose text is fully inside the column.
        if (center - textHalf < 0f || center + textHalf > bounds.height) null
        else Visible(info.index, info.key as String, bounds.top + center)
    }

/** The curves between the tag column and the entry column. [colors] are positions in the palette by tag ID. */
@Composable
internal fun ConnectionLines(
    board: BoardState,
    tags: List<TagSummary>,
    entries: List<EntrySummary>,
    colors: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val byId = remember(tags) { tags.associateBy { it.id } }
    Canvas(modifier) {
        val left = board.tagBounds
        val right = board.entryBounds
        if (left.isEmpty || right.isEmpty) return@Canvas
        Lines(this, measurer, board, tags, byId, board.preview ?: entries, colors).draw(left, right)
    }
}

private class Lines(
    private val scope: DrawScope,
    private val measurer: TextMeasurer,
    private val board: BoardState,
    private val tags: List<TagSummary>,
    private val byId: Map<String, TagSummary>,
    private val entries: List<EntrySummary>,
    private val colors: Map<String, Int>
) {
    private val density = scope.density

    fun draw(left: Rect, right: Rect) = with(scope) {
        val top = maxOf(left.top, right.top)
        val bottom = maxOf(left.bottom, right.bottom)
        clipRect(left.right, top, right.left, bottom) {
            val tagRows = rows(board.tagList, left, 9f * density)
            val x1 = left.right + 2.6f * density
            val x2 = right.left - 2.6f * density
            // The lines of the dragged entry follow the ghost. It keeps the place of its gap in the
            // order, so that the lines do not swap their starting points when the drag begins.
            val resting = rows(board.entryList, right, 9f * density).filter { it.id != board.drag?.itemId }
            val entryRows = (resting + listOfNotNull(ghost(right, x1, x2))).sortedBy { it.index }
            val bend = (x2 - x1) * .36f
            val focus = board.shownFocus
            val strength = if (focus == null) 0f else board.focusLevel.value

            val targets = tagRows.map { row ->
                val tag = byId[row.id]
                entryRows.indices.filter { tag != null && entryRows[it].id in tag.itemIds }
            }
            val incoming = IntArray(entryRows.size)
            val slots = targets.map { list -> list.map { incoming[it]++ } }
            val connected = incoming.copyOf()

            // Dimmed lines first, the focused ones on top of them.
            for (pass in 0..1) tagRows.forEachIndexed { i, start ->
                val tag = byId[start.id] ?: return@forEachIndexed
                targets[i].forEachIndexed { k, j ->
                    val end = entryRows[j]
                    val hit = focus != null && focus.id == (if (focus.isTag) start.id else end.id)
                    if (hit != (pass == 1)) return@forEachIndexed
                    val y1 = endpoint(left, start, k, targets[i].size)
                    val y2 = endpoint(right, end, slots[i][k], incoming[j])
                    val x = end.x ?: x2
                    val alpha = (if (hit) 211 + 44 * strength else 211 - 181 * strength) / 255f
                    val color = color(tag).copy(alpha = alpha)
                    // Once the ghost covers the tags, its lines bow out into the space between the columns.
                    val endBend = bend * (2f * (x - x1) / (x2 - x1) - 1f)
                    curve(x1, y1, x, y2, bend, color, THIN + if (hit) 1.4f * strength else 0f, endBend = endBend)
                    val radius = (1.95f + if (hit) 1.2f * strength else 0f) * density
                    drawCircle(color, radius, Offset(x1, y1))
                    drawCircle(color, radius, Offset(x, y2))
                }
            }

            drawPreview(left, right, tagRows, x1, x2, bend)
            drawStubs(left, right, tagRows, entryRows, targets, connected, x1, x2, strength, top, bottom)
            if (focus != null && strength > 0f) drawHidden(left, right, tagRows, entryRows, focus, strength, x1, x2, top, bottom)
        }
    }

    /** The dragged entry as a row at the left edge of its ghost, kept between the columns. */
    private fun ghost(right: Rect, x1: Float, x2: Float): Visible? {
        val drag = board.drag ?: return null
        val inset = 9f * density
        if (x2 <= x1 || right.height <= 2f * inset) return null
        val center = drag.topLeft.y + drag.height / 2f
        return Visible(
            index = entries.indexOfFirst { it.id == drag.itemId },
            id = drag.itemId,
            center = center.coerceIn(right.top + inset, right.bottom - inset),
            x = (drag.topLeft.x + 5f * density).coerceIn(x1, x2)
        )
    }

    private fun color(tag: TagSummary) = ListColors.line(colors.getValue(tag.id))

    private fun endpoint(bounds: Rect, row: Visible, index: Int = 0, count: Int = 1): Float {
        val room = minOf(row.center - bounds.top, bounds.bottom - row.center) - 3.2f * density
        val span = minOf(39f * density, 2f * room.coerceAtLeast(0f))
        val spacing = if (count > 1) minOf(9f * density, span / (count - 1)) else 0f
        return row.center + (index - (count - 1) * .5f) * spacing
    }

    private fun DrawScope.curve(
        x1: Float, y1: Float, x2: Float, y2: Float, bend: Float,
        color: Color, width: Float, effect: PathEffect? = null, endBend: Float = bend
    ) {
        val path = Path().apply {
            moveTo(x1, y1)
            cubicTo(x1 + bend, y1, x2 - endBend, y2, x2, y2)
        }
        drawPath(path, color, style = Stroke(width * density, pathEffect = effect))
    }

    private fun dash() = PathEffect.dashPathEffect(floatArrayOf(5f * density, 4f * density))

    /** While an entry hovers over a tag, a dashed line shows the connection a drop would add. */
    private fun DrawScope.drawPreview(left: Rect, right: Rect, tagRows: List<Visible>, x1: Float, x2: Float, bend: Float) {
        val tag = byId[board.hoveredTag] ?: return
        val id = board.drag?.itemId ?: return
        if (id in tag.itemIds) return
        val start = tagRows.firstOrNull { it.id == tag.id } ?: return
        val end = rows(board.entryList, right, 9f * density).firstOrNull { it.id == id } ?: return
        val y1 = endpoint(left, start)
        val y2 = endpoint(right, end)
        curve(x1, y1, x2, y2, bend, color(tag), 2.4f, dash())
        drawCircle(color(tag), 3.2f * density, Offset(x1, y1))
        drawCircle(color(tag), 3.2f * density, Offset(x2, y2))
    }

    /**
     * A row whose connections all lie off screen would show no line at all. It gets a dot with a
     * small chevron above or below, towards the hidden partners.
     */
    private fun DrawScope.drawStubs(
        left: Rect, right: Rect, tagRows: List<Visible>, entryRows: List<Visible>,
        targets: List<List<Int>>, incoming: IntArray,
        x1: Float, x2: Float, focusLevel: Float, top: Float, bottom: Float
    ) {
        val dim = 1f - .6f * focusLevel
        val gap = 8f * density
        val arm = 3.4f * density
        // The gap of the dragged entry may lie outside of the visible rows.
        val firstEntry = entryRows.firstOrNull { it.x == null }?.index ?: return
        val firstTag = tagRows.firstOrNull()?.index ?: return

        fun stub(color: Color, x: Float, y: Float, direction: Float, up: Boolean, down: Boolean) {
            for ((on, sign) in listOf(up to -1f, down to 1f)) {
                if (!on) continue
                // A little away from the column, so that the chevron is not cut off at its edge.
                val cx = x + direction * density
                // Keep it inside the drawing area, also for the first and last row.
                val tip = (y + sign * (gap + arm)).coerceIn(top + density, bottom - density)
                val faded = color.copy(alpha = 200 * dim / 255f)
                val head = Path().apply {
                    moveTo(cx - arm, tip - sign * arm)
                    lineTo(cx, tip)
                    lineTo(cx + arm, tip - sign * arm)
                }
                drawPath(head, faded, style = Stroke(1.5f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(faded, 1.95f * density, Offset(x, y))
            }
        }

        tagRows.forEachIndexed { i, row ->
            if (targets[i].isNotEmpty()) return@forEachIndexed
            val tag = byId[row.id] ?: return@forEachIndexed
            val hidden = entries.indices.filter { entries[it].id in tag.itemIds }
            if (hidden.isEmpty()) return@forEachIndexed
            stub(color(tag), x1, endpoint(left, row), 1f, hidden.any { it < firstEntry }, hidden.any { it >= firstEntry })
        }
        entryRows.forEachIndexed { j, row ->
            if (incoming[j] > 0) return@forEachIndexed
            val hidden = tags.indices.filter { row.id in tags[it].itemIds }
            if (hidden.isEmpty()) return@forEachIndexed
            stub(color(tags[hidden.first()]), row.x ?: x2, endpoint(right, row), -1f,
                hidden.any { it < firstTag }, hidden.any { it >= firstTag })
        }
    }

    /** While a row is held, connections to rows scrolled out of view end in a count, e.g. „↓ 13“. */
    private fun DrawScope.drawHidden(
        left: Rect, right: Rect, tagRows: List<Visible>, entryRows: List<Visible>,
        focus: RowRef, strength: Float, x1: Float, x2: Float, top: Float, bottom: Float
    ) {
        val anchor = (if (focus.isTag) tagRows else entryRows).firstOrNull { it.id == focus.id } ?: return
        val shown = (if (focus.isTag) entryRows else tagRows)
        val first = shown.firstOrNull()?.index ?: -1
        val shownIds = shown.mapTo(hashSetOf()) { it.id }
        val linked = if (focus.isTag) {
            val ids = byId[focus.id]?.itemIds.orEmpty()
            entries.indices.filter { entries[it].id in ids && entries[it].id !in shownIds }
        } else {
            tags.indices.filter { focus.id in tags[it].itemIds && tags[it].id !in shownIds }
        }
        if (linked.isEmpty()) return
        val above = linked.count { first >= 0 && it < first }
        val below = linked.size - above
        val neutral = ListColors.Ink
        val color = (byId[focus.id]?.takeIf { focus.isTag }?.let(::color) ?: neutral).copy(alpha = strength)
        val x = if (focus.isTag) x1 else anchor.x ?: x2
        val y = anchor.center
        val middle = (left.right + right.left) / 2f
        val height = 18f * density
        for ((count, up) in listOf(above to true, below to false)) {
            if (count == 0) continue
            val text = measurer.measure(
                (if (up) "↑ " else "↓ ") + count,
                TextStyle(Color.White.copy(alpha = strength), 11.sp, FontWeight.Bold)
            )
            val width = maxOf(text.size.width + 10.dp.toPx(), height)
            val centre = if (up) top + 6f * density + height / 2f else bottom - 6f * density - height / 2f
            val edge = if (up) centre + height / 2f else centre - height / 2f
            val path = Path().apply {
                moveTo(x, y)
                cubicTo(x + (middle - x) * .2f, y + (edge - y) * .6f, middle, y + (edge - y) * .5f, middle, edge)
            }
            drawPath(path, color, style = Stroke((THIN + 1.4f) * density))
            drawCircle(color, 3.15f * density, Offset(x, y))
            drawRoundRect(color, Offset(middle - width / 2f, centre - height / 2f), Size(width, height), CornerRadius(height / 2f))
            drawText(text, topLeft = Offset(middle - text.size.width / 2f, centre - text.size.height / 2f))
        }
    }
}
