package fi.jspit.mileagetracker.desktop

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.test.waitUntilDoesNotExist
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.ui.App
import fi.jspit.mileagetracker.ui.AppState
import fi.jspit.mileagetracker.ui.Editor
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
            gone("The vehicle has journeys, so it cannot be deleted. Mark it as not in use.")
            assertEquals(2, store.vehicles().size)

            press("Settings")
            onNodeWithText("Delete everything").performScrollTo().performClick()
            see("All vehicles, journeys and rates, and the list of customers and projects, are deleted for good.")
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
            see("Mileage Tracker is open source under the MIT License.")
            press("Close")
            doNotSee("MIT License.")
        }

    /** A message covers the buttons at the bottom of the window for a moment. */
    private fun ComposeUiTest.gone(message: String) = waitUntilDoesNotExist(hasText(message), timeoutMillis = 10_000)

    private fun ComposeUiTest.pressBelow(text: String) = onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun aBackupMovesTheLogToACleanInstallation() {
        store.fillWithExamples(Language.EN)
        store.setSetting("theme", "DARK")
        val other = memoryStore()
        runComposeUiTest {
            show()
            see("167.83 €")
            press("Settings")
            pressBelow("Make a backup")
            see("The file was saved")
        }
        platform.toOpen = platform.files.getValue("mileage-backup-2027-02-19.json").encodeToByteArray()
        runComposeUiTest {
            val state = state(other, platform)
            show(state)
            see("Add a vehicle first.")
            press("Settings")
            pressBelow("Restore a backup")
            see("Made on 19/02/2027 with version 0.1.1")
            see("Journeys: 6")
            see("02/02/2027 – 17/02/2027")
            see("The log is empty.")
            doNotSee("What to do with the log on this device?")
            assertTrue(other.log().isEmpty, "the preview writes nothing")
            pressBelow("Restore")
            see("The backup was restored")
            assertEquals(Theme.DARK, state.theme)
            press("Journeys")
            see("167.83 €")
        }
        assertEquals(store.log(), other.log())
        other.close()
    }

    @Test
    fun replacingALogIsChosenAndAskedAgain() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            show()
            press("Settings")
            pressBelow("Make a backup")
            gone("The file was saved")
            platform.toOpen =
                platform.files.values
                    .single()
                    .encodeToByteArray()
            store.save(all().first().copy(purpose = "Edited later"))
            store.save(all().last().copy(id = "later", version = 0, date = LocalDate(2027, 2, 18), odometer = null))
            val edited = store.log()

            pressBelow("Restore a backup")
            onNodeWithText("Restore").assertIsNotEnabled()
            pressBelow("Keep it and add what is missing")
            see("There is nothing to add.")
            onNodeWithText("Different on this device, kept as they are here: 1").performScrollTo().assertIsDisplayed()
            onNodeWithText("Restore").assertIsNotEnabled()

            pressBelow("Replace it with the backup")
            pressBelow("Restore")
            see("Replace the whole log?")
            onAllNodesWithText("Cancel")[1].performClick()
            assertEquals(edited, store.log())
            pressBelow("Restore")
            onAllNodesWithText("Replace it with the backup")[1].performClick()
            see("The backup was restored")
            assertEquals(6, all().size)
            assertFalse(all().any { it.purpose == "Edited later" })
        }

    @Test
    fun aBadFileChangesNothingAndSaysWhy() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            val state = state(store, platform)
            show(state)
            press("Settings")
            pressBelow("Make a backup")
            gone("The file was saved")
            val good = platform.files.values.single()
            val before = store.log()
            val files =
                mapOf(
                    "It is not a backup of this application." to "Date,Vehicle",
                    "The file is damaged or only a part of it is left." to good.dropLast(10),
                    "It was made with a later version of the application." to good.replaceFirst("\"version\":3", "\"version\":99"),
                    "journeys 1: meters: not allowed" to good.replaceFirst("\"meters\":34000", "\"meters\":-5"),
                    "The file is too large" to "x".repeat(20_000_001),
                )
            for ((why, content) in files) {
                platform.toOpen = content.encodeToByteArray()
                pressBelow("Restore a backup")
                see("This file cannot be restored")
                see(why)
                press("Close")
            }
            assertNull(state.editor)
            assertEquals(before, store.log())
            platform.toOpen = null
            pressBelow("Restore a backup")
            doNotSee("This file cannot be restored")
        }

    @Test
    fun journeysAreImportedFromACsvFile() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            platform.toOpen =
                (
                    "Päivä;Rekisteritunnus;Lähtö;Minne;Tarkoitus;Matka km;Korvaus EUR\n" +
                        "2.11.2026;ABC-123;Toimisto;Kuopio;Asennus;400,5;200,00\n" +
                        "3.11.2026;NEW-1;Toimisto;Espoo;Käynti;20;\n" +
                        "2.2.2027;ABC-123;Office;Customer, Bristol;Sama;34;\n" +
                        "31.11.2026;ABC-123;Toimisto;Vantaa;Käynti;10;\n"
                ).encodeToByteArray()
            show()
            press("Settings")
            pressBelow("Choose a file")
            see("Choose the columns for these first: From")
            onNodeWithText("Import 0 journeys").assertIsNotEnabled()
            val before = store.log()

            pressBelow("From")
            press("Lähtö")
            see("Rows in the file: 4")
            see("Rows with mistakes, left out: 1")
            see("Line 5: Date – ”31.11.2026” – Enter a date")
            pressBelow("Save the mistakes as a file")
            assertContains(platform.files.getValue("import-mistakes-2027-02-19.csv"), "5,Date,31.11.2026,")
            gone("The file was saved")
            onNodeWithText("Vehicles that are not in the log: 1").performScrollTo().assertIsDisplayed()
            pressBelow("Leave out their journeys")
            onNodeWithText("Import 1 journey").performScrollTo().assertIsDisplayed()
            pressBelow("Add them")
            onNodeWithText("Import 2 journeys").performScrollTo().assertIsDisplayed()
            // The same places and distance on the same day, although other words were used for the reason
            pressBelow("Leave them out")
            assertEquals(before, store.log(), "the preview writes nothing")

            pressBelow("Import 2 journeys")
            see("2 journeys were imported")
            see("November 2026")
            see("Toimisto – Kuopio")
            // From the file and not from the rates
            assertTrue(onAllNodesWithText("200.00 €").fetchSemanticsNodes().isNotEmpty())
            assertEquals(8, all().size)

            press("Toimisto – Kuopio")
            onNodeWithText("Imported: 200.00 €").performScrollTo().assertIsSelected()
            pressBelow("Count it from the rates")
            saveForm()
            // 400.5 km at 0.53 €
            assertTrue(onAllNodesWithText("212.27 €").fetchSemanticsNodes().isNotEmpty())
        }

    @Test
    fun theExportedFileCanBeImported() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            val state = state(store, platform)
            state.export()
            val csv = platform.files.values.single()
            val other = memoryStore()
            platform.toOpen = csv.encodeToByteArray()
            val clean = state(other, platform)
            clean.openCsv()
            clean.save()
            assertEquals(6, other.journeys().size)
            clean.export()
            assertEquals(csv, platform.files.values.single())
            platform.toOpen = "not a journey".encodeToByteArray()
            clean.openCsv()
            assertTrue((clean.editor as Editor.OfImport).plan.journeys.isEmpty())
            platform.toOpen = ByteArray(0)
            clean.leaveEditor()
            clean.openCsv()
            assertNotNull(clean.question)
            other.close()
        }

    @Test
    fun aCustomerAndAProjectAreChosenFromAnImportedList() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            show()
            press("Office – Site, Cardiff")
            doNotSee("Project")
            onNodeWithText("Cancel").performScrollTo().performClick()

            press("Settings")
            platform.toOpen = "Date,Vehicle".encodeToByteArray()
            pressBelow("Import a list")
            see("It is not a list of customers and projects from Business Suite.")
            press("Close")
            platform.toOpen = projectList(Language.EN).encodeToByteArray()
            pressBelow("Import a list")
            see("Made on 18/02/2027 in Project Management")
            see("New: 5")
            assertTrue(store.references().isEmpty, "the preview writes nothing")
            press("Add to the list")
            gone("The list was updated")
            onNodeWithText("Customers: 2 · Projects: 3").performScrollTo().assertIsDisplayed()

            press("Journeys")
            press("Office – Site, Cardiff")
            pressBelow("Project")
            val search = onNode(hasSetTextAction() and hasText("Search"))
            search.performTextReplacement("nothing like this")
            see("Nothing was found.")
            search.performTextReplacement("warehouse")
            press("P-2027-011 Warehouse shelves")
            onNodeWithText("Northwind Facilities").performScrollTo().assertIsDisplayed()
            saveForm()
            see("Northwind Facilities · P-2027-011 Warehouse shelves")
            assertEquals(
                "project:11",
                all()
                    .single { it.project != null }
                    .project
                    ?.source
                    ?.id,
            )

            // The message would be over the button.
            gone("Saved")
            press("Settings")
            pressBelow("Remove the list")
            see("The journeys keep the customers and projects that they have.")
            press("Delete")
            gone("Deleted")
            assertTrue(store.references().isEmpty)
            press("Journeys")
            press("Export CSV")
            assertContains(platform.files.getValue("journeys-2027-02.csv"), ",P-2027-011,Warehouse shelves,project-management/project:11\r\n")
            // The journey can still lose the project, but there is nothing else to choose.
            press("Office – Site, Cardiff")
            pressBelow("Project")
            press("Not chosen")
            saveForm()
            assertTrue(all().none { it.project != null })
        }

    @Test
    fun theJourneysOfCustomersGoToInvoices() =
        runComposeUiTest {
            store.fillWithExamples(Language.EN)
            val state = state(store, platform)
            show(state)
            // Nobody who works without customers sees the button.
            doNotSee("Journeys for invoices")
            platform.toOpen = projectList(Language.EN).encodeToByteArray()
            state.openReferences()
            press("Add to the list")
            press("Journeys for invoices")
            doNotSee("Save the file")
            assertEquals("No business journey of this period has a customer or a project.", state.message?.invoke(state.strings))

            press("Office – Site, Cardiff")
            pressBelow("Project")
            press("P-2027-011 Warehouse shelves")
            saveForm()
            press("Journeys for invoices")
            see("1 journey of 1 customer, 128 km.")
            see("4 business journeys without a customer and a project are left out.")
            press("Cancel")
            assertTrue(platform.files.isEmpty())

            press("Journeys for invoices")
            press("Save the file")
            val file = platform.files.getValue("journeys-for-invoices-2027-02.json")
            val customer = """{"app":"customer-management","id":"customer:14","name":"Northwind Facilities"}"""
            assertContains(file, """"meters":128000,"customer":$customer""")
            assertFalse("Cottage" in file || "ABC-123" in file || "6100" in file)
            assertEquals("The file was saved", state.message?.invoke(state.strings))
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
