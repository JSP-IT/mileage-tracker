package fi.jspit.mileagetracker.domain

import fi.jspit.mileagetracker.text.Numbers
import kotlinx.datetime.LocalDate

/** Why a field cannot be saved. The interface has the words. */
enum class Problem {
    REQUIRED,
    TOO_LONG,
    NOT_A_NUMBER,
    OUT_OF_RANGE,
    NOT_A_DATE,
    BEFORE_START,
    BOTH_READINGS,
    FUTURE,
    UNKNOWN_KIND,
    UNKNOWN_VEHICLE,
    AMBIGUOUS_VEHICLE,
    AMBIGUOUS_NUMBER,
    TOO_PRECISE,
    TOO_MANY_CELLS,
    COMPENSATION_DIFFERS,
    PRIVATE_COMPENSATION,
    NOT_AN_ID,
    PRIVATE_REFERENCE,
}

enum class Field { NAME, PLATE, VEHICLE, DATE, ORIGIN, DESTINATION, PURPOSE, DISTANCE, ODOMETER_START, ODOMETER_END, NOTES, PER_KM, FROM, UNTIL }

/** The value of a form, or what is wrong with it. */
data class Checked<T>(
    val value: T?,
    val problems: Map<Field, Problem>,
)

private class Checks {
    val problems = mutableMapOf<Field, Problem>()

    fun text(
        field: Field,
        text: String,
        max: Int,
        required: Boolean = true,
    ): String {
        val s = text.trim()
        if (required && s.isEmpty()) problems[field] = Problem.REQUIRED
        if (s.length > max) problems[field] = Problem.TOO_LONG
        return s
    }

    fun number(
        field: Field,
        text: String,
        numbers: Numbers,
        decimals: Int,
        range: LongRange,
    ): Long? {
        if (text.isBlank()) return null
        val value = numbers.parse(text, decimals)
        if (value == null) problems[field] = Problem.NOT_A_NUMBER
        if (value != null && value !in range) problems[field] = Problem.OUT_OF_RANGE
        return value
    }

    fun date(
        field: Field,
        text: String,
        numbers: Numbers,
    ): LocalDate? {
        val value = numbers.parseDate(text)
        if (value == null) problems[field] = if (text.isBlank()) Problem.REQUIRED else Problem.NOT_A_DATE
        return value
    }

    fun <T> result(make: () -> T): Checked<T> = Checked(if (problems.isEmpty()) make() else null, problems.toMap())
}

data class VehicleForm(
    val id: String = newId(),
    val name: String = "",
    val plate: String = "",
    val archived: Boolean = false,
    val version: Long = UNSAVED,
) {
    constructor(vehicle: Vehicle) : this(vehicle.id, vehicle.name, vehicle.plate, vehicle.archived, vehicle.version)

    fun check(): Checked<Vehicle> =
        with(Checks()) {
            val name = text(Field.NAME, name, Limits.NAME)
            val plate = text(Field.PLATE, plate, Limits.PLATE, required = false).uppercase()
            result { Vehicle(id, name, plate, archived, version) }
        }
}

data class JourneyForm(
    val id: String = newId(),
    val vehicleId: String = "",
    val date: String = "",
    val origin: String = "",
    val destination: String = "",
    val purpose: String = "",
    val kind: Kind = Kind.BUSINESS,
    val distance: String = "",
    val odometerStart: String = "",
    val odometerEnd: String = "",
    val notes: String = "",
    val version: Long = UNSAVED,
    val recorded: Recorded? = null,
    /** False when the person wants the rates of the log to give the compensation instead. */
    val keepRecorded: Boolean = true,
    val customer: Reference? = null,
    val project: Reference? = null,
) {
    constructor(journey: Journey, numbers: Numbers) : this(
        id = journey.id,
        vehicleId = journey.vehicleId,
        date = numbers.date(journey.date),
        origin = journey.origin,
        destination = journey.destination,
        purpose = journey.purpose,
        kind = journey.kind,
        distance = numbers.format(journey.meters, Numbers.KM_DECIMALS, grouped = false),
        odometerStart = journey.odometer?.start?.toString() ?: "",
        odometerEnd = journey.odometer?.end?.toString() ?: "",
        notes = journey.notes,
        version = journey.version,
        recorded = journey.recorded,
        customer = journey.customer,
        project = journey.project,
    )

    /** The customer of a project comes with it, if the list has it. */
    fun withProject(
        project: Project?,
        list: References,
    ): JourneyForm = copy(project = project?.reference, customer = list.customer(project?.customer) ?: customer)

    /** A project of another customer does not stay. */
    fun withCustomer(
        customer: Reference?,
        list: References,
    ): JourneyForm {
        val owner = list.projects.find { it.reference.source == project?.source }?.customer
        val fits = customer == null || owner == null || owner == customer.source
        return copy(customer = customer, project = project.takeIf { fits })
    }

    /** The distance can be left empty when both readings are given. A private journey needs no purpose. */
    fun check(
        numbers: Numbers,
        today: LocalDate,
    ): Checked<Journey> =
        with(Checks()) {
            if (vehicleId.isEmpty()) problems[Field.VEHICLE] = Problem.REQUIRED
            val day = date(Field.DATE, date, numbers)
            if (day != null && day > today) problems[Field.DATE] = Problem.FUTURE
            val origin = text(Field.ORIGIN, origin, Limits.PLACE)
            val destination = text(Field.DESTINATION, destination, Limits.PLACE)
            val purpose = text(Field.PURPOSE, purpose, Limits.PURPOSE, required = kind == Kind.BUSINESS)
            val notes = text(Field.NOTES, notes, Limits.NOTES, required = false)
            val odometer = odometer(numbers)
            val typed = number(Field.DISTANCE, distance, numbers, Numbers.KM_DECIMALS, 1..Limits.METERS)
            val meters = typed ?: odometer?.meters
            if (Field.DISTANCE !in problems) {
                if (meters == null) problems[Field.DISTANCE] = Problem.REQUIRED
                if (meters != null && meters !in 1..Limits.METERS) problems[Field.DISTANCE] = Problem.OUT_OF_RANGE
            }
            val recorded = recorded.takeIf { keepRecorded && kind == Kind.BUSINESS }
            val customer = customer.takeIf { kind == Kind.BUSINESS }
            val project = project.takeIf { kind == Kind.BUSINESS }
            result {
                Journey(id, vehicleId, day!!, origin, destination, purpose, kind, meters!!, odometer, notes, version, recorded, customer, project)
            }
        }

    private fun Checks.odometer(numbers: Numbers): Odometer? {
        val range = 0..Limits.ODOMETER
        val start = number(Field.ODOMETER_START, odometerStart, numbers, 0, range)
        val end = number(Field.ODOMETER_END, odometerEnd, numbers, 0, range)
        if (odometerStart.isBlank() != odometerEnd.isBlank()) {
            problems[if (odometerStart.isBlank()) Field.ODOMETER_START else Field.ODOMETER_END] = Problem.BOTH_READINGS
        }
        if (start == null || end == null) return null
        if (end < start) {
            problems[Field.ODOMETER_END] = Problem.BEFORE_START
            return null
        }
        return Odometer(start, end)
    }
}

data class RateForm(
    val id: String = newId(),
    val vehicleId: String? = null,
    val perKm: String = "",
    val from: String = "",
    val until: String = "",
    val version: Long = UNSAVED,
) {
    constructor(rate: Rate, numbers: Numbers) : this(
        id = rate.id,
        vehicleId = rate.vehicleId,
        perKm = numbers.format(rate.perKm, Numbers.RATE_DECIMALS, Numbers.MONEY_DECIMALS, grouped = false),
        from = numbers.date(rate.from),
        until = rate.until?.let(numbers::date) ?: "",
        version = rate.version,
    )

    fun check(numbers: Numbers): Checked<Rate> =
        with(Checks()) {
            val value = number(Field.PER_KM, perKm, numbers, Numbers.RATE_DECIMALS, 1..Limits.PER_KM)
            if (perKm.isBlank()) problems[Field.PER_KM] = Problem.REQUIRED
            val first = date(Field.FROM, from, numbers)
            val last = if (until.isBlank()) null else date(Field.UNTIL, until, numbers)
            if (first != null && last != null && last < first) problems[Field.UNTIL] = Problem.BEFORE_START
            result { Rate(id, vehicleId, first!!, last, value!!, version) }
        }
}
