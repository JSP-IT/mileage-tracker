package fi.jspit.mileagetracker.io

import fi.jspit.mileagetracker.domain.Drives
import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Limits
import fi.jspit.mileagetracker.domain.Log
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Problem
import fi.jspit.mileagetracker.domain.Recorded
import fi.jspit.mileagetracker.domain.Reference
import fi.jspit.mileagetracker.domain.RestoreMode
import fi.jspit.mileagetracker.domain.RestorePlan
import fi.jspit.mileagetracker.domain.SourceId
import fi.jspit.mileagetracker.domain.Vehicle
import fi.jspit.mileagetracker.domain.compensation
import fi.jspit.mileagetracker.domain.newId
import fi.jspit.mileagetracker.domain.plainPlate
import fi.jspit.mileagetracker.text.Numbers
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlin.math.abs

/** How a file is read. The application guesses, and the person can change it. */
data class CsvOptions(
    /** Which cell of a row has each thing, counted from zero. */
    val columns: Map<CsvColumn, Int>,
    /** ',' or '.' */
    val decimal: Char,
    /** Vehicles that are not in the log are added. Otherwise their journeys are left out. */
    val addVehicles: Boolean = true,
    /** The vehicle of the rows that name none. */
    val vehicleId: String? = null,
    /** Also journeys that seem to be in the log already. */
    val addDuplicates: Boolean = false,
) {
    /** Columns without which nothing can be read. */
    val missing: List<CsvColumn>
        get() =
            listOf(CsvColumn.DATE, CsvColumn.ORIGIN, CsvColumn.DESTINATION).filter { it !in columns } +
                listOf(CsvColumn.DISTANCE).filter { it !in columns && (CsvColumn.ODOMETER_START !in columns || CsvColumn.ODOMETER_END !in columns) }

    companion object {
        /** The columns by their names, and the decimal separator by the numbers in them. */
        fun of(table: CsvTable): CsvOptions {
            val names = table.header.map(CsvColumn::of)
            val columns = CsvColumn.entries.associateWith { names.indexOf(it) }.filterValues { it >= 0 }
            return CsvOptions(columns, decimal(table, columns))
        }

        private val numbers = listOf(CsvColumn.DISTANCE, CsvColumn.RATE, CsvColumn.COMPENSATION)

        private fun decimal(
            table: CsvTable,
            columns: Map<CsvColumn, Int>,
        ): Char {
            val cells = table.rows.asSequence().flatMap { row -> numbers.mapNotNull { columns[it] }.mapNotNull(row.cells::getOrNull) }
            val found = cells.mapNotNull(::decimalOf).toSet()
            // Numbers that do not tell, or that disagree: the separator that goes with the delimiter.
            return found.singleOrNull() ?: if (table.delimiter == ',') '.' else ','
        }

        /** The decimal separator of "12,5" and "1.234,50". Null when "1,234" can be more than a thousand or a little over one. */
        private fun decimalOf(number: String): Char? {
            val last = number.lastOrNull { it == ',' || it == '.' } ?: return null
            val both = ',' in number && '.' in number
            val single = number.count { it == last } == 1
            return last.takeIf { both || (single && number.trim().substringAfterLast(last).length != Decimals.GROUP) }
        }
    }
}

/** One reason why a row is left out. Without a column it is about the whole row. */
data class RowFault(
    val line: Int,
    val column: CsvColumn?,
    val problem: Problem,
    /** What the cell has. */
    val text: String = "",
)

/** What an import would do, counted before anything is written. */
data class ImportPlan(
    /** The log for which the plan was made. */
    val before: Log,
    val vehicles: List<Vehicle>,
    val journeys: List<Journey>,
    val rows: Int,
    val faults: List<RowFault>,
    /** Lines of the journeys that seem to be in the log or earlier in the file. */
    val duplicates: List<Int>,
    /** Rows that name no vehicle. */
    val withoutVehicle: Int,
    /** Vehicles of the file that are not in the log, whether or not they are added. */
    val newVehicles: List<Vehicle>,
    /** Journeys whose compensation comes from the file and stays as it is. */
    val recorded: Int,
    /** Journeys whose distance and odometer differ by more than a kilometre. */
    val differFromOdometer: Int,
    /** Journeys whose customer or project has only a name in the file. A name can belong to two, so it is left out. */
    val withoutId: Int = 0,
) {
    val faultyRows: Int = faults.distinctBy { it.line }.size

    /** The same all-or-nothing writing as when a backup is added to the log. */
    fun toWrite(): RestorePlan = RestorePlan(RestoreMode.MERGE, before, Log(vehicles, journeys))
}

/** Reads journeys from a CSV file. Rows with a mistake are left out and told; nothing is guessed. */
class CsvImport(
    private val table: CsvTable,
    private val options: CsvOptions,
    private val log: Log,
    private val today: LocalDate,
) {
    private val faults = mutableListOf<RowFault>()
    private val decimals = Decimals(options.decimal)

    /** The file has days like 02/17/2027, so 02/03/2027 cannot be trusted to be the 2nd of March. */
    private val monthFirst =
        table.rows.any { row ->
            val parts = row.get(CsvColumn.DATE).split('/')
            parts.size > 2 && (parts[0].toIntOrNull() ?: 0) in 1..MONTHS && (parts[1].toIntOrNull() ?: 0) in MONTHS + 1..DAYS
        }

    private fun CsvRow.get(column: CsvColumn): String = Csv.unescaped(cells.getOrNull(options.columns[column] ?: -1).orEmpty().trim()).trim()

    fun plan(): ImportPlan {
        if (options.missing.isNotEmpty()) {
            return ImportPlan(
                log,
                emptyList(),
                emptyList(),
                table.rows.size,
                emptyList(),
                emptyList(),
                0,
                emptyList(),
                0,
                0,
            )
        }
        val garage = Garage(log.vehicles, table.rows.map { it.get(CsvColumn.VEHICLE) to it.get(CsvColumn.PLATE) })
        val drives = Drives(log.journeys)
        val journeys = mutableListOf<Journey>()
        val duplicates = mutableListOf<Int>()
        var withoutId = 0
        for (row in table.rows) {
            val reader = RowReader(row, garage)
            val journey = reader.journey() ?: continue
            if (drives.find(journey) != null) {
                duplicates += row.line
                if (!options.addDuplicates) continue
            }
            drives.add(journey)
            journeys += journey
            if (reader.nameWithoutId) withoutId++
        }
        val used = journeys.mapTo(HashSet()) { it.vehicleId }
        return ImportPlan(
            before = log,
            vehicles = garage.new.filter { it.id in used },
            journeys = journeys,
            rows = table.rows.size,
            faults = faults,
            duplicates = duplicates,
            withoutVehicle = table.rows.count { it.get(CsvColumn.VEHICLE).isEmpty() && it.get(CsvColumn.PLATE).isEmpty() },
            newVehicles = garage.new,
            recorded = journeys.count { it.recorded != null },
            differFromOdometer = journeys.count { it.odometer != null && abs(it.meters - it.odometer.meters) > TOLERANCE_METERS },
            withoutId = withoutId,
        )
    }

    private inner class RowReader(
        private val row: CsvRow,
        private val garage: Garage,
    ) {
        private var good = true
        var nameWithoutId = false
            private set

        private fun fault(
            column: CsvColumn?,
            problem: Problem,
        ) {
            good = false
            faults += RowFault(row.line, column, problem, column?.let { row.get(it) }.orEmpty().take(SHOWN))
        }

        private fun text(
            column: CsvColumn,
            max: Int,
            required: Boolean = true,
        ): String {
            val text = row.get(column)
            if (required && text.isEmpty()) fault(column, Problem.REQUIRED)
            if (text.length > max) fault(column, Problem.TOO_LONG)
            return text
        }

        private fun number(
            column: CsvColumn,
            places: Int,
            range: LongRange,
        ): Long? {
            val text = row.get(column)
            if (text.isEmpty()) return null
            return when (val number = decimals.read(text, places)) {
                is Decimals.Read.Good -> number.value.also { if (it !in range) fault(column, Problem.OUT_OF_RANGE) }
                is Decimals.Read.Bad -> {
                    fault(column, number.problem)
                    null
                }
            }
        }

        private fun date(): LocalDate? {
            val text = row.get(CsvColumn.DATE)
            // Finnish numbers only tell how a day is shown. Both languages read the day before the month.
            val date = if (monthFirst && '/' in text) null else Numbers(fi.jspit.mileagetracker.domain.Language.FI).parseDate(text)
            when {
                text.isEmpty() -> fault(CsvColumn.DATE, Problem.REQUIRED)
                date == null -> fault(CsvColumn.DATE, Problem.NOT_A_DATE)
                date > today -> fault(CsvColumn.DATE, Problem.FUTURE)
            }
            return date
        }

        /** Without the column every journey is for business. */
        private fun kind(): Kind {
            if (CsvColumn.KIND !in options.columns) return Kind.BUSINESS
            val text = row.get(CsvColumn.KIND)
            val kind = KINDS.entries.find { text.lowercase() in it.value }?.key
            if (kind == null) fault(CsvColumn.KIND, if (text.isEmpty()) Problem.REQUIRED else Problem.UNKNOWN_KIND)
            return kind ?: Kind.PRIVATE
        }

        private fun vehicle(): String {
            val name = text(CsvColumn.VEHICLE, Limits.NAME, required = false)
            val plate = text(CsvColumn.PLATE, Limits.PLATE, required = false)
            val column = if (plate.isEmpty()) CsvColumn.VEHICLE else CsvColumn.PLATE
            if (name.isEmpty() && plate.isEmpty()) {
                if (options.vehicleId == null) fault(CsvColumn.VEHICLE, Problem.REQUIRED)
                return options.vehicleId.orEmpty()
            }
            val found = garage.find(name, plate)
            when {
                found.size > 1 -> fault(column, Problem.AMBIGUOUS_VEHICLE)
                found.isEmpty() || (!options.addVehicles && found.single() in garage.new) -> fault(column, Problem.UNKNOWN_VEHICLE)
            }
            return found.firstOrNull()?.id.orEmpty()
        }

        private fun odometer(): Odometer? {
            val start = number(CsvColumn.ODOMETER_START, 0, 0..Limits.ODOMETER)
            val end = number(CsvColumn.ODOMETER_END, 0, 0..Limits.ODOMETER)
            val noStart = row.get(CsvColumn.ODOMETER_START).isEmpty()
            if (noStart != row.get(CsvColumn.ODOMETER_END).isEmpty()) {
                fault(if (noStart) CsvColumn.ODOMETER_START else CsvColumn.ODOMETER_END, Problem.BOTH_READINGS)
            }
            if (start == null || end == null) return null
            if (end >= start) return Odometer(start, end)
            fault(CsvColumn.ODOMETER_END, Problem.BEFORE_START)
            return null
        }

        private fun meters(odometer: Odometer?): Long {
            val before = faults.size
            val written = number(CsvColumn.DISTANCE, Numbers.KM_DECIMALS, 1..Limits.METERS)
            if (written != null || faults.size > before) return written ?: 0
            val meters = odometer?.meters
            // A mistake in the readings has been told already.
            if (meters == null && row.get(CsvColumn.ODOMETER_START).isEmpty()) fault(CsvColumn.DISTANCE, Problem.REQUIRED)
            if (meters != null && meters !in 1..Limits.METERS) fault(CsvColumn.ODOMETER_END, Problem.OUT_OF_RANGE)
            return meters ?: 0
        }

        /** What the file says was paid. It stays, even if the rates of the log say something else. */
        private fun recorded(
            kind: Kind,
            meters: Long,
        ): Recorded? {
            val perKm = number(CsvColumn.RATE, Numbers.RATE_DECIMALS, 0..Limits.PER_KM)
            val cents = number(CsvColumn.COMPENSATION, Numbers.MONEY_DECIMALS, 0..Limits.CENTS)
            if (kind == Kind.PRIVATE) {
                if (cents != null && cents > 0) fault(CsvColumn.COMPENSATION, Problem.PRIVATE_COMPENSATION)
                return null
            }
            val counted = perKm?.let { compensation(meters, it) }
            // Another program may round half a cent in another way.
            if (cents != null && counted != null && abs(cents - counted) > 1) fault(CsvColumn.COMPENSATION, Problem.COMPENSATION_DIFFERS)
            return (cents ?: counted)?.let { Recorded(it, perKm?.takeIf { rate -> rate > 0 }) }
        }

        /** A customer or a project as it was called when the journey was recorded. */
        private fun reference(
            kind: Kind,
            id: CsvColumn,
            name: CsvColumn,
            code: CsvColumn? = null,
        ): Reference? {
            val written = row.get(id)
            if (written.isEmpty()) {
                if (listOfNotNull(name, code).any { row.get(it).isNotEmpty() }) nameWithoutId = true
                return null
            }
            val source = SourceId.parse(written)
            if (source == null) fault(id, Problem.NOT_AN_ID)
            if (kind == Kind.PRIVATE) fault(id, Problem.PRIVATE_REFERENCE)
            val title = text(name, Limits.REFERENCE)
            val short = code?.let { text(it, Limits.CODE, required = false) }.orEmpty()
            return source?.let { Reference(it, title, short) }
        }

        fun journey(): Journey? {
            val extra = row.cells.drop(table.header.size)
            if (extra.any { it.isNotBlank() }) {
                // The cells are not where the header says, for example because of a decimal comma without quotation marks.
                fault(null, Problem.TOO_MANY_CELLS)
                return null
            }
            val date = date()
            val kind = kind()
            val vehicleId = vehicle()
            val origin = text(CsvColumn.ORIGIN, Limits.PLACE)
            val destination = text(CsvColumn.DESTINATION, Limits.PLACE)
            val purpose = text(CsvColumn.PURPOSE, Limits.PURPOSE, required = kind == Kind.BUSINESS)
            val odometer = odometer()
            val meters = meters(odometer)
            val recorded = if (good) recorded(kind, meters) else null
            val notes = text(CsvColumn.NOTES, Limits.NOTES, required = false)
            val customer = reference(kind, CsvColumn.CUSTOMER_ID, CsvColumn.CUSTOMER)
            val project = reference(kind, CsvColumn.PROJECT_ID, CsvColumn.PROJECT, CsvColumn.PROJECT_CODE)
            if (!good || date == null) return null
            return Journey(newId(), vehicleId, date, origin, destination, purpose, kind, meters, odometer, notes, 1, recorded, customer, project)
        }
    }

    /** The vehicles of the log and the new ones of the file. */
    private class Garage(
        own: List<Vehicle>,
        named: List<Pair<String, String>>,
    ) {
        val new = mutableListOf<Vehicle>()
        private val byPlate = HashMap<String, MutableList<Vehicle>>()
        private val byName = HashMap<String, MutableList<Vehicle>>()

        init {
            own.forEach(::add)
            // First the ones with a registration number, so that a row with only the name finds them.
            for ((name, plate) in named.distinct().sortedBy { it.second.isEmpty() }) {
                val fits = name.length <= Limits.NAME && plate.length <= Limits.PLATE && (name + plate).isNotEmpty()
                if (!fits || find(name, plate).isNotEmpty()) continue
                val vehicle = Vehicle(newId(), name.ifEmpty { plate }, plate.uppercase(), version = 1)
                new += vehicle
                add(vehicle)
            }
        }

        private fun add(vehicle: Vehicle) {
            if (plainPlate(vehicle.plate).isNotEmpty()) byPlate.getOrPut(plainPlate(vehicle.plate)) { mutableListOf() } += vehicle
            byName.getOrPut(vehicle.name.lowercase()) { mutableListOf() } += vehicle
        }

        /** By the registration number if there is one, and else by the name. */
        fun find(
            name: String,
            plate: String,
        ): List<Vehicle> {
            val number = plainPlate(plate)
            if (number.isEmpty()) return byName[name.lowercase()].orEmpty()
            // The same name without a registration number is taken as the same vehicle.
            return byPlate[number] ?: byName[name.lowercase()].orEmpty().filter { plainPlate(it.plate).isEmpty() }
        }
    }

    companion object {
        private const val MONTHS = 12
        private const val DAYS = 31
        private const val TOLERANCE_METERS = 1_000L

        /** How much of a cell is shown with its mistake. */
        private const val SHOWN = 60
        private val KINDS =
            mapOf(Kind.BUSINESS to setOf("business", "työ", "työajo", "työmatka"), Kind.PRIVATE to setOf("private", "yksityinen", "yksityisajo"))

        /** The mistakes as a CSV file of its own, for the person who corrects the first one. */
        fun report(
            header: List<String>,
            faults: List<RowFault>,
            delimiter: Char,
            column: (CsvColumn) -> String,
            problem: (Problem) -> String,
        ): String {
            val rows = faults.map { listOf(it.line.toString(), it.column?.let(column).orEmpty(), it.text, problem(it.problem)) }
            return Csv.write(listOf(header) + rows, delimiter)
        }
    }
}

/** Numbers of a file with a known decimal separator. */
internal class Decimals(
    private val decimal: Char,
) {
    private val thousands = if (decimal == ',') '.' else ','

    sealed interface Read {
        data class Good(
            val value: Long,
        ) : Read

        data class Bad(
            val problem: Problem,
        ) : Read
    }

    /** "1 234,5" with three [places] is 1234500. "1.234" is not guessed when the decimal separator is a comma. */
    fun read(
        text: String,
        places: Int,
    ): Read {
        val s = text.filterNot { it == ' ' || it == '\u00A0' || it == '\u202F' }
        val whole = s.substringBefore(decimal)
        val fraction = s.substringAfter(decimal, "").trimEnd('0')
        val groups = whole.split(thousands)
        val digits = groups.joinToString("")
        val grouped = groups.size == 1 || (groups[0].length in 1..GROUP && groups.drop(1).all { it.length == GROUP })
        return when {
            s.endsWith(decimal) || digits.isEmpty() || !grouped || (digits + fraction).any { it !in '0'..'9' } -> Read.Bad(Problem.NOT_A_NUMBER)
            groups.size == 2 && decimal !in s -> Read.Bad(Problem.AMBIGUOUS_NUMBER)
            fraction.length > places -> Read.Bad(Problem.TOO_PRECISE)
            digits.length > MAX_DIGITS -> Read.Bad(Problem.OUT_OF_RANGE)
            else -> Read.Good((digits + fraction.padEnd(places, '0')).toLong())
        }
    }

    companion object {
        const val GROUP = 3
        private const val MAX_DIGITS = 12
    }
}
