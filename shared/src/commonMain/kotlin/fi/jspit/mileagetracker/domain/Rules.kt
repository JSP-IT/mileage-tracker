package fi.jspit.mileagetracker.domain

import kotlinx.datetime.LocalDate
import kotlin.math.abs

private const val RATE_METERS_PER_CENT = 100_000L

/** The compensation in cents, rounded half up. Each journey is rounded by itself, and a total is the sum of them. */
fun compensation(
    meters: Long,
    perKm: Long,
): Long = (meters * perKm + RATE_METERS_PER_CENT / 2) / RATE_METERS_PER_CENT

/** The rate of a business journey: the vehicle's own on that day, or else the common one. */
fun rateFor(
    journey: Journey,
    rates: List<Rate>,
): Rate? {
    if (journey.kind != Kind.BUSINESS) return null
    val inForce = rates.filter { it.covers(journey.date) }
    return inForce.firstOrNull { it.vehicleId == journey.vehicleId } ?: inForce.firstOrNull { it.vehicleId == null }
}

data class ReportRow(
    val journey: Journey,
    /** The rate in ten-thousandths of a euro. An imported compensation can be without one. */
    val perKm: Long?,
    val cents: Long?,
)

data class Report(
    val rows: List<ReportRow>,
) {
    val businessMeters: Long = rows.filter { it.journey.kind == Kind.BUSINESS }.sumOf { it.journey.meters }
    val privateMeters: Long = rows.filter { it.journey.kind == Kind.PRIVATE }.sumOf { it.journey.meters }
    val cents: Long = rows.sumOf { it.cents ?: 0 }

    /** Business journeys on days without a rate. They are not in the sum of money, so the user must be told. */
    val withoutRate: Int = rows.count { it.journey.kind == Kind.BUSINESS && it.cents == null }
}

fun report(
    journeys: List<Journey>,
    rates: List<Rate>,
): Report =
    Report(
        journeys.map { journey ->
            val recorded = journey.recorded
            if (recorded != null) {
                ReportRow(journey, recorded.perKm, recorded.cents)
            } else {
                val rate = rateFor(journey, rates)
                ReportRow(journey, rate?.perKm, rate?.let { compensation(journey.meters, it.perKm) })
            }
        },
    )

/** Something to look at before saving. None of these prevents it, because each can be right. */
sealed interface Warning {
    /** The same drive seems to be in the log already. */
    data class Duplicate(
        val other: Journey,
    ) : Warning

    /** The distance and the odometer differ by more than the odometer's whole kilometres explain. */
    data class DistanceDiffers(
        val meters: Long,
        val odometerMeters: Long,
    ) : Warning

    /** The imported compensation is not what the distance and the imported rate give, so one of them has been changed. */
    data class RecordedDiffers(
        val cents: Long,
        val counted: Long,
    ) : Warning

    /** Kilometres of the odometer that no journey explains. */
    data class Gap(
        val km: Long,
        val other: Journey,
    ) : Warning

    /** Kilometres of the odometer that belong to two journeys. */
    data class Overlap(
        val km: Long,
        val other: Journey,
    ) : Warning
}

/** What is unusual about a journey, compared with the others of the same vehicle. */
fun warnings(
    journey: Journey,
    others: List<Journey>,
): List<Warning> {
    val rest = others.filter { it.id != journey.id && it.vehicleId == journey.vehicleId }
    return buildList {
        val duplicate = rest.firstOrNull { sameDrive(journey, it) }
        if (duplicate != null) add(Warning.Duplicate(duplicate))
        journey.recorded?.let { recorded ->
            val counted = recorded.perKm?.let { compensation(journey.meters, it) }
            if (counted != null && abs(counted - recorded.cents) > 1) add(Warning.RecordedDiffers(recorded.cents, counted))
        }
        val odometer = journey.odometer ?: return@buildList
        if (abs(journey.meters - odometer.meters) > METERS_PER_KM) add(Warning.DistanceDiffers(journey.meters, odometer.meters))
        if (duplicate == null) addAll(odometerWarnings(journey, odometer, rest))
    }
}

private fun odometerWarnings(
    journey: Journey,
    odometer: Odometer,
    rest: List<Journey>,
): List<Warning> {
    val order = compareBy<Journey>({ it.date }, { it.odometer?.start }, { it.odometer?.end }, { it.id })
    val line = (rest.filter { it.odometer != null } + journey).sortedWith(order)
    val at = line.indexOfFirst { it.id == journey.id }

    fun between(
        end: Long,
        start: Long,
        other: Journey,
    ): Warning? =
        when {
            start > end -> Warning.Gap(start - end, other)
            start < end -> Warning.Overlap(end - start, other)
            else -> null
        }
    val before = line.getOrNull(at - 1)
    val after = line.getOrNull(at + 1)
    return listOfNotNull(
        before?.odometer?.let { between(it.end, odometer.start, before) },
        after?.odometer?.let { between(odometer.end, it.start, after) },
    )
}

internal fun sameDrive(
    a: Journey,
    b: Journey,
): Boolean {
    if (a.odometer != null && b.odometer != null && a.odometer.end > a.odometer.start) return a.odometer == b.odometer
    return a.date == b.date && a.meters == b.meters && plain(a.origin) == plain(b.origin) && plain(a.destination) == plain(b.destination)
}

/** Finds the same drive in a long log without comparing every journey. */
class Drives(
    journeys: List<Journey> = emptyList(),
) {
    private val byOdometer = HashMap<Pair<String, Odometer>, Journey>()
    private val byDay = HashMap<Triple<String, LocalDate, Long>, MutableList<Journey>>()

    init {
        journeys.forEach(::add)
    }

    fun add(journey: Journey) {
        journey.odometer?.let { byOdometer[journey.vehicleId to it] = journey }
        byDay.getOrPut(Triple(journey.vehicleId, journey.date, journey.meters)) { mutableListOf() } += journey
    }

    fun find(journey: Journey): Journey? {
        val sameReadings = journey.odometer?.let { byOdometer[journey.vehicleId to it] }
        val sameDay = byDay[Triple(journey.vehicleId, journey.date, journey.meters)].orEmpty()
        return (listOfNotNull(sameReadings) + sameDay).firstOrNull { sameDrive(journey, it) }
    }
}

private val spaces = Regex("\\s+")

private fun plain(place: String) = place.trim().replace(spaces, " ").lowercase()
