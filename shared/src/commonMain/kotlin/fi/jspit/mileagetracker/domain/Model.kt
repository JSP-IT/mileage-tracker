package fi.jspit.mileagetracker.domain

import kotlinx.datetime.LocalDate
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** The languages of the application. */
enum class Language { FI, EN }

enum class Kind { BUSINESS, PRIVATE }

/** The version of a record that has not been saved. Each save adds one, so that two edits cannot replace each other. */
const val UNSAVED = 0L

@OptIn(ExperimentalUuidApi::class)
fun newId(): String = Uuid.random().toString()

data class Vehicle(
    val id: String,
    val name: String,
    val plate: String = "",
    val archived: Boolean = false,
    val version: Long = UNSAVED,
)

/** A journey. The distance is in metres, and the readings are in whole kilometres as the odometer shows them. */
data class Journey(
    val id: String,
    val vehicleId: String,
    val date: LocalDate,
    val origin: String,
    val destination: String,
    val purpose: String,
    val kind: Kind,
    val meters: Long,
    val odometer: Odometer? = null,
    val notes: String = "",
    val version: Long = UNSAVED,
    val recorded: Recorded? = null,
    /** Only business journeys have these, as they were called when the journey was recorded. */
    val customer: Reference? = null,
    val project: Reference? = null,
)

/** The compensation that a business journey had where it was imported from. The rates of the log do not change it. */
data class Recorded(
    val cents: Long,
    /** The rate it was counted with, in ten-thousandths of a euro, if the file told it. */
    val perKm: Long?,
)

data class Odometer(
    val start: Long,
    val end: Long,
) {
    val meters: Long get() = (end - start) * METERS_PER_KM
}

/**
 * What a business kilometre is worth from one day to another, both included, in ten-thousandths of a euro: 0.55 €/km
 * is 5500. A rate without a vehicle is for every vehicle that has none of its own.
 */
data class Rate(
    val id: String,
    val vehicleId: String?,
    val from: LocalDate,
    val until: LocalDate?,
    val perKm: Long,
    val version: Long = UNSAVED,
) {
    fun covers(date: LocalDate): Boolean = date >= from && (until == null || date <= until)
}

/** True when both would be in force on the same day. */
fun Rate.overlaps(other: Rate): Boolean = (other.until == null || from <= other.until) && (until == null || other.from <= until)

const val METERS_PER_KM = 1_000L

object Limits {
    const val NAME = 80
    const val PLATE = 20
    const val PLACE = 120
    const val PURPOSE = 200
    const val NOTES = 1_000
    const val METERS = 10_000_000L
    const val ODOMETER = 9_999_999L
    const val PER_KM = 1_000_000L
    const val CENTS = 100_000_000L

    /** The name and the code of a customer or a project. */
    const val REFERENCE = 200
    const val CODE = 30

    /** How many customers the list can have, and how many projects. */
    const val REFERENCES = 10_000
}
