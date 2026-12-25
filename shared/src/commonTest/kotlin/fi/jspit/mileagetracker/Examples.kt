package fi.jspit.mileagetracker

import fi.jspit.mileagetracker.domain.Journey
import fi.jspit.mileagetracker.domain.Kind
import fi.jspit.mileagetracker.domain.Odometer
import fi.jspit.mileagetracker.domain.Rate
import fi.jspit.mileagetracker.domain.Vehicle
import kotlinx.datetime.LocalDate

val van = Vehicle("van", "Van", "ABC-123")

fun day(text: String) = LocalDate.parse(text)

fun journey(
    id: String,
    date: String = "2027-02-01",
    odometer: Pair<Long, Long>? = null,
    meters: Long = odometer?.let { (it.second - it.first) * 1000 } ?: 12_500,
    vehicleId: String = van.id,
    kind: Kind = Kind.BUSINESS,
    origin: String = "Office",
    destination: String = "Customer",
) = Journey(id, vehicleId, day(date), origin, destination, "Visit", kind, meters, odometer?.let { Odometer(it.first, it.second) })

fun rate(
    id: String,
    from: String,
    until: String? = null,
    perKm: Long = 5500,
    vehicleId: String? = null,
) = Rate(id, vehicleId, day(from), until?.let(::day), perKm)
