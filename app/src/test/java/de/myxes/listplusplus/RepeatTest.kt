package de.myxes.listplusplus

import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.domain.Appointment
import de.myxes.listplusplus.domain.HistoryEntry
import de.myxes.listplusplus.domain.Repeat
import org.json.JSONArray
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class RepeatTest {
    private val first = Appointment(LocalDate.of(2020, 3, 14), LocalTime.of(10, 0))

    @Test fun yearlyShowsTheNextOccurrence() {
        val next = Repeat.YEARLY.next(first, LocalDateTime.of(2026, 12, 21, 12, 0))
        assertEquals(LocalDate.of(2027, 3, 14), next.date)
    }

    @Test fun anOccurrenceLaterTodayStillCounts() {
        val next = Repeat.YEARLY.next(first, LocalDateTime.of(2027, 3, 14, 9, 0))
        assertEquals(LocalDate.of(2027, 3, 14), next.date)
        val after = Repeat.YEARLY.next(first, LocalDateTime.of(2027, 3, 14, 11, 0))
        assertEquals(LocalDate.of(2028, 3, 14), after.date)
    }

    @Test fun onceStaysWhereItIs() {
        assertEquals(first, Repeat.NONE.next(first, LocalDateTime.of(2026, 1, 1, 0, 0)))
    }

    @Test fun repeatSurvivesSavingAndOldFilesStillLoad() {
        val entries = listOf(HistoryEntry("Geburtstag Oma", appointment = first, repeat = Repeat.YEARLY))
        val back = InventoryCodec.decodeHistory(InventoryCodec.encodeHistory(entries))
        assertEquals(Repeat.YEARLY, back.single().repeat)
        val old = JSONArray("""[{"type":"appointment","text":"x","date":"2026-01-02","done":false}]""")
        assertEquals(Repeat.NONE, InventoryCodec.decodeHistory(old).single().repeat)
    }
}
