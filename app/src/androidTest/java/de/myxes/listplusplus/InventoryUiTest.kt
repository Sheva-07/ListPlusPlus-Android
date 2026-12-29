package de.myxes.listplusplus

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.domain.logic.comment
import de.myxes.listplusplus.domain.model.Inventory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class InventoryUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    private lateinit var screen: ActivityScenario<MainActivity>
    private val storage get() = ApplicationProvider.getApplicationContext<TestApplication>().fake

    @Before fun prepare() {
        storage.reset()
        launch()
    }

    private fun launch() {
        screen = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntilExactlyOneExists(hasTestTag("entryList"), 10_000)
    }

    @After fun close() = screen.close()

    private fun tag(name: String) = compose.onNode(hasText(name) and hasAnyAncestor(hasTestTag("tagList")))
    private fun entry(name: String) = compose.onNode(hasText(name) and hasAnyAncestor(hasTestTag("entryList")))
    private fun click(text: String) = compose.onNodeWithText(text).performClick()
    private fun press(description: String) = compose.onNodeWithContentDescription(description).performClick()
    private fun back() {
        compose.waitForIdle()
        screen.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    }

    private fun entryNames() = storage.saved().items.map { it.name }
    private fun tagsOf(name: String) = storage.saved().let { inventory ->
        inventory.tagsOf(inventory.items.single { it.name == name }).map { it.name }
    }

    private fun waitForSave(condition: () -> Boolean) =
        compose.waitUntil(5_000) { storage.snapshot != null && condition() }

    @Test fun tappingATagFiltersAndBackClearsTheFilter() {
        tag("Urlaub").performClick()
        entry("Badehose").assertIsDisplayed()
        entry("Hemd").assertDoesNotExist()
        compose.onNodeWithText("3 von 6 Einträgen").assertIsDisplayed()
        back()
        entry("Hemd").assertIsDisplayed()
    }

    @Test fun newEntryInheritsTheActiveTag() {
        tag("Fitness").performClick()
        press("Hinzufügen")
        click("Eintrag")
        compose.onNodeWithTag("nameField").performTextInput("Trinkflasche")
        click("Speichern")
        waitForSave { "Trinkflasche" in entryNames() }
        assertEquals(listOf("Fitness"), tagsOf("Trinkflasche"))
        entry("Trinkflasche").assertIsDisplayed()
    }

    @Test fun takenNameKeepsTheSheetOpen() {
        press("Hinzufügen")
        click("Tag")
        compose.onNodeWithTag("nameField").performTextInput("urlaub")
        click("Speichern")
        compose.onNodeWithText("„urlaub“ gibt es schon. Bitte anderen Namen wählen.").assertIsDisplayed()
    }

    @Test fun aSecondEntryOfTheSameNameNeedsAConfirmation() {
        press("Hinzufügen")
        click("Eintrag")
        compose.onNodeWithTag("nameField").performTextInput("Hemd")
        click("Speichern")
        compose.onNodeWithText("„Hemd“ gibt es schon", substring = true).assertIsDisplayed()
        click("Neu anlegen")
        waitForSave { entryNames().count { it == "Hemd" } == 2 }
    }

    @Test fun deletingUnderAFilterRemovesTheEntryCompletely() {
        tag("Urlaub").performClick()
        entry("Ladekabel").performTouchInput { swipeLeft() }
        press("Löschen: Ladekabel")
        compose.onNodeWithText("Verschwindet aus", substring = true).assertIsDisplayed()
        click("Löschen")
        waitForSave { "Ladekabel" !in entryNames() }
    }

    @Test fun swipeRevealsRenameAndDelete() {
        entry("Hemd").performTouchInput { swipeLeft() }
        press("Umbenennen: Hemd")
        compose.onNodeWithTag("nameField").performTextReplacement("Bluse")
        click("Speichern")
        waitForSave { "Bluse" in entryNames() }

        entry("Bluse").performTouchInput { swipeLeft() }
        press("Löschen: Bluse")
        click("Löschen")
        waitForSave { "Bluse" !in entryNames() }
        entry("Bluse").assertDoesNotExist()
    }

    @Test fun draggingAnEntryOntoATagAssignsIt() {
        val from = entry("Zahnarzt").fetchSemanticsNode().boundsInRoot.center
        val to = tag("Fitness").fetchSemanticsNode().boundsInRoot.center
        drag(from, to)
        waitForSave { tagsOf("Zahnarzt") == listOf("Fitness") }
    }

    @Test fun draggingAnEntryReordersTheList() {
        val from = entry("Hemd").fetchSemanticsNode().boundsInRoot.center
        val to = entry("Badehose").fetchSemanticsNode().boundsInRoot.center
        drag(from, to)
        waitForSave { entryNames().take(3) == listOf("Ladekabel", "Badehose", "Hemd") }
    }

    @Test fun reorderingCanBeUndone() {
        val before = listOf("Hemd", "Ladekabel", "Badehose", "Handtuch", "Sportschuhe", "Zahnarzt")
        val from = entry("Badehose").fetchSemanticsNode().boundsInRoot.center
        val to = entry("Hemd").fetchSemanticsNode().boundsInRoot.center
        drag(from, to)
        waitForSave { entryNames().first() == "Badehose" }
        compose.onNodeWithText("Eintrag verschoben").assertIsDisplayed()
        click("Rückgängig")
        waitForSave { entryNames() == before }
        compose.onNodeWithText("Eintrag verschoben").assertDoesNotExist()
        // The list must not have scrolled along with the entry.
        entry("Hemd").assertIsDisplayed()
    }

    @Test fun assigningATagOffersNoUndo() {
        val from = entry("Zahnarzt").fetchSemanticsNode().boundsInRoot.center
        val to = tag("Fitness").fetchSemanticsNode().boundsInRoot.center
        drag(from, to)
        waitForSave { tagsOf("Zahnarzt") == listOf("Fitness") }
        compose.onNodeWithText("Rückgängig").assertDoesNotExist()
    }

    @Test fun holdingAnEntryBelowTheListScrollsIt() {
        screen.close()
        val inventory = Inventory()
        repeat(40) { inventory.createItem("Eintrag $it") }
        storage.snapshot = InventoryJson.write(inventory)
        launch()
        val list = compose.onNodeWithTag("entryList").fetchSemanticsNode().boundsInRoot
        val from = entry("Eintrag 1").fetchSemanticsNode().boundsInRoot.center
        drag(from, Offset(list.center.x, list.bottom + 20f), release = false)
        // The list scrolls until its end and then rests, although the finger stays down.
        entry("Eintrag 39").assertIsDisplayed()
        compose.onNodeWithTag("board").performTouchInput { up() }
        waitForSave { entryNames().indexOf("Eintrag 1") > 30 }
    }

    /** Holds at [from] and moves to [to], both in root coordinates. */
    private fun drag(from: Offset, to: Offset, release: Boolean = true) {
        val board = compose.onNodeWithTag("board")
        val origin = board.fetchSemanticsNode().boundsInRoot.topLeft
        board.performTouchInput {
            down(from - origin)
            advanceEventTime(900)
            val steps = 12
            for (step in 1..steps) moveTo(from - origin + (to - from) * (step / steps.toFloat()), 30)
            if (release) up()
        }
    }

    @Test fun emptyTagOffersToAssignEntries() {
        tag("Leer").performClick()
        compose.onNodeWithText("„Leer“ ist noch leer.").assertIsDisplayed()
        click("Einträge zuordnen")
        tag("Leer").assertIsDisplayed()
        entry("Hemd").assertIsDisplayed()
    }

    @Test fun tagsOfAnEntryAreSavedTogether() {
        entry("Zahnarzt").performClick()
        press("Tags hinzufügen oder entfernen")
        click("Tag hinzufügen")
        compose.onNodeWithTag("tagSearch").performTextInput("Gesundheit")
        click("＋ „Gesundheit“ anlegen")
        click("Speichern")
        waitForSave { tagsOf("Zahnarzt") == listOf("Gesundheit") }
    }

    @Test fun itemScreenPagesThroughTheFilteredList() {
        tag("Urlaub").performClick()
        entry("Ladekabel").performClick()
        compose.onNodeWithText("1 / 3").assertIsDisplayed()
        press("Nächster Eintrag: Badehose")
        compose.waitUntilExactlyOneExists(hasText("2 / 3"), 5_000)
    }

    @Test fun commentIsStoredAndDatesBecomeAppointments() {
        entry("Zahnarzt").performClick()
        compose.onNodeWithTag("comment").performClick()
        compose.onNodeWithTag("draft").performTextInput("20.11.2099 10:00 Kontrolle")
        click("Speichern")
        waitForSave { storage.saved().items.single { it.name == "Zahnarzt" }.comment.endsWith("Kontrolle") }
        compose.onNodeWithText("20.11.2099 10:00 Kontrolle").assertIsDisplayed()
        back()
        press("Termine")
        compose.waitUntilExactlyOneExists(hasText("10:00 Uhr"), 5_000)
    }

    @Test fun leavingAChangedCommentAsksFirst() {
        entry("Hemd").performClick()
        compose.onNodeWithTag("comment").performClick()
        compose.onNodeWithTag("draft").performTextInput("Bügeln")
        press("Schließen")
        click("Änderungen verwerfen")
        compose.waitUntilDoesNotExist(hasTestTag("draft"), 5_000)
        compose.onNodeWithText("Kommentar hinzufügen …").assertIsDisplayed()
    }

    @Test fun appointmentDialogWritesALineIntoTheComment() {
        entry("Zahnarzt").performClick()
        compose.onNodeWithTag("comment").performClick()
        press("Hinzufügen")
        click("Termin")
        compose.onNodeWithTag("hours").performScrollTo().performTextInput("09")
        compose.onNodeWithTag("minutes").performTextInput("15")
        // The keyboard can push the button below the edge of the dialog.
        compose.onNodeWithText("Einfügen").performScrollTo().performClick()
        compose.onNodeWithTag("draft").assert(hasText("09:15", substring = true))
    }

    @Test fun searchFindsEntriesAndKeepsAllSections() {
        click("Alles durchsuchen …")
        compose.onNodeWithTag("search").performTextInput("kabel")
        compose.onNodeWithText("Firmenreise · Urlaub").assertIsDisplayed()
        compose.onAllNodesWithText("Keine Treffer").assertCountEquals(2)
        click("Ladekabel")
        compose.onNodeWithTag("itemName").assertTextEquals("Ladekabel")
    }

    @Test fun searchOffersTheLastTermsUntilSomethingIsTyped() {
        click("Alles durchsuchen …")
        compose.onNodeWithTag("search").performTextInput("kabel")
        back()
        click("Alles durchsuchen …")
        compose.waitUntilExactlyOneExists(hasText("Zuletzt gesucht"), 5_000)
        compose.onNodeWithText("Keine Treffer").assertDoesNotExist()
        click("kabel")
        compose.waitUntilExactlyOneExists(hasText("Ladekabel"), 5_000)
        compose.onNodeWithTag("search").assert(hasText("kabel"))
        compose.onNodeWithText("Zuletzt gesucht").assertDoesNotExist()
        compose.onAllNodesWithText("Keine Treffer").assertCountEquals(2)
        press("Suchtext löschen")
        compose.waitUntilExactlyOneExists(hasText("Zuletzt gesucht"), 5_000)
    }

    @Test fun aBackupIsNotCalledSavedBeforeItHasAPlace() {
        press("Optionen")
        compose.onNodeWithText("Sicherung erstellen", substring = true).performClick()
        compose.waitUntilExactlyOneExists(hasText("Wohin mit der Sicherung?"), 10_000)
        compose.onNodeWithText("Noch nicht gespeichert.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Speichern unter …").assertIsDisplayed()
    }

    @Test fun failedSaveIsReportedAndCanBeRetried() {
        storage.rejectWrites = true
        press("Hinzufügen")
        click("Eintrag")
        compose.onNodeWithTag("nameField").performTextInput("Seife")
        click("Speichern")
        compose.waitUntilExactlyOneExists(hasText("Änderungen sind noch nicht gespeichert."), 5_000)
        storage.rejectWrites = false
        click("Erneut versuchen")
        waitForSave { "Seife" in entryNames() }
    }

    @Test fun removingFromTheFilteredTagKeepsTheEntry() {
        tag("Urlaub").performClick()
        entry("Ladekabel").performClick()
        press("Optionen")
        click("Aus „Urlaub“ entfernen")
        waitForSave { tagsOf("Ladekabel") == listOf("Firmenreise") }
        entry("Ladekabel").assertDoesNotExist()
    }

    @Test fun rotationKeepsTheStartedAppointment() {
        entry("Zahnarzt").performClick()
        compose.onNodeWithTag("comment").performClick()
        press("Hinzufügen")
        click("Termin")
        compose.onNodeWithTag("hours").performScrollTo().performTextInput("09")
        compose.onNodeWithTag("minutes").performTextInput("15")
        screen.recreate()
        compose.waitUntilExactlyOneExists(hasTestTag("minutes"), 5_000)
        compose.onNodeWithTag("hours").assert(hasText("09"))
        compose.onNodeWithTag("minutes").assert(hasText("15"))
    }

    @Test fun backLeavesNoTraceOfADeletedSwipedEntry() {
        tag("Urlaub").performClick()
        entry("Badehose").performTouchInput { swipeLeft() }
        press("Löschen: Badehose")
        click("Löschen")
        waitForSave { "Badehose" !in entryNames() }
        // One press clears the filter. It is not used up by the row that is gone.
        back()
        entry("Hemd").assertIsDisplayed()
    }

    @Test fun rotationKeepsTheOpenEntry() {
        entry("Badehose").performClick()
        screen.recreate()
        compose.waitUntilExactlyOneExists(hasTestTag("itemName"), 5_000)
        compose.onNodeWithTag("itemName").assertTextEquals("Badehose")
    }
}
