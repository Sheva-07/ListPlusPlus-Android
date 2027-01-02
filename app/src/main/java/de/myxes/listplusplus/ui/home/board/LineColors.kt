package de.myxes.listplusplus.ui.home.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import de.myxes.listplusplus.domain.model.TagSummary

/**
 * The line color of every tag, as a position in the palette. A tag keeps its color while the app
 * is open, also when the order of the tags changes or others are deleted.
 */
internal class LineColors(known: List<String> = emptyList()) {
    private val positions = LinkedHashMap<String, Int>()

    init {
        known.forEach(::position)
    }

    /** The tags in the order in which they got their colors. */
    val tagIds get() = positions.keys.toList()

    /** Tags that are not known yet get the next colors. */
    fun of(tags: List<TagSummary>): Map<String, Int> = tags.associate { it.id to position(it.id) }

    private fun position(tagId: String) = positions.getOrPut(tagId) { positions.size }
}

/** Survives a rotation and the way to another screen and back. */
@Composable
internal fun rememberLineColors() = rememberSaveable(
    saver = listSaver(save = { it.tagIds }, restore = { LineColors(it) })
) { LineColors() }
