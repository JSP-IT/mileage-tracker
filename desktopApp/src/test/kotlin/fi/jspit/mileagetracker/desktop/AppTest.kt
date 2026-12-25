package fi.jspit.mileagetracker.desktop

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runComposeUiTest
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.ui.App
import fi.jspit.mileagetracker.ui.AppState
import fi.jspit.mileagetracker.ui.Screen
import fi.jspit.mileagetracker.ui.Theme
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AppTest {
    private val store: Store = memoryStore()
    private val platform = TestPlatform()

    @AfterTest
    fun end() = store.close()

    private fun all(): List<Journey> = store.journeys(LocalDate(2000, 1, 1), LocalDate(2099, 1, 1))

    private fun ComposeUiTest.type(
        field: String,
        text: String,
    ) = onNode(hasSetTextAction() and hasText(field)).performScrollTo().performTextReplacement(text)

    private fun ComposeUiTest.press(text: String) = onNodeWithText(text).performClick()

    private fun ComposeUiTest.saveForm() = onNodeWithText("Save").performScrollTo().performClick()

    private fun ComposeUiTest.see(text: String) = onNodeWithText(text, substring = true).assertIsDisplayed()

    private fun ComposeUiTest.show(state: AppState = state(store, platform)) = setContent { App(state) }

    private fun ComposeUiTest.doNotSee(text: String) = assertEquals(0, onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size)

    @Test
    fun fromAnEmptyLogToAReport() =
        runComposeUiTest {
            show()
            see("Add a vehicle first.")
            press("Vehicles")
            press("Add vehicle")
            saveForm()
            see("Fill this in")
            type("Name", "Van")
            doNotSee("Fill this in")
            saveForm()
            see("Van")

            press("Rates")
            press("Add rate")
            type("Euros per kilometre", "0.55")
            type("From", "01/01/2027")
            saveForm()
            see("0.55 €/km")

            press("Journeys")
            press("Add journey")
            type("From", "Office")
            type("To", "Customer")
            type("Purpose", "Visit")
            type("Odometer at start", "1000")
            type("Odometer at end", "1034")
            saveForm()
            see("Office – Customer")
            assertTrue(onAllNodesWithText("18.70 €").fetchSemanticsNodes().isNotEmpty())
            assertEquals(34_000, all().single().meters)

            press("Export CSV")
            assertContains(platform.files.getValue("journeys-2027-02.csv"), "2027-02-19,Van,,Office,Customer,Visit,business,34,1000,1034,0.55,18.70,")
        }

    @Test
    fun aWarningCanBeAcceptedOrLookedAtAgain() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            show()
            press("Add journey")
            type("From", "Office")
            type("To", "Customer")
            type("Purpose", "Visit")
            type("Odometer at start", "48425")
            type("Odometer at end", "48476")
            saveForm()
            see("12 km of the odometer are missing between this journey and the one of 17/02/2027.")
            onAllNodesWithText("Cancel")[1].performClick()
            assertEquals(6, all().size)
            saveForm()
            press("Save anyway")
            assertEquals(7, all().size)
            see("19/02/2027 · Visit · Van")
        }

    @Test
    fun aTypedFormIsNotLostByAccident() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            val state = state(store, platform)
            show(state)
            press("Add journey")
            runOnIdle { state.back() }
            assertNull(state.editor)

            press("Add journey")
            type("From", "Office")
            press("Vehicles")
            see("Discard the changes?")
            runOnIdle { state.back() }
            assertNotNull(state.editor)
            press("Vehicles")
            press("Discard")
            assertNull(state.editor)
            assertEquals(Screen.VEHICLES, state.screen)
        }

    @Test
    fun changingAnOldRateTellsWhatItChanges() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            show()
            press("Rates")
            press("0.61 €/km")
            type("Euros per kilometre", "0.70")
            saveForm()
            see("This changes the compensation of 3 journeys in the log.")
            onAllNodesWithText("Save")[1].performClick()
            see("0.70 €/km")
        }

    @Test
    fun anEarlierVersionDoesNotReplaceALaterOne() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            val state = state(store, platform)
            show(state)
            press("Office – Site, Cardiff")
            store.save(all().first { it.destination == "Site, Cardiff" }.copy(purpose = "Changed elsewhere"))
            type("Purpose", "Changed here")
            saveForm()
            see("This has changed meanwhile.")
            assertEquals(1, all().count { it.purpose == "Changed elsewhere" })
        }

    @Test
    fun periodsAndTheirTotals() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            show()
            see("February 2027")
            see("283 km")
            // The total, and the journey that makes it
            assertEquals(2, onAllNodesWithText("45 km").fetchSemanticsNodes().size)
            // 203 km of the van at 0.61 € and 80 km of the car at 0.55 €
            see("167.83 €")
            onNodeWithContentDescription("Previous").performClick()
            see("January 2027")
            see("No journeys in this period.")
            press("Year")
            see("167.83 €")
        }

    @Test
    fun deletingAsksFirst() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            show()
            press("Vehicles")
            press("Van")
            onNodeWithText("Delete").performScrollTo().performClick()
            onAllNodesWithText("Delete")[1].performClick()
            see("The vehicle has journeys, so it cannot be deleted.")
            assertEquals(2, store.vehicles().size)

            press("Settings")
            onNodeWithText("Delete everything").performScrollTo().performClick()
            see("All vehicles, journeys and rates are deleted for good.")
            assertEquals(6, all().size)
            press("Delete")
            assertEquals(0, all().size + store.vehicles().size + store.rates().size)
        }

    @Test
    fun theLanguageAndTheThemeAreRemembered() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            show()
            press("Settings")
            press("Suomi")
            press("Tumma")
            onNodeWithText("Tumma").assertIsSelected()
            press("Matkat")
            see("Helmikuu 2027")
            see("167,83 €")
            val next = state(store, platform)
            assertEquals(Language.FI to Theme.DARK, next.language to next.theme)
        }

    @Test
    fun theLicencesCanBeRead() =
        runComposeUiTest {
            show()
            press("Settings")
            onNodeWithText("Open-source licences").performScrollTo().performClick()
            see("JSP-MileageTracker is open source under the MIT License.")
            press("Close")
            doNotSee("MIT License.")
        }

    @Test
    fun aCancelledExportSaysNothing() {
        store.fillWithExamples(Language.EN)
        val state = state(store, platform)
        platform.cancel = true
        state.export()
        assertNull(state.message)
        platform.cancel = false
        state.export()
        assertEquals("The file was saved", state.message?.invoke(state.strings))
        assertFalse(platform.files.isEmpty())
    }
}
