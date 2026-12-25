package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Language
import fi.jspit.mileagetracker.domain.Report
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.text.Numbers

/**
 * A report as CSV for a spreadsheet: a semicolon and a decimal comma in Finnish, a comma and a decimal point in English.
 * Dates are always like 2027-02-01. The byte order mark tells Excel that the file is UTF-8.
 */
object Csv {
    private const val BOM = "\uFEFF"
    private const val LINE = "\r\n"

    private val headers =
        mapOf(
            Language.EN to
                listOf(
                    "Date",
                    "Vehicle",
                    "Plate",
                    "From",
                    "To",
                    "Purpose",
                    "Type",
                    "Distance km",
                    "Odometer start",
                    "Odometer end",
                    "Rate EUR/km",
                    "Compensation EUR",
                    "Notes",
                ),
            Language.FI to
                listOf(
                    "Päivä",
                    "Ajoneuvo",
                    "Rekisteritunnus",
                    "Mistä",
                    "Minne",
                    "Tarkoitus",
                    "Laji",
                    "Matka km",
                    "Mittari alussa",
                    "Mittari lopussa",
                    "Korvaus EUR/km",
                    "Korvaus EUR",
                    "Muistiinpanot",
                ),
        )

    fun export(
        report: Report,
        vehicles: List<Vehicle>,
        language: Language,
    ): String {
        val numbers = Numbers(language)
        val delimiter = if (language == Language.FI) ';' else ','
        val byId = vehicles.associateBy { it.id }
        val rows =
            report.rows.map { (journey, rate, cents) ->
                val vehicle = byId[journey.vehicleId]
                listOf(
                    journey.date.toString(),
                    vehicle?.name.orEmpty(),
                    vehicle?.plate.orEmpty(),
                    journey.origin,
                    journey.destination,
                    journey.purpose,
                    kind(journey.kind, language),
                    numbers.format(journey.meters, Numbers.KM_DECIMALS, grouped = false),
                    journey.odometer
                        ?.start
                        ?.toString()
                        .orEmpty(),
                    journey.odometer
                        ?.end
                        ?.toString()
                        .orEmpty(),
                    rate?.let { numbers.format(it.perKm, Numbers.RATE_DECIMALS, Numbers.MONEY_DECIMALS, grouped = false) }.orEmpty(),
                    cents?.let { numbers.format(it, Numbers.MONEY_DECIMALS, Numbers.MONEY_DECIMALS, grouped = false) }.orEmpty(),
                    journey.notes,
                )
            }
        return (listOf(headers.getValue(language)) + rows).joinToString("", prefix = BOM) { row ->
            row.joinToString(delimiter.toString()) { cell(it, delimiter) } + LINE
        }
    }

    private fun kind(
        kind: Kind,
        language: Language,
    ) = when (language) {
        Language.FI -> if (kind == Kind.BUSINESS) "työ" else "yksityinen"
        Language.EN -> if (kind == Kind.BUSINESS) "business" else "private"
    }

    /** A cell that a spreadsheet would run as a formula gets an apostrophe in front. */
    internal fun cell(
        value: String,
        delimiter: Char,
    ): String {
        val first = value.trimStart(' ').firstOrNull()
        val safe = if (first != null && first in "=+-@\t\r\n") "'$value" else value
        val quoted = safe.any { it == delimiter || it == '"' || it == '\n' || it == '\r' }
        return if (quoted) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }
}
