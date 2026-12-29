package de.myxes.listplusplus.data.settings

import de.myxes.listplusplus.testing.MemoryPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class RecentSearchesTest {
    private val preferences = MemoryPreferences()
    private val settings = SettingsRepository(preferences)

    private suspend fun search(vararg terms: String): List<String> {
        for (term in terms) settings.recordSearch(term)
        return settings.recentSearches.first()
    }

    @Test fun theLastFiveTermsAreKeptNewestFirst() = runTest {
        assertEquals(emptyList<String>(), search())
        assertEquals(
            listOf("Zelt", "Flug", "Handtuch", "Regenhülle", "Akku"),
            search("Kamera", "Akku", "Regenhülle", "Handtuch", "Flug", "Zelt")
        )
    }

    @Test fun aRepeatedTermMovesToTheTop() = runTest {
        assertEquals(listOf("AKKU", "Zelt"), search("Akku", "Zelt", "AKKU"))
    }

    @Test fun aLongerTermReplacesItsUnfinishedBeginnings() = runTest {
        assertEquals(listOf("Handtuch", "Zelt"), search("H", "Zelt", "han", "Handtuch"))
        // A shorter term is a search of its own.
        assertEquals(listOf("Hand", "Handtuch", "Zelt"), search("Hand"))
    }

    @Test fun termsAreKeptWithoutExtraSpaces() = runTest {
        assertEquals(listOf("Akku laden"), search("  Akku \n laden "))
        assertEquals(listOf("Akku laden"), search("", "   "))
    }

    @Test fun aFullDiskIsNoProblem() = runTest {
        search("Akku")
        preferences.fail = true
        assertEquals(listOf("Akku"), search("Zelt"))
    }
}
