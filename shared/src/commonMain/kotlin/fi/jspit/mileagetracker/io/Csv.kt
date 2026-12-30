package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Journey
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

    fun export(
        report: Report,
        vehicles: List<Vehicle>,
        language: Language,
    ): String {
        val numbers = Numbers(language)
        val delimiter = if (language == Language.FI) ';' else ','
        val byId = vehicles.associateBy { it.id }
        val withReferences = report.rows.any { it.journey.customer != null || it.journey.project != null }
        val rows =
            report.rows.map { (journey, perKm, cents) ->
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
                    perKm?.let { numbers.format(it, Numbers.RATE_DECIMALS, Numbers.MONEY_DECIMALS, grouped = false) }.orEmpty(),
                    cents?.let { numbers.format(it, Numbers.MONEY_DECIMALS, Numbers.MONEY_DECIMALS, grouped = false) }.orEmpty(),
                    journey.notes,
                ) + if (withReferences) references(journey) else emptyList()
            }
        val columns = CsvColumn.entries.filter { withReferences || !it.isReference }
        return write(listOf(columns.map { it.header(language) }) + rows, delimiter)
    }

    private fun references(journey: Journey) =
        listOf(
            journey.customer?.name,
            journey.customer?.source?.toString(),
            journey.project?.code,
            journey.project?.name,
            journey.project?.source?.toString(),
        ).map { it.orEmpty() }

    internal fun write(
        rows: List<List<String>>,
        delimiter: Char,
    ) = rows.joinToString("", prefix = BOM) { row -> row.joinToString(delimiter.toString()) { cell(it, delimiter) } + LINE }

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
        val safe = if (isFormula(value)) "'$value" else value
        val quoted = safe.any { it == delimiter || it == '"' || it == '\n' || it == '\r' }
        return if (quoted) "\"${safe.replace("\"", "\"\"")}\"" else safe
    }

    /** What [cell] was before it got the apostrophe. */
    internal fun unescaped(value: String): String = if (value.startsWith('\'') && isFormula(value)) value.drop(1) else value

    /** Also with apostrophes in front already, so that each of them comes back as it was. */
    private fun isFormula(value: String): Boolean = value.trimStart(' ', '\'').firstOrNull()?.let { it in "=+-@\t\r\n" } == true
}
