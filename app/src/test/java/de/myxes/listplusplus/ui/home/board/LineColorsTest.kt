package de.myxes.listplusplus.ui.home.board

import de.myxes.listplusplus.domain.model.TagSummary
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LineColorsTest {
    private val colors = LineColors()

    private fun tags(vararg ids: String) = ids.map { TagSummary(it, name = it, itemIds = emptySet()) }

    @Test fun tagsKeepTheirColorWhenOthersAreDeletedOrTheOrderChanges() {
        assertEquals(mapOf("a" to 0, "b" to 1, "c" to 2), colors.of(tags("a", "b", "c")))
        assertEquals(mapOf("c" to 2, "b" to 1), colors.of(tags("c", "b")))
        assertEquals(mapOf("b" to 1, "c" to 2, "d" to 3), colors.of(tags("b", "c", "d")))
    }

    @Test fun colorsSurviveARotation() {
        colors.of(tags("a", "b", "c"))
        val restored = LineColors(colors.tagIds)
        assertEquals(mapOf("c" to 2, "d" to 3), restored.of(tags("c", "d")))
    }
}
