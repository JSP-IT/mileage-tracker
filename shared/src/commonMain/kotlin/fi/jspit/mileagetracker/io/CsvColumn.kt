package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Language

/**
 * The columns of a journey file, in the order in which they are exported. A file can have them in any order, with the
 * names of either language or with [others].
 */
enum class CsvColumn(
    private val en: String,
    private val fi: String,
    private vararg val others: String,
) {
    DATE("Date", "Päivä", "Päivämäärä", "Pvm"),
    VEHICLE("Vehicle", "Ajoneuvo", "Car", "Auto"),
    PLATE("Plate", "Rekisteritunnus", "Registration number", "Rekisterinumero"),
    ORIGIN("From", "Mistä", "Origin", "Lähtöpaikka"),
    DESTINATION("To", "Minne", "Destination", "Määränpää"),
    PURPOSE("Purpose", "Tarkoitus"),
    KIND("Type", "Laji", "Kind", "Tyyppi"),
    DISTANCE("Distance km", "Matka km", "Distance", "Matka", "Kilometres", "Kilometers", "Kilometrit", "Km"),
    ODOMETER_START("Odometer start", "Mittari alussa", "Odometer at start"),
    ODOMETER_END("Odometer end", "Mittari lopussa", "Odometer at end"),
    RATE("Rate EUR/km", "Korvaus EUR/km", "Euros per kilometre", "Euroa kilometriltä"),
    COMPENSATION("Compensation EUR", "Korvaus EUR", "Compensation", "Korvaus"),
    NOTES("Notes", "Muistiinpanot"),
    CUSTOMER("Customer", "Asiakas", "Customer name", "Asiakkaan nimi"),
    CUSTOMER_ID("Customer ID", "Asiakkaan tunniste", "Asiakastunniste"),
    PROJECT_CODE("Project code", "Projektin koodi", "Projektikoodi"),
    PROJECT("Project", "Projekti", "Project name", "Projektin nimi"),
    PROJECT_ID("Project ID", "Projektin tunniste", "Projektitunniste"),
    ;

    /** Exported only when a journey of the file has a customer or a project. */
    val isReference: Boolean get() = this >= CUSTOMER

    fun header(language: Language): String = if (language == Language.FI) fi else en

    companion object {
        private val byName = entries.flatMap { column -> (listOf(column.en, column.fi) + column.others).map { plain(it) to column } }.toMap()

        /** The column that a name means, or null. Case, spaces and marks do not matter: "Distance (km)" is "Distance km". */
        fun of(name: String): CsvColumn? = byName[plain(name)]

        private fun plain(name: String) = name.replace("€", "eur").filter { it.isLetterOrDigit() }.lowercase()
    }
}
