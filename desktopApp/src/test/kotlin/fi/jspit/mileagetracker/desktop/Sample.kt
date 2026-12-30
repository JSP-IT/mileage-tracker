package fi.jspit.mileagetracker.desktop

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import fi.jspit.mileagetracker.data.Store
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Rate
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.ui.AppState
import fi.jspit.mileagetracker.ui.FileTooLargeException
import fi.jspit.mileagetracker.ui.FileType
import fi.jspit.mileagetracker.ui.Platform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.LocalDate

/** The day on which the tests and the pictures happen. */
val today = LocalDate(2027, 2, 19)

/** Keeps the saved files instead of asking where to put them, and opens [toOpen]. */
class TestPlatform(
    override val systemLanguage: Language = Language.EN,
) : Platform {
    override val version = "0.1.1"

    override fun licences() = DesktopPlatform().licences()

    val files = mutableMapOf<String, String>()
    var cancel = false
    var toOpen: ByteArray? = null

    override suspend fun saveFile(
        name: String,
        content: ByteArray,
    ): Boolean {
        if (!cancel) files[name] = content.decodeToString()
        return !cancel
    }

    override suspend fun openFile(
        type: FileType,
        maxBytes: Int,
    ): ByteArray? = toOpen?.also { if (it.size > maxBytes) throw FileTooLargeException() }
}

fun memoryStore() = Store.open(BundledSQLiteDriver(), ":memory:")

/** Everything happens at once, on the thread that asks. */
fun state(
    store: Store,
    platform: TestPlatform = TestPlatform(),
) = AppState(store, platform, CoroutineScope(Dispatchers.Unconfined), Dispatchers.Unconfined) { today }

/** What Project Management would export: two customers and three projects, one of them without a customer. */
fun projectList(language: Language): String {
    val names =
        if (language == Language.FI) {
            listOf("Asunto Oy Koivurinne", "Pohjantuuli Oy", "Kerhohuoneen remontti", "Varastohyllyt", "Oma työmaakoulutus")
        } else {
            listOf("Birch Hill Housing", "Northwind Facilities", "Club room renovation", "Warehouse shelves", "Internal site training")
        }
    val customer = """{"app": "customer-management", "id": "customer:%d", "name": "%s"}"""
    val project = """{"app": "project-management", "id": "project:%d", "code": "P-2027-%03d", "name": "%s", "customer": %s}"""

    fun owner(id: Int) = """{"app": "customer-management", "id": "customer:$id"}"""
    return """
        {
        "format": "business-suite/project-references", "version": 1, "app": "project-management", "exportedAt": "2027-02-18T12:00:00Z",
        "customers": [${customer.format(12, names[0])}, ${customer.format(14, names[1])}],
        "projects": [
        ${project.format(5, 5, names[2], owner(12))},
        ${project.format(11, 11, names[3], owner(14))},
        ${project.format(12, 12, names[4], "null")}
        ]}
        """.trimIndent()
}

/** Invented journeys of a small company. */
fun Store.fillWithExamples(language: Language) {
    fun pick(
        fi: String,
        en: String,
    ) = if (language == Language.FI) fi else en
    val van = save(Vehicle("van", pick("Pakettiauto", "Van"), "ABC-123"))
    val car = save(Vehicle("car", pick("Henkilöauto", "Car"), "XYZ-789"))
    save(Rate("common", null, LocalDate(2027, 1, 1), null, 5500))
    save(Rate("last-year", null, LocalDate(2026, 1, 1), LocalDate(2026, 12, 31), 5300))
    save(Rate("van", van.id, LocalDate(2027, 1, 1), null, 6100))
    val office = pick("Toimisto", "Office")
    val meeting = pick("Asiakastapaaminen", "Customer meeting")

    fun drive(
        day: Int,
        vehicle: Vehicle,
        start: Long,
        km: Long,
        to: String,
        purpose: String,
        kind: Kind = Kind.BUSINESS,
        from: String = office,
    ) = save(Journey("$day-$start", vehicle.id, LocalDate(2027, 2, day), from, to, purpose, kind, km * 1000, Odometer(start, start + km)))
    drive(2, van, 48_210, 34, pick("Asiakas, Järvenpää", "Customer, Bristol"), pick("Laitteen asennus", "Equipment installation"))
    drive(4, car, 82_350, 18, pick("Tukku", "Wholesaler"), pick("Tarvikkeiden haku", "Collecting supplies"))
    drive(9, van, 48_244, 128, pick("Työmaa, Lahti", "Site, Cardiff"), pick("Huoltokäynti", "Maintenance visit"))
    drive(11, car, 82_368, 62, pick("Asiakas, Hyvinkää", "Customer, Bath"), meeting)
    drive(13, car, 82_430, 45, pick("Mökki", "Cottage"), "", Kind.PRIVATE, pick("Koti", "Home"))
    drive(17, van, 48_372, 41, pick("Asiakas, Kerava", "Customer, Newport"), pick("Tarjouskäynti", "Visit for a quote"))
}
