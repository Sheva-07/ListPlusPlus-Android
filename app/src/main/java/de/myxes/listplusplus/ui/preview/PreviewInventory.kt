package de.myxes.listplusplus.ui.preview

import de.myxes.listplusplus.data.inventory.InventoryRepository
import de.myxes.listplusplus.data.inventory.InventoryStorage
import de.myxes.listplusplus.data.inventory.SaveQueue
import de.myxes.listplusplus.domain.model.Appointment
import de.myxes.listplusplus.domain.model.HistoryEntry
import de.myxes.listplusplus.domain.model.Inventory
import de.myxes.listplusplus.domain.model.Repeat
import de.myxes.listplusplus.domain.model.Tag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** The entry that the previews of a single entry show. */
internal const val PREVIEW_ENTRY = "Zahnarzt"

/** The previews always show Monday, 12 October 2026, at ten. Otherwise the screenshot tests would fail the next day. */
internal val PreviewClock: Clock = Clock.fixed(Instant.parse("2026-10-12T10:00:00Z"), ZoneOffset.UTC)

/** An inventory of invented data that is never written anywhere, optionally filtered by the tag called [filter]. */
internal fun previewInventory(filter: String? = null): InventoryRepository =
    repository(inventedInventory()).apply {
        current.tags.firstOrNull { it.name == filter }?.let { select(it.id) }
    }

/** What a new user sees. */
internal fun emptyPreviewInventory(): InventoryRepository = repository(Inventory())

private fun repository(inventory: Inventory): InventoryRepository {
    val saves = SaveQueue(NoStorage, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined)
    return InventoryRepository(saves, PreviewClock).apply { open(inventory) }
}

private object NoStorage : InventoryStorage {
    override fun load() = inventedInventory()
    override fun save(snapshot: String) = Unit
}

/** The appointments are relative to the day of the [PreviewClock], so that the agenda has upcoming and past ones. */
private fun inventedInventory(): Inventory {
    val today = LocalDate.now(PreviewClock)
    val inventory = Inventory()
    val trip = inventory.createTag("Firmenreise")
    val holiday = inventory.createTag("Urlaub")
    val fitness = inventory.createTag("Fitness")
    val health = inventory.createTag("Gesundheit")

    fun entry(name: String, vararg tags: Tag, history: List<HistoryEntry> = emptyList()) {
        inventory.createItem(name, tags.toList()).history.addAll(history)
    }

    fun appointment(text: String, day: LocalDate, time: LocalTime? = null, repeat: Repeat = Repeat.NONE) =
        listOf(HistoryEntry(text, appointment = Appointment(day, time), repeat = repeat))

    entry("Hemd", trip)
    entry("Ladekabel", trip, holiday)
    entry("Badehose", holiday)
    entry("Handtuch", fitness, holiday)
    entry("Sportschuhe", fitness)
    entry("Zugfahrt", trip, history = appointment("Sitzplatz reservieren", today))
    entry(
        PREVIEW_ENTRY, health,
        history = appointment("Kontrolle", today.plusDays(1), LocalTime.of(9, 30)) +
            HistoryEntry("Versichertenkarte mitnehmen\nTel. 030 23125000")
    )
    entry("Impfung", health, holiday, history = appointment("Auffrischung", today.minusDays(20)))
    entry("Geburtstag", history = appointment("Kuchen", today.minusYears(1).plusDays(40), repeat = Repeat.YEARLY))
    return inventory
}
