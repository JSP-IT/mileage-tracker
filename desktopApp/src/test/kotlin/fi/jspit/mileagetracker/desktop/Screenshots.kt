package fi.jspit.mileagetracker.desktop

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Field
import fi.jspit.mileagetracker.domain.JourneyForm
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.ui.App
import fi.jspit.mileagetracker.ui.AppState
import fi.jspit.mileagetracker.ui.Editor
import fi.jspit.mileagetracker.ui.Screen
import fi.jspit.mileagetracker.ui.Theme
import org.jetbrains.skia.EncodedImageFormat
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeBytes

private class Size(
    val width: Int,
    val height: Int,
    val density: Float,
)

private val window = Size(1100, 800, 1f)
private val phone = Size(824, 1784, 2f)

/** The README pictures: `./gradlew screenshots`. The Finnish ones have the same names in the folder fi. */
fun main(args: Array<String>) {
    val folder = Path.of(args.single())
    pictures(Language.EN, folder)
    pictures(Language.FI, folder.resolve("fi"))
}

private fun pictures(
    language: Language,
    folder: Path,
) {
    folder.createDirectories()

    fun picture(
        name: String,
        size: Size,
        prepare: AppState.(Store, TestPlatform) -> Unit,
    ) {
        val store = memoryStore().apply { fillWithExamples(language) }
        val platform = TestPlatform(language)
        val state = state(store, platform).apply { prepare(store, platform) }
        val scene = ImageComposeScene(size.width, size.height, Density(size.density)) { App(state) }
        // The first frames are for the animations.
        for (frame in 0..9) scene.render(frame * 100_000_000L)
        val image = scene.render(1_000_000_000L).encodeToData(EncodedImageFormat.PNG)!!
        folder.resolve("$name.png").writeBytes(image.bytes)
        scene.close()
        store.close()
    }
    picture("journeys", window) { _, _ -> }
    picture("journeys-dark", window) { _, _ -> choose(Theme.DARK) }
    picture("rates", window) { _, _ -> open(Screen.RATES) }
    picture("journey-phone", phone) { _, _ -> newVisit(language) }
    picture("journeys-phone", phone) { _, _ -> }
    picture("project-phone", phone) { store, platform ->
        platform.toOpen = projectList(language).encodeToByteArray()
        openReferences()
        save()
        newVisit(language)
        val form = (editor as Editor.OfJourney).form
        change(Editor.OfJourney(form.withProject(store.references().projects.first(), references)))
        message = null
    }
    picture("invoices-phone", phone) { store, platform ->
        platform.toOpen = projectList(language).encodeToByteArray()
        openReferences()
        save()
        // The latest business journeys were made for the two customers of the list.
        val customers = store.references().customers
        store
            .journeys()
            .filter { it.kind == Kind.BUSINESS }
            .takeLast(3)
            .forEachIndexed { i, journey ->
                edit(Editor.OfJourney(JourneyForm(journey, numbers).copy(customer = customers[i % customers.size])))
                save()
            }
        exportForInvoices()
        message = null
    }
    picture("check-phone", phone) { _, _ ->
        newVisit(language)
        save()
    }
    picture("restore-phone", phone) { store, platform ->
        backUp()
        platform.toOpen =
            platform.files.values
                .single()
                .encodeToByteArray()
        // Two of the journeys are only in the backup.
        store
            .journeys()
            .takeLast(2)
            .forEach { store.deleteJourney(it.id) }
        openBackup()
        choose(RestoreMode.MERGE)
    }
    picture("import-phone", phone) { _, platform ->
        platform.toOpen = csv(language).encodeToByteArray()
        openCsv()
    }
}

/** Last year's journeys from another program. One is on a day that does not exist, and one is by a new vehicle. */
private fun csv(language: Language) =
    if (language == Language.FI) {
        """
        Pvm;Ajoneuvo;Rekisterinumero;Mistä;Minne;Tarkoitus;Matka km;Korvaus EUR
        2.11.2026;Pakettiauto;ABC-123;Toimisto;Asiakas, Kerava;Huoltokäynti;41,5;23,66
        9.11.2026;Pakettiauto;ABC-123;Toimisto;Työmaa, Lahti;Asennus;128;72,96
        31.11.2026;Pakettiauto;ABC-123;Toimisto;Tukku;Tarvikkeiden haku;18;10,26
        1.12.2026;Kuorma-auto;KLM-456;Toimisto;Asiakas, Porvoo;Laitteen toimitus;51;29,07
        """
    } else {
        """
        Date,Vehicle,Registration number,From,To,Purpose,Distance km,Compensation EUR
        02/11/2026,Van,ABC-123,Office,"Customer, Newport",Maintenance visit,41.5,23.66
        09/11/2026,Van,ABC-123,Office,"Site, Cardiff",Equipment installation,128,72.96
        31/11/2026,Van,ABC-123,Office,Wholesaler,Collecting supplies,18,10.26
        01/12/2026,Truck,KLM-456,Office,"Customer, Swindon",Delivering a machine,51,29.07
        """
    }.trimIndent()

/** A journey whose first reading leaves out 12 kilometres. */
private fun AppState.newVisit(language: Language) {
    newJourney()
    val form = (editor as Editor.OfJourney).form
    val visit =
        if (language == Language.FI) {
            form.copy(origin = "Toimisto", destination = "Asiakas, Porvoo", purpose = "Huoltokäynti")
        } else {
            form.copy(origin = "Office", destination = "Customer, Swindon", purpose = "Maintenance visit")
        }
    change(Editor.OfJourney(visit.withReadings()), Field.ORIGIN)
}

private fun JourneyForm.withReadings() = copy(kind = Kind.BUSINESS, odometerStart = "48425", odometerEnd = "48476")
