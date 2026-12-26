package fi.jspit.mileagetracker.ui

import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.Problem

/** Every text of the interface. A text that lacks a language does not compile. */
interface Strings {
    /** The name of the application. Android shows its own from androidApp's resources: keep them the same. */
    val appName: String

    val journeys: String
    val vehicles: String
    val rates: String
    val settings: String

    val save: String
    val cancel: String
    val delete: String
    val discard: String
    val discardText: String
    val saved: String
    val conflict: String
    val failed: String

    val months: List<String>
    val previous: String
    val next: String
    val month: String
    val year: String

    val addJourney: String
    val editJourney: String
    val noJourneys: String
    val firstVehicle: String
    val business: String
    val private: String
    val compensation: String
    val withoutRate: String

    fun withoutRateCount(count: Int): String

    val export: String
    val exported: String
    val deleteJourney: String

    val vehicle: String
    val date: String
    val chooseDate: String
    val origin: String
    val destination: String
    val purpose: String
    val distance: String
    val distanceHint: String
    val odometerStart: String
    val odometerEnd: String

    fun lastReading(km: String): String

    val notes: String

    val checkFirst: String
    val saveAnyway: String

    fun duplicate(date: String): String

    fun distanceDiffers(
        distance: String,
        odometer: String,
    ): String

    fun gap(
        km: String,
        date: String,
    ): String

    fun overlap(
        km: String,
        date: String,
    ): String

    val addVehicle: String
    val editVehicle: String
    val noVehicles: String
    val name: String
    val plate: String
    val archived: String
    val archivedHint: String
    val vehicleInUse: String
    val deleteVehicle: String

    val addRate: String
    val editRate: String
    val noRates: String
    val ratesHint: String
    val perKm: String
    val allVehicles: String
    val from: String
    val until: String
    val untilHint: String
    val ratesOverlap: String
    val deleteRate: String
    val changesReports: String

    fun changesReportsText(count: Int): String

    fun period(
        from: String,
        until: String?,
    ): String

    val language: String
    val systemDefault: String
    val theme: String
    val light: String
    val dark: String
    val data: String
    val dataHint: String
    val deleteAll: String
    val deleteAllText: String
    val deleted: String
    val about: String
    val aboutText: String
    val licences: String
    val close: String

    fun problem(problem: Problem): String

    companion object {
        fun of(language: Language): Strings = if (language == Language.FI) Fi else En
    }
}

object En : Strings {
    override val appName = "Mileage Tracker"
    override val journeys = "Journeys"
    override val vehicles = "Vehicles"
    override val rates = "Rates"
    override val settings = "Settings"
    override val save = "Save"
    override val cancel = "Cancel"
    override val delete = "Delete"
    override val discard = "Discard"
    override val discardText = "Discard the changes?"
    override val saved = "Saved"
    override val conflict = "This has changed meanwhile. Open it again."
    override val failed = "Saving did not succeed. Nothing was changed."
    override val months =
        listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    override val previous = "Previous"
    override val next = "Next"
    override val month = "Month"
    override val year = "Year"
    override val addJourney = "Add journey"
    override val editJourney = "Edit journey"
    override val noJourneys = "No journeys in this period."
    override val firstVehicle = "Add a vehicle first."
    override val business = "Business"
    override val private = "Private"
    override val compensation = "Compensation"
    override val withoutRate = "No rate"

    override fun withoutRateCount(count: Int) =
        if (count == 1) {
            "1 business journey is on a day without a rate, and is not in the sum."
        } else {
            "$count business journeys are on days without a rate, and are not in the sum."
        }

    override val export = "Export CSV"
    override val exported = "The file was saved"
    override val deleteJourney = "Delete this journey?"
    override val vehicle = "Vehicle"
    override val date = "Date"
    override val chooseDate = "Choose the date"
    override val origin = "From"
    override val destination = "To"
    override val purpose = "Purpose"
    override val distance = "Distance (km)"
    override val distanceHint = "Can be left empty with both readings."
    override val odometerStart = "Odometer at start"
    override val odometerEnd = "Odometer at end"

    override fun lastReading(km: String) = "Last reading: $km"

    override val notes = "Notes"
    override val checkFirst = "Is this right?"
    override val saveAnyway = "Save anyway"

    override fun duplicate(date: String) = "The same journey seems to be in the log already ($date)."

    override fun distanceDiffers(
        distance: String,
        odometer: String,
    ) = "The distance is $distance, but the odometer says $odometer."

    override fun gap(
        km: String,
        date: String,
    ) = "$km of the odometer are missing between this journey and the one of $date."

    override fun overlap(
        km: String,
        date: String,
    ) = "$km of the odometer are also in the journey of $date."

    override val addVehicle = "Add vehicle"
    override val editVehicle = "Edit vehicle"
    override val noVehicles = "No vehicles yet."
    override val name = "Name"
    override val plate = "Registration number"
    override val archived = "Not in use"
    override val archivedHint = "Its journeys stay in the log."
    override val vehicleInUse = "The vehicle has journeys, so it cannot be deleted. Mark it as not in use."
    override val deleteVehicle = "Delete this vehicle?"
    override val addRate = "Add rate"
    override val editRate = "Edit rate"
    override val noRates = "No rates yet. Without one, journeys have no compensation."
    override val ratesHint = "The application does not know the official rates. Check them yourself. A new rate ends the one before it."
    override val perKm = "Euros per kilometre"
    override val allVehicles = "All vehicles"
    override val from = "From"
    override val until = "Until"
    override val untilHint = "Empty: until further notice"
    override val ratesOverlap = "Another rate is in force at the same time."
    override val deleteRate = "Delete this rate?"
    override val changesReports = "Change old journeys?"

    override fun changesReportsText(count: Int) =
        if (count == 1) "This changes the compensation of 1 journey in the log." else "This changes the compensation of $count journeys in the log."

    override fun period(
        from: String,
        until: String?,
    ) = if (until == null) "From $from" else "$from – $until"

    override val language = "Language"
    override val systemDefault = "System"
    override val theme = "Theme"
    override val light = "Light"
    override val dark = "Dark"
    override val data = "Your data"
    override val dataHint = "Everything is only on this device. Export the journeys regularly: there is no other copy."
    override val deleteAll = "Delete everything"
    override val deleteAllText = "All vehicles, journeys and rates are deleted for good."
    override val deleted = "Deleted"
    override val about = "About"
    override val aboutText = "The application makes no connections and does not use your location."
    override val licences = "Open-source licences"
    override val close = "Close"

    override fun problem(problem: Problem) =
        when (problem) {
            Problem.REQUIRED -> "Fill this in"
            Problem.TOO_LONG -> "Too long"
            Problem.NOT_A_NUMBER -> "Enter a number, such as 12.5"
            Problem.OUT_OF_RANGE -> "Too small or too large"
            Problem.NOT_A_DATE -> "Enter a date, such as 31/12/2026"
            Problem.BEFORE_START -> "Before the start"
            Problem.BOTH_READINGS -> "Give both readings or neither"
            Problem.FUTURE -> "In the future"
        }
}

object Fi : Strings {
    override val appName = "Ajopäiväkirja"
    override val journeys = "Matkat"
    override val vehicles = "Ajoneuvot"
    override val rates = "Korvaukset"
    override val settings = "Asetukset"
    override val save = "Tallenna"
    override val cancel = "Peruuta"
    override val delete = "Poista"
    override val discard = "Hylkää"
    override val discardText = "Hylätäänkö muutokset?"
    override val saved = "Tallennettu"
    override val conflict = "Tieto on muuttunut sillä välin. Avaa se uudestaan."
    override val failed = "Tallennus ei onnistunut. Mitään ei muutettu."
    override val months =
        listOf(
            "Tammikuu",
            "Helmikuu",
            "Maaliskuu",
            "Huhtikuu",
            "Toukokuu",
            "Kesäkuu",
            "Heinäkuu",
            "Elokuu",
            "Syyskuu",
            "Lokakuu",
            "Marraskuu",
            "Joulukuu",
        )
    override val previous = "Edellinen"
    override val next = "Seuraava"
    override val month = "Kuukausi"
    override val year = "Vuosi"
    override val addJourney = "Lisää matka"
    override val editJourney = "Muokkaa matkaa"
    override val noJourneys = "Ei matkoja tällä jaksolla."
    override val firstVehicle = "Lisää ensin ajoneuvo."
    override val business = "Työ"
    override val private = "Yksityinen"
    override val compensation = "Korvaus"
    override val withoutRate = "Ei korvaustasoa"

    override fun withoutRateCount(count: Int) =
        if (count == 1) {
            "1 työmatka on päivältä, jolla ei ole korvaustasoa. Se ei ole mukana summassa."
        } else {
            "$count työmatkaa on päiviltä, joilla ei ole korvaustasoa. Ne eivät ole mukana summassa."
        }

    override val export = "Vie CSV"
    override val exported = "Tiedosto tallennettiin"
    override val deleteJourney = "Poistetaanko tämä matka?"
    override val vehicle = "Ajoneuvo"
    override val date = "Päivä"
    override val chooseDate = "Valitse päivä"
    override val origin = "Mistä"
    override val destination = "Minne"
    override val purpose = "Tarkoitus"
    override val distance = "Matka (km)"
    override val distanceHint = "Voi jättää tyhjäksi, jos annat molemmat lukemat."
    override val odometerStart = "Mittari alussa"
    override val odometerEnd = "Mittari lopussa"

    override fun lastReading(km: String) = "Viimeisin lukema: $km"

    override val notes = "Muistiinpanot"
    override val checkFirst = "Onko tämä oikein?"
    override val saveAnyway = "Tallenna silti"

    override fun duplicate(date: String) = "Sama matka näyttää olevan jo päiväkirjassa ($date)."

    override fun distanceDiffers(
        distance: String,
        odometer: String,
    ) = "Matka on $distance, mutta mittarin mukaan $odometer."

    override fun gap(
        km: String,
        date: String,
    ) = "Mittarista puuttuu $km tämän matkan ja päivän $date matkan väliltä."

    override fun overlap(
        km: String,
        date: String,
    ) = "Mittarista $km on mukana myös päivän $date matkassa."

    override val addVehicle = "Lisää ajoneuvo"
    override val editVehicle = "Muokkaa ajoneuvoa"
    override val noVehicles = "Ei vielä ajoneuvoja."
    override val name = "Nimi"
    override val plate = "Rekisteritunnus"
    override val archived = "Ei käytössä"
    override val archivedHint = "Sen matkat säilyvät päiväkirjassa."
    override val vehicleInUse = "Ajoneuvolla on matkoja, joten sitä ei voi poistaa. Merkitse se pois käytöstä."
    override val deleteVehicle = "Poistetaanko tämä ajoneuvo?"
    override val addRate = "Lisää korvaustaso"
    override val editRate = "Muokkaa korvaustasoa"
    override val noRates = "Ei vielä korvaustasoja. Ilman niitä matkoille ei lasketa korvausta."
    override val ratesHint = "Sovellus ei tunne virallisia korvauksia. Tarkista ne itse. Uusi taso päättää edellisen."
    override val perKm = "Euroa kilometriltä"
    override val allVehicles = "Kaikki ajoneuvot"
    override val from = "Alkaen"
    override val until = "Päättyy"
    override val untilHint = "Tyhjä: toistaiseksi"
    override val ratesOverlap = "Toinen korvaustaso on voimassa samaan aikaan."
    override val deleteRate = "Poistetaanko tämä korvaustaso?"
    override val changesReports = "Muutetaanko vanhoja matkoja?"

    override fun changesReportsText(count: Int) =
        if (count == 1) "Tämä muuttaa 1 päiväkirjassa olevan matkan korvausta." else "Tämä muuttaa $count päiväkirjassa olevan matkan korvausta."

    override fun period(
        from: String,
        until: String?,
    ) = if (until == null) "$from alkaen" else "$from – $until"

    override val language = "Kieli"
    override val systemDefault = "Järjestelmä"
    override val theme = "Teema"
    override val light = "Vaalea"
    override val dark = "Tumma"
    override val data = "Tietosi"
    override val dataHint = "Kaikki on vain tällä laitteella. Vie matkat säännöllisesti: muuta kopiota ei ole."
    override val deleteAll = "Poista kaikki"
    override val deleteAllText = "Kaikki ajoneuvot, matkat ja korvaustasot poistetaan pysyvästi."
    override val deleted = "Poistettu"
    override val about = "Tietoja"
    override val aboutText = "Sovellus ei ota mitään yhteyksiä eikä käytä sijaintiasi."
    override val licences = "Avoimen lähdekoodin lisenssit"
    override val close = "Sulje"

    override fun problem(problem: Problem) =
        when (problem) {
            Problem.REQUIRED -> "Täytä tämä"
            Problem.TOO_LONG -> "Liian pitkä"
            Problem.NOT_A_NUMBER -> "Anna luku, esimerkiksi 12,5"
            Problem.OUT_OF_RANGE -> "Liian pieni tai liian suuri"
            Problem.NOT_A_DATE -> "Anna päivä, esimerkiksi 31.12.2026"
            Problem.BEFORE_START -> "Ennen alkua"
            Problem.BOTH_READINGS -> "Anna molemmat lukemat tai ei kumpaakaan"
            Problem.FUTURE -> "Tulevaisuudessa"
        }
}
